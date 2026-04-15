package com.xiaozhi.mapper;

import com.xiaozhi.aspect.AutoFillAspect;
import com.xiaozhi.context.BaseContext;
import com.xiaozhi.context.ShopContext;
import com.xiaozhi.entity.Dish;
import java.io.InputStream;
import java.time.LocalDateTime;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.mapping.BoundSql;
import org.apache.ibatis.session.Configuration;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.reflect.MethodSignature;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class DishUpdateTimeTest {

    @AfterEach
    void clearContext() {
        ShopContext.clear();
        BaseContext.removeCurrentId();
    }

    @Test
    void editsAndStatusChangesPersistAutoFilledTime() throws Exception {
        ShopContext.setCurrentId(1L);
        BaseContext.setCurrentId(1L);
        Configuration configuration = new Configuration();
        try (InputStream input = getClass().getResourceAsStream("/mapper/DishMapper.xml")) {
            new XMLMapperBuilder(input, configuration, "mapper/DishMapper.xml",
                configuration.getSqlFragments()).parse();
        }
        for (boolean statusOnly : new boolean[] {false, true}) {
            Dish dish = new Dish();
            dish.setId(1L);
            dish.setUpdateTime(LocalDateTime.of(2020, 1, 1, 0, 0));
            if (statusOnly) {
                dish.setStatus(0);
            } else {
                dish.setName("修改后的菜品");
            }
            JoinPoint point = mock(JoinPoint.class);
            MethodSignature signature = mock(MethodSignature.class);
            when(point.getSignature()).thenReturn(signature);
            when(signature.getMethod()).thenReturn(DishMapper.class.getMethod("update", Dish.class));
            when(point.getArgs()).thenReturn(new Object[] {dish});
            LocalDateTime before = LocalDateTime.now();
            new AutoFillAspect().autoFill(point);
            assertFalse(dish.getUpdateTime().isBefore(before));
            BoundSql sql = configuration.getMappedStatement(
                "com.xiaozhi.mapper.DishMapper.update").getBoundSql(dish);
            assertTrue(sql.getSql().contains("update_time = ?"));
            assertTrue(sql.getParameterMappings().stream()
                .anyMatch(mapping -> "updateTime".equals(mapping.getProperty())));
        }
    }
}
