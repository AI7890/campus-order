package com.xiaozhi.cache;

import com.xiaozhi.context.ShopContext;
import com.xiaozhi.dto.SetmealDTO;
import com.xiaozhi.service.SetmealService;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.data.redis.core.*;
import org.springframework.test.util.ReflectionTestUtils;
import static org.mockito.Mockito.*;

class SetmealCacheTest {
    @AfterEach void clear() { ShopContext.clear(); }

    @Test void cachesWithoutExpiryAndReusesEmptyResults() {
        ShopContext.setCurrentId(1L);
        RedisTemplate redis = mock(RedisTemplate.class);
        ValueOperations values = mock(ValueOperations.class);
        SetmealService service = mock(SetmealService.class);
        when(redis.opsForValue()).thenReturn(values);
        when(service.list(any())).thenReturn(Collections.emptyList());
        com.xiaozhi.controller.user.SetmealController controller = new com.xiaozhi.controller.user.SetmealController();
        ReflectionTestUtils.setField(controller, "redisTemplate", redis);
        ReflectionTestUtils.setField(controller, "setmealService", service);
        controller.list(13L);
        verify(values).set("xiaozhi:setmeal:1:13", Collections.emptyList());
        when(values.get("xiaozhi:setmeal:1:13")).thenReturn(Collections.emptyList());
        controller.list(13L);
        verify(service, times(1)).list(any());
    }

    @Test void differentShopsUseDifferentKeys() {
        RedisTemplate redis = mock(RedisTemplate.class);
        ValueOperations values = mock(ValueOperations.class);
        SetmealService service = mock(SetmealService.class);
        when(redis.opsForValue()).thenReturn(values);
        when(service.list(any())).thenReturn(Collections.emptyList());
        com.xiaozhi.controller.user.SetmealController controller = new com.xiaozhi.controller.user.SetmealController();
        ReflectionTestUtils.setField(controller, "redisTemplate", redis);
        ReflectionTestUtils.setField(controller, "setmealService", service);
        ShopContext.setCurrentId(1L);
        controller.list(13L);
        ShopContext.setCurrentId(2L);
        controller.list(13L);
        verify(values).set("xiaozhi:setmeal:1:13", Collections.emptyList());
        verify(values).set("xiaozhi:setmeal:2:13", Collections.emptyList());
    }

    @Test void allWritesInvalidateOnlyCurrentShop() {
        ShopContext.setCurrentId(1L);
        RedisTemplate redis = mock(RedisTemplate.class);
        SetmealService service = mock(SetmealService.class);
        Set<String> keys = Collections.singleton("xiaozhi:setmeal:1:13");
        when(redis.keys("xiaozhi:setmeal:1:*")).thenReturn(keys);
        com.xiaozhi.controller.admin.SetmealController controller = new com.xiaozhi.controller.admin.SetmealController();
        ReflectionTestUtils.setField(controller, "redisTemplate", redis);
        ReflectionTestUtils.setField(controller, "setmealService", service);
        controller.save(new SetmealDTO());
        controller.update(new SetmealDTO());
        controller.delete(Collections.singletonList(1L));
        controller.startOrStop(0, 1L);
        controller.startOrStop(1, 1L);
        verify(redis, times(5)).keys("xiaozhi:setmeal:1:*");
        verify(redis, times(5)).delete(keys);
    }
}
