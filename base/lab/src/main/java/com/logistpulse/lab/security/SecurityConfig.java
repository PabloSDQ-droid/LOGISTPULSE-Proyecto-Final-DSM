package com.logistpulse.lab.security;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.data.redis.core.StringRedisTemplate;

@Configuration
public class SecurityConfig {

    @Bean
    ApiKeyRegistry apiKeyRegistry(LabSecurityProperties props) {
        ApiKeyRegistry registry = ApiKeyRegistry.parse(props.getApiKeys());
        if (props.isEnabled() && registry.isEmpty()) {
            throw new IllegalStateException(
                    "lab.security.enabled=true pero lab.security.api-keys está vacío"
            );
        }
        return registry;
    }

    @Bean
    RateLimiter rateLimiter(
            LabSecurityProperties props,
            ObjectProvider<StringRedisTemplate> redis
    ) {
        LabSecurityProperties.RateLimit rl = props.getRateLimit();
        if ("redis".equalsIgnoreCase(rl.getStore())) {
            return new RedisRateLimiter(
                    redis.getObject(), rl.getBurst(), rl.getRefillPerSecond()
            );
        }
        return new InMemoryRateLimiter(rl.getBurst(), rl.getRefillPerSecond());
    }

    @Bean
    FilterRegistrationBean<ActuatorSecurityFilter> actuatorSecurityFilter(
            ApiKeyRegistry keys
    ) {
        var registration = new FilterRegistrationBean<>(
                new ActuatorSecurityFilter(keys)
        );
        registration.addUrlPatterns("/actuator", "/actuator/*");
        registration.setOrder(Ordered.HIGHEST_PRECEDENCE + 10);
        return registration;
    }
}