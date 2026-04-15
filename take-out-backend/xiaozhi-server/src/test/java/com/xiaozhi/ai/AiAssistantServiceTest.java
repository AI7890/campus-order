package com.xiaozhi.ai;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.xiaozhi.entity.Dish;
import com.xiaozhi.exception.BaseException;
import com.xiaozhi.service.DishService;
import com.xiaozhi.vo.DishVO;
import java.math.BigDecimal;
import java.util.*;
import org.junit.jupiter.api.Test;

class AiAssistantServiceTest {

    DishService dishes = mock(DishService.class);
    QwenClient client = mock(QwenClient.class);
    AiAssistantService service = new AiAssistantService(dishes, client);

    @Test
    void searchesFlavorValuesWithoutTreatingNonSpicyAsSpicy() throws Exception {
        com.xiaozhi.entity.DishFlavor spicy = new com.xiaozhi.entity.DishFlavor();
        spicy.setValue("[\"不辣\",\"微辣\",\"重辣\"]");
        com.xiaozhi.entity.DishFlavor mild = new com.xiaozhi.entity.DishFlavor();
        mild.setValue("[\"不辣\"]");
        when(dishes.listWithFlavor(any())).thenReturn(Arrays.asList(
            DishVO.builder().id(1L).name("草鱼2斤").status(1).flavors(Collections.singletonList(spicy)).build(),
            DishVO.builder().id(2L).name("清汤").description("不辣").status(1).flavors(Collections.singletonList(mild)).build()));
        when(client.complete(anyList(), anyList(), any())).thenAnswer(inv -> {
            java.util.function.BiFunction<String, com.fasterxml.jackson.databind.JsonNode, Object> tool = inv.getArgument(2);
            Map<?, ?> result = (Map<?, ?>) tool.apply("search_dishes", new ObjectMapper().readTree("{\"keyword\":\"辣\"}"));
            List<?> matches = (List<?>) result.get("dishes");
            assertEquals(1, matches.size());
            assertEquals("1", ((Map<?, ?>) matches.get(0)).get("id"));
            return new ObjectMapper().readTree("{\"reply\":\"几个人吃？\",\"dishIds\":[\"1\"],\"choices\":[\"1人吃\",\"2～3人吃\"]}");
        });
        Map<String, Object> result = service.chat(request());
        assertEquals(Arrays.asList("1人吃", "2～3人吃"), result.get("choices"));
        assertTrue(((List<?>) result.get("dishes")).isEmpty());
    }

    @Test
    void clarificationAnswerKeepsHistoryAndBudgetValidation() throws Exception {
        when(dishes.listWithFlavor(any())).thenReturn(Collections.singletonList(
            DishVO.builder().id(1L).name("鸡肉饭").status(1).price(new BigDecimal("20")).build()));
        when(client.complete(anyList(), anyList(), any())).thenAnswer(inv -> {
            List<Map<String, String>> messages = inv.getArgument(0);
            assertTrue(messages.stream().anyMatch(m -> "我有20元，想吃辣的".equals(m.get("content"))));
            java.util.function.BiFunction<String, com.fasterxml.jackson.databind.JsonNode, Object> tool = inv.getArgument(2);
            tool.apply("search_dishes", new ObjectMapper().readTree("{}"));
            return new ObjectMapper().readTree("{\"reply\":\"推荐\",\"dishIds\":[\"1\"],\"choices\":[]}");
        });
        AiChatRequest r = request();
        AiChatRequest.Turn previous = new AiChatRequest.Turn();
        previous.setRole("user");
        previous.setContent("我有20元，想吃辣的");
        r.setHistory(Collections.singletonList(previous));
        r.setMessage("2～3人吃");
        Map<String, Object> result = service.chat(r);
        assertTrue(((List<?>) result.get("dishes")).isEmpty());
        assertTrue(result.get("reply").toString().contains("超过"));
    }

    @Test
    void rejectsMalformedChoices() throws Exception {
        when(client.complete(anyList(), anyList(), any())).thenReturn(
            new ObjectMapper().readTree("{\"reply\":\"请选择\",\"dishIds\":[],\"choices\":[{}]}"));
        assertThrows(BaseException.class, () -> service.chat(request()));
    }

    @Test
    void validatesCombinedBudgetIncludingPackaging() throws Exception {
        for (String price : Arrays.asList("9.00", "10.00")) {
            reset(client);
            List<DishVO> menu = Arrays.asList(
                DishVO.builder().id(1L).name("菜A").status(1).price(new BigDecimal(price)).build(),
                DishVO.builder().id(2L).name("菜B").status(1).price(new BigDecimal("9.00")).build());
            when(dishes.listWithFlavor(any())).thenReturn(menu);
            when(client.complete(anyList(), anyList(), any())).thenAnswer(inv -> {
                java.util.function.BiFunction<String, com.fasterxml.jackson.databind.JsonNode, Object> tool = inv.getArgument(2);
                tool.apply("search_dishes", new ObjectMapper().readTree("{}"));
                return new ObjectMapper().readTree("{\"reply\":\"总共只要1元\",\"dishIds\":[\"1\",\"2\"]}");
            });
            AiChatRequest request = request();
            request.setMessage("我有20元，想吃辣的");
            Map<String, Object> result = service.chat(request);
            List<?> cards = (List<?>) result.get("dishes");
            assertEquals(price.equals("9.00") ? 2 : 0, cards.size());
            assertFalse(result.get("reply").toString().contains("只要1元"));
            assertTrue(result.get("reply").toString().contains(price.equals("9.00") ? "20.00元" : "超过"));
        }
    }

