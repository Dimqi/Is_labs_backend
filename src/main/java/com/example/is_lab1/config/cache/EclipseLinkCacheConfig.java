package com.example.is_lab1.config.cache;

import com.example.is_lab1.entities.Coordinates;
import com.example.is_lab1.entities.Flat;
import com.example.is_lab1.entities.House;
import org.eclipse.persistence.sessions.SessionCustomizer;
import org.infinispan.configuration.cache.ConfigurationBuilder;
import org.infinispan.configuration.cache.StorageType;
import org.infinispan.manager.DefaultCacheManager;
import org.infinispan.manager.EmbeddedCacheManager;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;
import java.util.List;

@Configuration
public class EclipseLinkCacheConfig {
    static final String CACHE_MANAGER = "app.infinispan-cache-manager";
    static final List<Class<?>> CACHED_TYPES = List.of(Coordinates.class, House.class, Flat.class);

    @Bean(destroyMethod = "stop")
    EmbeddedCacheManager jpaCacheManager(
            @Value("${app.jpa-cache.max-entries}") long maxEntries,
            @Value("${app.jpa-cache.max-idle}") Duration maxIdle) {
        ConfigurationBuilder region = new ConfigurationBuilder();
        region.memory().storage(StorageType.HEAP).maxCount(maxEntries);
        region.expiration().maxIdle(maxIdle.toMillis()).wakeUpInterval(10_000);
        region.statistics().enable();
        DefaultCacheManager manager = new DefaultCacheManager();
        for (Class<?> type : CACHED_TYPES) {
            manager.defineConfiguration(type.getName(), region.build());
        }
        return manager;
    }

    @Bean
    SessionCustomizer infinispanSessionCustomizer(EmbeddedCacheManager manager) {
        return session -> {
            session.setProperty(CACHE_MANAGER, manager);
            for (Class<?> type : CACHED_TYPES) {
                session.getDescriptor(type).getCachePolicy().setIdentityMapClass(InfinispanIdentityMap.class);
            }
        };
    }
}
