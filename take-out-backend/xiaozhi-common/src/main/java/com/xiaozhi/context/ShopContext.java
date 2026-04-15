package com.xiaozhi.context;

/** 服务端验证后的店铺上下文；缺失时拒绝访问，禁止默认为第一家店铺。 */
public final class ShopContext {

    private static final ThreadLocal<Long> USER = new ThreadLocal<>();

    public static void setUser(Long id) {
        USER.set(id);
    }

    public static long userId() {
        return USER.get() == null ? 0 : USER.get();
    }

    private static final ThreadLocal<Long> SHOP = new ThreadLocal<>();

    private ShopContext() {}

    public static void setCurrentId(Long id) {
        if (id == null || id <= 0) throw new IllegalArgumentException("无效的店铺编号");
        SHOP.set(id);
    }

    public static Long requiredId() {
        Long id = SHOP.get();
        if (id == null) throw new IllegalStateException("请先选择店铺");
        return id;
    }

    public static void clear() {
        SHOP.remove();
        USER.remove();
    }
}