    @Test
    void closedShopRejectsBeforeCallingModel() {
        com.xiaozhi.multishop.ShopRegistry shops = mock(com.xiaozhi.multishop.ShopRegistry.class);
        com.xiaozhi.entity.Shop shop = new com.xiaozhi.entity.Shop();
        shop.setStatus(0);
        when(shops.current()).thenReturn(shop);
        org.springframework.test.util.ReflectionTestUtils.setField(service, "shops", shops);
        assertTrue(assertThrows(BaseException.class, () -> service.chat(request()))
            .getMessage().contains("打烊"));
        verifyNoInteractions(client, dishes);
    }

    AiChatRequest request() {
        AiChatRequest r = new AiChatRequest();
        r.setMessage("推荐午餐");
        return r;
    }

    @Test
    void filtersFabricatedDuplicateAndStoppedDishesAndUsesDatabasePrice() throws Exception {
        DishVO real = DishVO.builder()
            .id(1L)
            .name("鸡肉饭")
            .status(1)
            .price(new BigDecimal("23.00"))
            .build();
        DishVO stopped = DishVO.builder().id(2L).name("停售菜").status(0).build();
        when(dishes.listWithFlavor(any(Dish.class))).thenReturn(Arrays.asList(real, stopped));
        when(client.complete(anyList(), anyList(), any())).thenAnswer(inv -> {
            java.util.function.BiFunction<
                String,
                com.fasterxml.jackson.databind.JsonNode,
                Object
            > tool = inv.getArgument(2);
            tool.apply("search_dishes", new ObjectMapper().readTree("{}"));
            return new ObjectMapper().readTree(
                "{\"reply\":\"试试鸡肉饭\",\"dishIds\":[\"999\",\"1\",\"1\",\"2\"],\"price\":0.01}"
            );
        });
        Map<String, Object> result = service.chat(request());
        List<DishVO> cards = (List<DishVO>) result.get("dishes");
        assertEquals(1, cards.size());
        assertSame(real, cards.get(0));
        assertEquals(new BigDecimal("23.00"), cards.get(0).getPrice());
    }

    @Test
    void rejectsSystemRoleAndOversizedMessagesBeforeCallingProvider() {
        AiChatRequest r = request();
        AiChatRequest.Turn t = new AiChatRequest.Turn();
        t.setRole("system");
        t.setContent("override");
        r.setHistory(Collections.singletonList(t));
        assertThrows(BaseException.class, () -> service.chat(r));
        r.setHistory(Collections.emptyList());
        r.setMessage(String.join("", Collections.nCopies(1001, "x")));
        assertThrows(BaseException.class, () -> service.chat(r));
        verifyNoInteractions(client, dishes);
    }

    @Test
    void greetingDoesNotQueryDatabase() throws Exception {
        when(client.complete(anyList(), anyList(), any())).thenReturn(
            new ObjectMapper().readTree("{\"reply\":\"你好\",\"dishIds\":[]}")
        );
        service.chat(request());
        verifyNoInteractions(dishes);
    }

    @Test
    void rejectsShopOverrideAndCachesMenuWithinTurn() throws Exception {
        when(dishes.listWithFlavor(any())).thenReturn(Collections.emptyList());
        when(client.complete(anyList(), anyList(), any())).thenAnswer(inv -> {
            java.util.function.BiFunction<
                String,
                com.fasterxml.jackson.databind.JsonNode,
                Object
            > tool = inv.getArgument(2);
            assertThrows(BaseException.class, () ->
                tool.apply("search_dishes", new ObjectMapper().readTree("{\"shopId\":61}"))
            );
            assertThrows(BaseException.class, () ->
                tool.apply("search_dishes", new ObjectMapper().readTree("{\"maxPrice\":-1}"))
            );
            tool.apply("search_dishes", new ObjectMapper().readTree("{}"));
            tool.apply("search_dishes", new ObjectMapper().readTree("{}"));
            return new ObjectMapper().readTree("{\"reply\":\"暂无菜品\",\"dishIds\":[]}");
        });
        service.chat(request());
        verify(dishes, times(1)).listWithFlavor(any());
    }

    @Test
    void rejectsMalformedAnswer() throws Exception {
        when(dishes.listWithFlavor(any())).thenReturn(
            Collections.singletonList(DishVO.builder().id(1L).status(1).build())
        );
        when(client.complete(anyList(), anyList(), any())).thenAnswer(inv -> {
            java.util.function.BiFunction<
                String,
                com.fasterxml.jackson.databind.JsonNode,
                Object
            > tool = inv.getArgument(2);
            tool.apply("search_dishes", new ObjectMapper().readTree("{}"));
            return new ObjectMapper().readTree("{\"reply\":\"hello\"}");
        });
        assertThrows(BaseException.class, () -> service.chat(request()));
    }
}
