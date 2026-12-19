package com.ecommerce.sportshub.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.*;
import org.springframework.web.servlet.HandlerInterceptor;
import jakarta.servlet.http.*;
import org.springframework.dao.DataAccessException;
import lombok.RequiredArgsConstructor;

@Configuration
@ConditionalOnProperty(name = "sports.redis.enabled", havingValue = "true")
@RequiredArgsConstructor
public class CheckoutLimitConfig implements WebMvcConfigurer {
    private final RedisCheckoutLimit limit;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new HandlerInterceptor() {
            @Override
            public boolean preHandle(HttpServletRequest req, HttpServletResponse res, Object handler) throws Exception {
                if (!"POST".equals(req.getMethod()) || req.getUserPrincipal() == null) return true;
                try {
                    if (limit.allow(req.getUserPrincipal().getName())) return true;
                    res.setStatus(429);
                    res.setHeader("Retry-After", Long.toString(limit.windowSeconds()));
                    res.setContentType("application/json");
                    res.getWriter().write("{\"message\":\"Checkout rate limit exceeded\"}");
                } catch (DataAccessException unavailable) {
                    res.setStatus(503);
                    res.setContentType("application/json");
                    res.getWriter().write("{\"message\":\"Checkout temporarily unavailable\"}");
                }
                return false;
            }
        }).addPathPatterns("/order/create");
    }
}
