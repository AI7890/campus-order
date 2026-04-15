package com.xiaozhi.ai;

import static org.junit.jupiter.api.Assertions.*;

import com.xiaozhi.entity.Dish;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.Test;

class MenuQueryTest {

    @org.junit.jupiter.api.BeforeEach
    void scope() {
        com.xiaozhi.context.ShopContext.setCurrentId(42L);
    }

    @org.junit.jupiter.api.AfterEach
    void clear() {
        com.xiaozhi.context.ShopContext.clear();
    }

    @Test
    void fullAiMenuAndCategoryMenuBothKeepOnSaleFilter() {
        Configuration config = new Configuration();
        new XMLMapperBuilder(
            getClass().getResourceAsStream("/mapper/DishMapper.xml"),
            config,
            "mapper/DishMapper.xml",
            config.getSqlFragments()
        ).parse();
        Dish all = new Dish();
        all.setStatus(1);
        String allSql = config
            .getMappedStatement("com.xiaozhi.mapper.DishMapper.list")
            .getBoundSql(all)
            .getSql();
        assertTrue(allSql.contains("shop_id = 42"));
        assertTrue(allSql.contains("status = 1"));
        assertFalse(allSql.contains("category_id ="));
        all.setCategoryId(3L);
        String categorySql = config
            .getMappedStatement("com.xiaozhi.mapper.DishMapper.list")
            .getBoundSql(all)
            .getSql();
        assertTrue(categorySql.contains("category_id ="));
        assertTrue(categorySql.contains("status = 1"));
    }
}
