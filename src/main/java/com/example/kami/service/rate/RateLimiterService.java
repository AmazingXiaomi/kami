package com.example.kami.service.rate;

import com.example.kami.exception.RateLimitExceededException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class RateLimiterService {

    private static final Logger log = LoggerFactory.getLogger(RateLimiterService.class);

    private final Map<String, RateBucket> buckets = new ConcurrentHashMap<>();

    public void tryConsume(String key, int limit, Duration window) {
        long now = System.currentTimeMillis();
        RateBucket bucket = buckets.compute(key, (k, existing) -> {
            if (existing == null || existing.expired(now, window)) {
                return new RateBucket(now);
            }
            return existing;
        });

        synchronized (bucket) {
            if (bucket.expired(now, window)) {
                bucket.reset(now);
            }

            if (bucket.count >= limit) {
                log.warn("Rate limit exceeded for key {}", key);
                throw new RateLimitExceededException("Rate limit exceeded. Please try again later.");
            }
            bucket.count++;
        }
    }

    private static final class RateBucket {
        private long windowStartMs;
        private int count;

        private RateBucket(long windowStartMs) {
            this.windowStartMs = windowStartMs;
            this.count = 0;
        }

        private boolean expired(long now, Duration window) {
            return now - windowStartMs >= window.toMillis();
        }

        private void reset(long now) {
            this.windowStartMs = now;
            this.count = 0;
        }
    }
}
