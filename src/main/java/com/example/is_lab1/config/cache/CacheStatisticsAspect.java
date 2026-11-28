package com.example.is_lab1.config.cache;

import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.annotation.After;
import org.aspectj.lang.annotation.Aspect;
import org.infinispan.manager.EmbeddedCacheManager;
import org.infinispan.stats.Stats;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.util.concurrent.atomic.AtomicBoolean;

@Slf4j
@Aspect
@Component
@Order(Ordered.LOWEST_PRECEDENCE - 2)
public class CacheStatisticsAspect {
    private final EmbeddedCacheManager manager;
    private final AtomicBoolean enabled;

    public CacheStatisticsAspect(EmbeddedCacheManager manager,
                                 @Value("${app.jpa-cache.log-statistics}") boolean enabled) {
        this.manager = manager;
        this.enabled = new AtomicBoolean(enabled);
    }

    public boolean isEnabled() {
        return enabled.get();
    }

    public void setEnabled(boolean enabled) {
        this.enabled.set(enabled);
    }

    @After("execution(public * com.example.is_lab1.services.HouseService.*(..))"
            + " || execution(public * com.example.is_lab1.services.FlatService.*(..))")
    public void logStatistics() {
        if (!isEnabled()) {
            return;
        }
        for (Class<?> type : EclipseLinkCacheConfig.CACHED_TYPES) {
            Stats stats = manager.getCache(type.getName()).getAdvancedCache().getStats();
            log.info("JPA L2 cache region={} hits={} misses={}", type.getSimpleName(), stats.getHits(), stats.getMisses());
        }
    }
}
