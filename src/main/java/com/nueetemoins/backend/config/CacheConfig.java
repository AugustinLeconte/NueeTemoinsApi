package com.nueetemoins.backend.config;

import java.time.Duration;
import java.util.List;


import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.caffeine.CaffeineCache;
import org.springframework.cache.support.SimpleCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;

import com.github.benmanes.caffeine.cache.Caffeine;

@Configuration
@EnableCaching(order = Ordered.LOWEST_PRECEDENCE - 1) // le cache passe avant la transaction
public class CacheConfig {

    @Bean
    CacheManager cacheManager() {
        SimpleCacheManager m = new SimpleCacheManager();
        m.setCaches(List.of(
            cache("cardList", 200, Duration.ofHours(6)),
            cache("cardOne", 2000, Duration.ofHours(6)),
            cache("saintsOfDay", 200, Duration.ofHours(6)),
            cache("shopPool", 1, Duration.ofHours(6)),
            cache("packPool", 1, Duration.ofHours(6)),
            cache("cardSummary", 3000, Duration.ofHours(6)),
            cache("cardNames", 20, Duration.ofHours(6)),
            cache("dailyChallengeIds", 10, Duration.ofDays(2)),
            cache("leaderboardStats", 1, Duration.ofMinutes(2)),
            cache("profiles", 2000, Duration.ofMinutes(10))
        ));
        return m;
    }

    private static CaffeineCache cache(String name, int max, Duration ttl) {
        return new CaffeineCache(name, Caffeine.newBuilder()
            .maximumSize(max).expireAfterWrite(ttl).build());
    }
}