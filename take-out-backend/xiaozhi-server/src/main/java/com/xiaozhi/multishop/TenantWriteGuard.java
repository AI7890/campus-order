package com.xiaozhi.multishop;

import com.xiaozhi.context.ShopContext;
import com.xiaozhi.exception.BaseException;
import java.util.*;
import org.apache.ibatis.executor.Executor;
import org.apache.ibatis.mapping.*;
import org.apache.ibatis.plugin.*;
import org.springframework.beans.BeanWrapperImpl;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/** 在实际写入之前验证所有关联对象，避免把外店菜品加入本店套餐等间接越权。 */
@Component
@Intercepts(
    @Signature(
        type = Executor.class,
        method = "update",
        args = { MappedStatement.class, Object.class }
    )
)
public class TenantWriteGuard implements Interceptor {

    private final JdbcTemplate jdbc;
    private static final Map<String, String> TABLES = new HashMap<>();

    static {
        TABLES.put("CategoryMapper", "category");
        TABLES.put("DishMapper", "dish");
        TABLES.put("SetmealMapper", "setmeal");
        TABLES.put("OrdersMapper", "orders");
        TABLES.put("ShoppingCartMapper", "shopping_cart");
        TABLES.put("DishFlavorMapper", "dish_flavor");
        TABLES.put("SetmealDishMapper", "setmeal_dish");
        TABLES.put("OrderDetailMapper", "order_detail");
    }

    public TenantWriteGuard(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Object intercept(Invocation invocation) throws Throwable {
        MappedStatement ms = (MappedStatement) invocation.getArgs()[0];
        String[] parts = ms.getId().split("\\.");
        String table = TABLES.get(parts[parts.length - 2]);
        if (table != null) {
            ShopContext.requiredId();
            inspect(
                invocation.getArgs()[1],
                table,
                ms.getSqlCommandType() != SqlCommandType.INSERT,
                Collections.newSetFromMap(new IdentityHashMap<>())
            );
        }
        return invocation.proceed();
    }

    private void own(String table, Object id) {
        if (id == null) return;
        Long shop = ShopContext.requiredId();
        String query = "select count(*) from " + table + " where id=? and shop_id=?";
        List<Object> args = new ArrayList<>(Arrays.asList(id, shop));
        if (
            (table.equals("orders") || table.equals("shopping_cart")) && ShopContext.userId() != 0
        ) {
            query += " and user_id=?";
            args.add(ShopContext.userId());
        }
        if (jdbc.queryForObject(query, Integer.class, args.toArray()) != 1) throw new BaseException(
            "数据不存在或不属于当前店铺"
        );
    }

    private void inspect(Object value, String table, boolean ownId, Set<Object> visited) {
        if (value == null || !visited.add(value)) return;
        if (value instanceof Map) {
            for (Object v : ((Map<?, ?>) value).values()) inspect(v, table, ownId, visited);
            return;
        }
        if (value instanceof Iterable) {
            for (Object v : (Iterable<?>) value) inspect(v, table, ownId, visited);
            return;
        }
        if (!value.getClass().getName().startsWith("com.xiaozhi.entity.")) return;
        BeanWrapperImpl bean = new BeanWrapperImpl(value);
        String[][] refs = {
            { "categoryId", "category" },
            { "dishId", "dish" },
            { "setmealId", "setmeal" },
            { "orderId", "orders" },
        };
        for (String[] ref : refs)
            if (bean.isReadableProperty(ref[0])) own(ref[1], bean.getPropertyValue(ref[0]));
        if (ownId && bean.isReadableProperty("id")) own(table, bean.getPropertyValue("id"));
    }

    public Object plugin(Object target) {
        return Plugin.wrap(target, this);
    }
}
