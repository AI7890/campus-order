package com.xiaozhi.cache;

import com.xiaozhi.context.ShopContext;
import com.xiaozhi.dto.DishDTO;
import com.xiaozhi.service.DishService;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.data.redis.core.*;
import org.springframework.test.util.ReflectionTestUtils;
import static org.mockito.Mockito.*;

class DishCacheTest {
    @AfterEach void clear() { ShopContext.clear(); }

    @Test void cachesWithoutExpiryAndReusesEmptyResults() {
        ShopContext.setCurrentId(1L);
        RedisTemplate redis = mock(RedisTemplate.class);
        ValueOperations values = mock(ValueOperations.class);
        DishService service = mock(DishService.class);
        when(redis.opsForValue()).thenReturn(values);
        when(service.listWithFlavor(any())).thenReturn(Collections.emptyList());
        com.xiaozhi.controller.user.DishController controller = new com.xiaozhi.controller.user.DishController();
        ReflectionTestUtils.setField(controller, "redisTemplate", redis);
        ReflectionTestUtils.setField(controller, "dishService", service);
        controller.list(11L);
        verify(values).set("xiaozhi:dish:1:11", Collections.emptyList());
        when(values.get("xiaozhi:dish:1:11")).thenReturn(Collections.emptyList());
        controller.list(11L);
        verify(service, times(1)).listWithFlavor(any());
    }

    @Test void allWritesInvalidateOnlyCurrentShop() {
        ShopContext.setCurrentId(1L);
        RedisTemplate redis = mock(RedisTemplate.class);
        DishService service = mock(DishService.class);
        Set<String> keys = Collections.singleton("xiaozhi:dish:1:11");
        when(redis.keys("xiaozhi:dish:1:*")).thenReturn(keys);
        com.xiaozhi.controller.admin.DishController controller = new com.xiaozhi.controller.admin.DishController();
        ReflectionTestUtils.setField(controller, "redisTemplate", redis);
        ReflectionTestUtils.setField(controller, "dishService", service);
        controller.save(new DishDTO());
        controller.update(new DishDTO());
        controller.delete(Collections.singletonList(1L));
        controller.startOrStop(0, 1L);
        controller.startOrStop(1, 1L);
        verify(redis, times(5)).keys("xiaozhi:dish:1:*");
        verify(redis, times(5)).delete(keys);
    }
}
