package com.xiaozhi.security;

import org.springframework.beans.factory.InitializingBean;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.stereotype.Component;

@Component
public class ProductionSafety implements InitializingBean {

    private final Environment env;

    public ProductionSafety(Environment env) {
        this.env = env;
    }

    @Override
    public void afterPropertiesSet() {
        if (!env.acceptsProfiles(Profiles.of("prod"))) return;
        if (env.acceptsProfiles(Profiles.of("dev"))) throw new IllegalStateException(
            "prod cannot run with dev"
        );
        String admin = env.getProperty("xiaozhi.jwt.admin-secret-key", "");
        String user = env.getProperty("xiaozhi.jwt.user-secret-key", "");
        if (
            admin.length() < 32 || user.length() < 32 || admin.equals(user)
        ) throw new IllegalStateException(
            "Production requires distinct random JWT secrets of at least 32 characters"
        );
        if (
            !"disabled".equals(env.getProperty("xiaozhi.payment.mode", "disabled"))
        ) throw new IllegalStateException(
            "Real merchant payment integration has not been completed; production payments must remain disabled"
        );
    }
}
