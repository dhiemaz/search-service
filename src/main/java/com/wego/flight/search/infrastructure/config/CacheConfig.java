package com.wego.flight.search.infrastructure.config;

import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.caffeine.CaffeineCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.TimeUnit;

// Caffeine (in-memory) is sufficient here because airport/airline master data is small
// (< 100 rows), static, and identical across app instances. No need for a distributed
// cache like Valkey/Redis until we scale to multiple instances with shared mutable state.
@Configuration
@EnableCaching
public class CacheConfig {

    public static final String AIRPORTS_CACHE = "airports";
    public static final String AIRLINES_CACHE = "airlines";

    @Value("${cache.ttl-minutes:60}")
    private long ttlMinutes;

    @Value("${cache.max-size:100}")
    private long maxSize;

    @Bean
    public CacheManager cacheManager() {
        CaffeineCacheManager cacheManager = new CaffeineCacheManager(AIRPORTS_CACHE, AIRLINES_CACHE);
        cacheManager.setCaffeine(Caffeine.newBuilder()
                .maximumSize(maxSize)
                .expireAfterWrite(ttlMinutes, TimeUnit.MINUTES));
        return cacheManager;
    }
}
