package com.xiaozhi.security;

import com.xiaozhi.exception.OrderBusinessException;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.stereotype.Component;

/** Test payments must never be available in production. Real settlement is not yet integrated. */
@Component
public class PaymentSafety {

    private final Environment environment;

    public PaymentSafety(Environment environment) {
        this.environment = environment;
    }

    public void requireDevelopmentPayment() {
        if (
            !environment.acceptsProfiles(Profiles.of("dev")) ||
            environment.acceptsProfiles(Profiles.of("prod")) ||
            !"mock".equals(environment.getProperty("xiaozhi.payment.mode", "disabled"))
        ) {
            throw new OrderBusinessException("在线支付尚未开通，请联系商家；当前不会扣款");
        }
    }
}
