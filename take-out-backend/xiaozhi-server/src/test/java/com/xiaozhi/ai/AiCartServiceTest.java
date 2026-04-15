package com.xiaozhi.ai;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.xiaozhi.dto.ShoppingCartDTO;
import com.xiaozhi.entity.*;
import com.xiaozhi.exception.BaseException;
import com.xiaozhi.mapper.*;
import com.xiaozhi.service.ShoppingCartService;
import java.util.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.redis.core.*;

class AiCartServiceTest {

    DishMapper dishes = mock(DishMapper.class);
    DishFlavorMapper flavors = mock(DishFlavorMapper.class);
    ShoppingCartService cart = mock(ShoppingCartService.class);
    RedisTemplate redis = mock(RedisTemplate.class);
    ValueOperations values = mock(ValueOperations.class);
    AiCartService service = new AiCartService(dishes, flavors, cart, redis);
    AiCartService.Selection selection = new AiCartService.Selection();
    com.xiaozhi.multishop.ShopRegistry shops = mock(com.xiaozhi.multishop.ShopRegistry.class);
    Shop shop = new Shop();

    @BeforeEach
    void setup() {
        shop.setStatus(1);
        when(shops.current()).thenReturn(shop);
        org.springframework.test.util.ReflectionTestUtils.setField(service, "shops", shops);
        when(redis.opsForValue()).thenReturn(values);
        when(values.get("SHOP_STATUS")).thenReturn(1);
        selection.setDishId(1L);
        when(dishes.selectById(1L)).thenReturn(Dish.builder().id(1L).status(1).build());
        when(flavors.selectByDishId(1L)).thenReturn(
            Collections.singletonList(
                DishFlavor.builder().id(7L).name("辣度").value("[\"不辣\",\"微辣\"]").build()
            )
        );
    }

    @Test
    void rejectsClosedShop() {
        shop.setStatus(0);
        assertThrows(BaseException.class, () -> service.add(selection));
        verifyNoInteractions(cart);
    }

    @Test
    void rejectsDeletedOrStoppedDish() {
        when(dishes.selectById(1L)).thenReturn(null);
        assertThrows(BaseException.class, () -> service.add(selection));
        when(dishes.selectById(1L)).thenReturn(Dish.builder().id(1L).status(0).build());
        assertThrows(BaseException.class, () -> service.add(selection));
        verifyNoInteractions(cart);
    }

    @Test
    void requiresCurrentValidFlavor() {
        assertThrows(BaseException.class, () -> service.add(selection));
        selection.setFlavors(Collections.singletonMap("7", "伪造口味"));
        assertThrows(BaseException.class, () -> service.add(selection));
        verifyNoInteractions(cart);
    }

    @Test
    void addsOneDishWithValidatedFlavorThroughExistingCart() {
        selection.setFlavors(Collections.singletonMap("7", "不辣"));
        service.add(selection);
        ArgumentCaptor<ShoppingCartDTO> dto = ArgumentCaptor.forClass(ShoppingCartDTO.class);
        verify(cart).addShoppingCart(dto.capture());
        assertEquals(1L, dto.getValue().getDishId());
        assertEquals("不辣", dto.getValue().getDishFlavor());
        assertNull(dto.getValue().getSetmealId());
    }
}
