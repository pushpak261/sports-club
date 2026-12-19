package com.ecommerce.sportshub.config;

import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import java.util.List;
import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.*;

class RedisCheckoutLimitTest {
    @Test
    void rejectsRequestsBeyondConfiguredLimit() {
        var redis = mock(StringRedisTemplate.class);
        when(redis.execute(org.mockito.ArgumentMatchers.<RedisScript<Long>>any(), anyList(), eq("60")))
                .thenReturn(1L, 2L, 3L);
        var guard = new RedisCheckoutLimit(redis, 2, 60);
        assertTrue(guard.allow("customer@example.test"));
        assertTrue(guard.allow("customer@example.test"));
        assertFalse(guard.allow("customer@example.test"));
        verify(redis, times(3)).execute(org.mockito.ArgumentMatchers.<RedisScript<Long>>any(),
                argThat(keys -> keys.size() == 1 && keys.getFirst().matches("sportshub:checkout:[0-9a-f]{64}")), eq("60"));
    }
}
