package com.platolisto.restaurant_backend.security;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertThrows;

class FeedbackRateLimitServiceTest {

    @Test
    void blocksAfterMaxAttempts() {
        FeedbackRateLimitService service = new FeedbackRateLimitService(2, 10);
        String key = "feedback:ip:127.0.0.1";
        service.record(key);
        service.record(key);
        assertThrows(RateLimitExceededException.class, () -> service.assertAllowed(key));
    }
}
