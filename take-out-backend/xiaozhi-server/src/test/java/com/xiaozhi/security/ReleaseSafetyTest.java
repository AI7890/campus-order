package com.xiaozhi.security;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

class ReleaseSafetyTest {

    @Test
    void simulatedPaymentsAreOnlyAllowedInExplicitDevMode() {
        MockEnvironment env = new MockEnvironment().withProperty("xiaozhi.payment.mode", "mock");
        PaymentSafety guard = new PaymentSafety(env);
        assertThrows(RuntimeException.class, guard::requireDevelopmentPayment);
        env.setActiveProfiles("dev");
        assertDoesNotThrow(guard::requireDevelopmentPayment);
        env.setActiveProfiles("dev", "prod");
        assertThrows(RuntimeException.class, guard::requireDevelopmentPayment);
        env.setActiveProfiles("dev");
        env.setProperty("xiaozhi.payment.mode", "disabled");
        assertThrows(RuntimeException.class, guard::requireDevelopmentPayment);
    }

    @Test
    void productionRejectsWeakSharedKeysAndSimulatedPayment() {
        MockEnvironment env = new MockEnvironment();
        env.setActiveProfiles("prod");
        ProductionSafety guard = new ProductionSafety(env);
        assertThrows(IllegalStateException.class, guard::afterPropertiesSet);
        env.setProperty("xiaozhi.jwt.admin-secret-key", "a".repeat(64));
        env.setProperty("xiaozhi.jwt.user-secret-key", "a".repeat(64));
        assertThrows(IllegalStateException.class, guard::afterPropertiesSet);
        env.setProperty("xiaozhi.jwt.user-secret-key", "b".repeat(64));
        assertDoesNotThrow(guard::afterPropertiesSet);
        env.setProperty("xiaozhi.payment.mode", "mock");
        assertThrows(IllegalStateException.class, guard::afterPropertiesSet);
    }

    @Test
    void unverifiedPaymentCallbacksCannotConfirmOrders() {
        assertEquals(
            503,
            new com.xiaozhi.controller.nofity.PayNotifyController()
                .paySuccessNotify()
                .getStatusCodeValue()
        );
    }
}
