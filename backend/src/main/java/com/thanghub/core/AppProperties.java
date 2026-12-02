package com.thanghub.core;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app")
public record AppProperties(String allowedEmail, Jwt jwt, Refresh refresh, String frontendUrl) {

    public record Jwt(String secret, Duration accessTtl) {}

    public record Refresh(Duration ttl, boolean cookieSecure) {}
}
