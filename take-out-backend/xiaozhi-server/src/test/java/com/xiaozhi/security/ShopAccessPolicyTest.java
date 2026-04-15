package com.xiaozhi.security;

import static org.junit.jupiter.api.Assertions.*;

import com.xiaozhi.context.ShopContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class ShopAccessPolicyTest {

    @AfterEach
    void clear() {
        ShopContext.clear();
    }

    @Test
    void merchantCannotForgeAnotherShop() {
        assertEquals(7L, ShopAccessPolicy.resolveShop("MERCHANT", 7L, null));
        assertEquals(7L, ShopAccessPolicy.resolveShop("MERCHANT", 7L, 7L));
        assertThrows(SecurityException.class, () ->
            ShopAccessPolicy.resolveShop("MERCHANT", 7L, 8L)
        );
        assertThrows(SecurityException.class, () ->
            ShopAccessPolicy.resolveShop("MERCHANT", null, 8L)
        );
    }

    @Test
    void developerMustSelectShopAndUnknownRolesFailClosed() {
        assertEquals(8L, ShopAccessPolicy.resolveShop("DEVELOPER", null, 8L));
        assertThrows(SecurityException.class, () ->
            ShopAccessPolicy.resolveShop("DEVELOPER", null, null)
        );
        assertThrows(SecurityException.class, () -> ShopAccessPolicy.resolveShop("ADMIN", 1L, 1L));
        assertThrows(SecurityException.class, () -> ShopAccessPolicy.requireDeveloper("MERCHANT"));
    }

    @Test
    void contextNeverDefaultsToFirstShopOrLeaksToAnotherThread() throws Exception {
        assertThrows(IllegalStateException.class, ShopContext::requiredId);
        ShopContext.setCurrentId(7L);
        java.util.concurrent.FutureTask<Boolean> task = new java.util.concurrent.FutureTask<>(
            () -> {
                try {
                    ShopContext.requiredId();
                    return false;
                } catch (IllegalStateException expected) {
                    return true;
                }
            }
        );
        new Thread(task).start();
        assertTrue(task.get());
        assertEquals(7L, ShopContext.requiredId());
        ShopContext.clear();
        assertThrows(IllegalStateException.class, ShopContext::requiredId);
    }
}
