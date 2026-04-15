package com.xiaozhi.mapper;

import com.xiaozhi.aspect.AutoFillAspect;
import com.xiaozhi.context.BaseContext;
import com.xiaozhi.context.ShopContext;
import com.xiaozhi.entity.Setmeal;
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

class SetmealUpdateTimeTest {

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
        configuration.getTypeAliasRegistry().registerAlias("Setmeal", Setmeal.class);
        try (InputStream input = getClass().getResourceAsStream("/mapper/SetmealMapper.xml")) {
            new XMLMapperBuilder(input, configuration, "mapper/SetmealMapper.xml",
                configuration.getSqlFragments()).parse();
        }
        for (boolean statusOnly : new boolean[] {false, true}) {
            Setmeal setmeal = new Setmeal();
            setmeal.setId(1L);
            setmeal.setUpdateTime(LocalDateTime.of(2020, 1, 1, 0, 0));
            if (statusOnly) {
                setmeal.setStatus(0);
            } else {
                setmeal.setName("修改后的套餐");
                setmeal.setCategoryId(13L);
            }
            JoinPoint point = mock(JoinPoint.class);
            MethodSignature signature = mock(MethodSignature.class);
            when(point.getSignature()).thenReturn(signature);
            when(signature.getMethod()).thenReturn(SetmealMapper.class.getMethod("update", Setmeal.class));
            when(point.getArgs()).thenReturn(new Object[] {setmeal});
            LocalDateTime before = LocalDateTime.now();
            new AutoFillAspect().autoFill(point);
            assertFalse(setmeal.getUpdateTime().isBefore(before));
            BoundSql sql = configuration.getMappedStatement(
                "com.xiaozhi.mapper.SetmealMapper.update").getBoundSql(setmeal);
            assertTrue(sql.getSql().contains("update_time = ?"));
            assertTrue(sql.getSql().contains("update_user = ?"));
            assertTrue(sql.getSql().contains("shop_id = 1"));
            if (statusOnly) {
                assertFalse(sql.getSql().contains("name ="));
                assertFalse(sql.getSql().contains("price ="));
                assertFalse(sql.getSql().contains("image ="));
                assertTrue(sql.getSql().contains("status = ?"));
            } else {
                assertTrue(sql.getSql().contains("category_id = ?"));
            }
            assertTrue(sql.getParameterMappings().stream()
                .anyMatch(mapping -> "updateTime".equals(mapping.getProperty())));
        }
    }
}
