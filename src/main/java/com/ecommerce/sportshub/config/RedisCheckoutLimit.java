package com.ecommerce.sportshub.config;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.beans.factory.annotation.Value;
import java.util.List;
import java.nio.charset.StandardCharsets;

@Component
@ConditionalOnProperty(name = "sports.redis.enabled", havingValue = "true")
public class RedisCheckoutLimit {
    private final StringRedisTemplate redis;
    private final int maxRequests;
    private final long windowSeconds;
    private static final DefaultRedisScript<Long> SCRIPT = new DefaultRedisScript<>("""
            local n = redis.call('INCR', KEYS[1])
            if n == 1 then redis.call('EXPIRE', KEYS[1], ARGV[1]) end
            return n
            """, Long.class);

    public RedisCheckoutLimit(StringRedisTemplate redis,
            @Value("${sports.checkout.limit:60}") int maxRequests,
            @Value("${sports.checkout.window-seconds:60}") long windowSeconds) {
        this.redis = redis;
        if (maxRequests < 1 || windowSeconds < 1) throw new IllegalArgumentException("Invalid rate limit");
        this.maxRequests = maxRequests;
        this.windowSeconds = windowSeconds;
    }

    public boolean allow(String customer) {
        // Avoid storing email addresses in Redis.
        String hash;
        try {
            hash = java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256")
                    .digest(customer.getBytes(StandardCharsets.UTF_8)));
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
        Long count = redis.execute(SCRIPT, List.of("sportshub:checkout:" + hash), Long.toString(windowSeconds));
        return count != null && count <= maxRequests;
    }

    public long windowSeconds() { return windowSeconds; }
}
