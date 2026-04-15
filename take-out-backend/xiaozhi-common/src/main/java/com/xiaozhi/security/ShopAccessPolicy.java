package com.xiaozhi.security;

/** 店铺权限规则。角色和绑定店铺必须取自数据库，不能信任客户端声明。 */
public final class ShopAccessPolicy {

    public static final String DEVELOPER = "DEVELOPER";
    public static final String MERCHANT = "MERCHANT";

    private ShopAccessPolicy() {}

    public static Long resolveShop(String role, Long boundShopId, Long requestedShopId) {
        if (DEVELOPER.equals(role)) {
            if (requestedShopId == null || requestedShopId <= 0) {
                throw new SecurityException("请先选择需要管理的店铺");
            }
            return requestedShopId;
        }
        if (!MERCHANT.equals(role) || boundShopId == null || boundShopId <= 0) {
            throw new SecurityException("账号没有有效的店铺权限");
        }
        if (requestedShopId != null && !boundShopId.equals(requestedShopId)) {
            throw new SecurityException("无权访问其他店铺");
        }
        return boundShopId;
    }

    public static void requireDeveloper(String role) {
        if (!DEVELOPER.equals(role)) throw new SecurityException("仅开发者可管理店铺和商户账号");
    }
}
