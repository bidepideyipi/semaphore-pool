package com.github.semaphore.pool.autoconfigure;

import com.github.semaphore.pool.SemaphorePool;
import com.github.semaphore.pool.config.SemaphorePoolConfig;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.logging.Logger;

/**
 * Auto-configuration for Semaphore Pool
 * 
 * Automatically creates SemaphorePool bean when:
 * - SemaphorePool class is on classpath
 * - No existing SemaphorePool bean defined
 * - application.semaphore.pool.enabled is true (default)
 */
@Configuration
@ConditionalOnClass(SemaphorePool.class)
@EnableConfigurationProperties(SemaphorePoolProperties.class)
@ConditionalOnProperty(prefix = "application.semaphore.pool", name = "enabled", havingValue = "true", matchIfMissing = true)
public class SemaphorePoolAutoConfiguration {
    
    private static final Logger LOGGER = Logger.getLogger(SemaphorePoolAutoConfiguration.class.getName());
    
    /**
     * Create SemaphorePool bean from configuration properties
     * 
     * The bean lifecycle is managed by Spring:
     * - Created during application startup
     * - Destroyed when application context closes (shutdown hook)
     */
    @Bean(destroyMethod = "shutdown")
    @ConditionalOnMissingBean
    public SemaphorePool semaphorePool(SemaphorePoolProperties properties) {
        LOGGER.info("Auto-configuring SemaphorePool with properties: " + properties);
        
        // Convert properties to config
        SemaphorePoolConfig config = new SemaphorePoolConfig();
        config.setDepth(properties.getDepth());
        config.setBlockTime(properties.getBlockTime());
        config.setTopics(properties.getTopics());
        config.setRatio(properties.getRatio());
        
        // Validate configuration
        config.validate();
        
        // Create SemaphorePool with config
        SemaphorePool pool = new SemaphorePool(config);
        
        LOGGER.info("SemaphorePool auto-configured successfully");
        return pool;
    }
}
