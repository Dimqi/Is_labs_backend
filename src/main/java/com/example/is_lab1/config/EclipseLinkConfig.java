package com.example.is_lab1.config;

import jakarta.persistence.SharedCacheMode;
import org.eclipse.persistence.config.PersistenceUnitProperties;
import org.eclipse.persistence.sessions.SessionCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
import org.springframework.orm.jpa.vendor.EclipseLinkJpaVendorAdapter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.retry.annotation.EnableRetry;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.EnableTransactionManagement;

import javax.sql.DataSource;
import java.util.HashMap;
import java.util.Map;

@Configuration
@EnableTransactionManagement
@EnableRetry(order = Ordered.LOWEST_PRECEDENCE - 1)
public class EclipseLinkConfig {

    @Bean
    public LocalContainerEntityManagerFactoryBean entityManagerFactory(
            DataSource dataSource, SessionCustomizer infinispanSessionCustomizer,
            @Value("${spring.jpa.database-platform}") String databasePlatform) {
        EclipseLinkJpaVendorAdapter vendorAdapter = new EclipseLinkJpaVendorAdapter();
        vendorAdapter.setDatabasePlatform(databasePlatform);

        LocalContainerEntityManagerFactoryBean factory = new LocalContainerEntityManagerFactoryBean();
        factory.setDataSource(dataSource);
        factory.setJpaVendorAdapter(vendorAdapter);
        factory.setSharedCacheMode(SharedCacheMode.ENABLE_SELECTIVE);

        factory.setPackagesToScan("com.example.is_lab1.entities");

        Map<String, Object> properties = new HashMap<>();
        properties.put(PersistenceUnitProperties.WEAVING, "false");
        properties.put(PersistenceUnitProperties.DDL_GENERATION, "none");
        properties.put(PersistenceUnitProperties.CONNECTION_POOL_MIN, "0");
        properties.put(PersistenceUnitProperties.CONNECTION_POOL_INITIAL, "0");
        properties.put(PersistenceUnitProperties.SESSION_CUSTOMIZER, infinispanSessionCustomizer);

        factory.setJpaPropertyMap(properties);

        return factory;
    }

    @Bean
    public PlatformTransactionManager transactionManager(
            LocalContainerEntityManagerFactoryBean entityManagerFactory, DataSource dataSource
    ) {
        JpaTransactionManager manager = new JpaTransactionManager(entityManagerFactory.getObject());
        manager.setDataSource(dataSource);
        return manager;
    }
}
