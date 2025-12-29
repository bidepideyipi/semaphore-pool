package com.github.semaphore.pool;

import com.github.semaphore.pool.config.ConfigurationLoader;
import com.github.semaphore.pool.config.SemaphorePoolConfig;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Semaphore-based rate limiting pool for multi-threaded MQ consumption
 */
public class SemaphorePool {
    
    private static final Logger LOGGER = Logger.getLogger(SemaphorePool.class.getName());
    private static final long CONFIG_CHECK_INTERVAL = 1000; // 1 second
    private static final long TOKEN_RESET_INTERVAL = 1000; // 1 second
    
    private volatile SemaphorePoolConfig config;
    private volatile Semaphore globalSemaphore;
    private volatile Map<String, Semaphore> topicSemaphores;
    private final ConfigurationLoader configLoader;
    
    private final AtomicInteger acquiredTokens = new AtomicInteger(0);
    private final ScheduledExecutorService scheduler;
    private volatile boolean running = false;
    
    /**
     * Create SemaphorePool with default configuration path
     */
    public SemaphorePool() throws IOException {
        this(new ConfigurationLoader());
    }
    
    /**
     * Create SemaphorePool with custom configuration path
     */
    public SemaphorePool(String configPath) throws IOException {
        this(new ConfigurationLoader(configPath));
    }
    
    /**
     * Create SemaphorePool with SemaphorePoolConfig (for Spring Boot auto-configuration)
     */
    public SemaphorePool(SemaphorePoolConfig config) {
        this.config = config;
        this.configLoader = null;  // No file-based config loader in this mode
        this.scheduler = Executors.newScheduledThreadPool(2, new ThreadFactory() {
            private final AtomicInteger counter = new AtomicInteger(0);
            
            @Override
            public Thread newThread(Runnable r) {
                Thread thread = new Thread(r);
                thread.setName("SemaphorePool-Scheduler-" + counter.incrementAndGet());
                thread.setDaemon(true);
                return thread;
            }
        });
        
        initializeSemaphores();
        startTokenResetOnly();  // Only start token reset, no config monitoring
    }
    
    /**
     * Create SemaphorePool with custom configuration loader
     */
    public SemaphorePool(ConfigurationLoader configLoader) throws IOException {
        this.configLoader = configLoader;
        this.config = configLoader.loadConfig();
        this.scheduler = Executors.newScheduledThreadPool(2, new ThreadFactory() {
            private final AtomicInteger counter = new AtomicInteger(0);
            
            @Override
            public Thread newThread(Runnable r) {
                Thread thread = new Thread(r);
                thread.setName("SemaphorePool-Scheduler-" + counter.incrementAndGet());
                thread.setDaemon(true);
                return thread;
            }
        });
        
        initializeSemaphores();
        start();
    }
    
    /**
     * Initialize semaphores based on configuration
     */
    private void initializeSemaphores() {
        if (config.isMultiTopicEnabled()) {
            // Multi-topic mode
            topicSemaphores = new ConcurrentHashMap<>();
            for (String topic : config.getTopics()) {
                int depth = config.getDepthForTopic(topic);
                topicSemaphores.put(topic, new Semaphore(depth, true));
            }
            globalSemaphore = null;
            LOGGER.info("Initialized multi-topic semaphore pool: " + config);
        } else {
            // Single semaphore mode
            globalSemaphore = new Semaphore(config.getDepth(), true);
            topicSemaphores = null;
            LOGGER.info("Initialized global semaphore pool with depth: " + config.getDepth());
        }
    }
    
    /**
     * Start background tasks (config monitoring and token reset)
     */
    public synchronized void start() {
        if (running) {
            return;
        }
        
        running = true;
        
        // Schedule configuration monitoring task (only if configLoader exists)
        if (configLoader != null) {
            scheduler.scheduleAtFixedRate(new Runnable() {
                @Override
                public void run() {
                    checkConfigChanges();
                }
            }, CONFIG_CHECK_INTERVAL, CONFIG_CHECK_INTERVAL, TimeUnit.MILLISECONDS);
        }
        
        // Schedule token reset task
        scheduler.scheduleAtFixedRate(new Runnable() {
            @Override
            public void run() {
                resetTokens();
            }
        }, TOKEN_RESET_INTERVAL, TOKEN_RESET_INTERVAL, TimeUnit.MILLISECONDS);
        
        LOGGER.info("SemaphorePool started");
    }
    
    /**
     * Start only token reset task (for Spring Boot mode without file monitoring)
     */
    private synchronized void startTokenResetOnly() {
        if (running) {
            return;
        }
        
        running = true;
        
        // Schedule token reset task only
        scheduler.scheduleAtFixedRate(new Runnable() {
            @Override
            public void run() {
                resetTokens();
            }
        }, TOKEN_RESET_INTERVAL, TOKEN_RESET_INTERVAL, TimeUnit.MILLISECONDS);
        
        LOGGER.info("SemaphorePool started (token reset only, Spring Boot mode)");
    }
    
    /**
     * Stop background tasks
     */
    public synchronized void shutdown() {
        if (!running) {
            return;
        }
        
        running = false;
        scheduler.shutdown();
        try {
            if (!scheduler.awaitTermination(5, TimeUnit.SECONDS)) {
                scheduler.shutdownNow();
            }
        } catch (InterruptedException e) {
            scheduler.shutdownNow();
            Thread.currentThread().interrupt();
        }
        
        LOGGER.info("SemaphorePool stopped");
    }
    
    /**
     * Try to acquire a permit (single topic mode)
     * Uses blockTime from configuration as timeout
     */
    public boolean tryAcquire() {
        if (config.isMultiTopicEnabled()) {
            throw new IllegalStateException("Multi-topic mode enabled. Use tryAcquire(topic) instead");
        }
        
        try {
            long blockTimeMs = config.getBlockTime();
            boolean acquired = globalSemaphore.tryAcquire(blockTimeMs, TimeUnit.MILLISECONDS);
            if (acquired) {
                acquiredTokens.incrementAndGet();
            }
            return acquired;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }
    
    /**
     * Try to acquire a permit for specific topic (multi-topic mode)
     * Uses blockTime from configuration as timeout
     */
    public boolean tryAcquire(String topic) {
        if (!config.isMultiTopicEnabled()) {
            // Fallback to global semaphore
            return tryAcquire();
        }
        
        Semaphore semaphore = topicSemaphores.get(topic);
        if (semaphore == null) {
            throw new IllegalArgumentException("Unknown topic: " + topic);
        }
        
        try {
            long blockTimeMs = config.getBlockTime();
            boolean acquired = semaphore.tryAcquire(blockTimeMs, TimeUnit.MILLISECONDS);
            if (acquired) {
                acquiredTokens.incrementAndGet();
            }
            return acquired;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }
    
    /**
     * Release a permit (single topic mode)
     */
    public void release() {
        if (config.isMultiTopicEnabled()) {
            throw new IllegalStateException("Multi-topic mode enabled. Use release(topic) instead");
        }
        
        globalSemaphore.release();
        acquiredTokens.decrementAndGet();
    }
    
    /**
     * Release a permit for specific topic (multi-topic mode)
     */
    public void release(String topic) {
        if (!config.isMultiTopicEnabled()) {
            // Fallback to global semaphore
            release();
            return;
        }
        
        Semaphore semaphore = topicSemaphores.get(topic);
        if (semaphore == null) {
            throw new IllegalArgumentException("Unknown topic: " + topic);
        }
        
        semaphore.release();
        acquiredTokens.decrementAndGet();
    }
    
    /**
     * Check for configuration changes
     */
    private void checkConfigChanges() {
        try {
            if (configLoader.isConfigModified()) {
                LOGGER.info("Configuration file modified, reloading...");
                SemaphorePoolConfig newConfig = configLoader.loadConfig();
                
                // Apply new configuration
                synchronized (this) {
                    this.config = newConfig;
                    initializeSemaphores();
                }
                
                LOGGER.info("Configuration reloaded: " + newConfig);
            }
        } catch (Exception e) {
            LOGGER.log(Level.WARNING, "Failed to reload configuration", e);
        }
    }
    
    /**
     * Reset tokens to maximum depth every second
     */
    private void resetTokens() {
        try {
            if (config.isMultiTopicEnabled()) {
                // Reset tokens for each topic
                for (Map.Entry<String, Semaphore> entry : topicSemaphores.entrySet()) {
                    String topic = entry.getKey();
                    Semaphore semaphore = entry.getValue();
                    int depth = config.getDepthForTopic(topic);
                    
                    // Drain all permits and re-initialize
                    semaphore.drainPermits();
                    semaphore.release(depth);
                }
            } else {
                // Reset global semaphore
                globalSemaphore.drainPermits();
                globalSemaphore.release(config.getDepth());
            }
            
            acquiredTokens.set(0);
        } catch (Exception e) {
            LOGGER.log(Level.WARNING, "Failed to reset tokens", e);
        }
    }
    
    /**
     * Get current configuration
     */
    public SemaphorePoolConfig getConfig() {
        return config;
    }
    
    /**
     * Get available permits (single topic mode)
     */
    public int availablePermits() {
        if (config.isMultiTopicEnabled()) {
            throw new IllegalStateException("Multi-topic mode enabled. Use availablePermits(topic) instead");
        }
        return globalSemaphore.availablePermits();
    }
    
    /**
     * Get available permits for specific topic
     */
    public int availablePermits(String topic) {
        if (!config.isMultiTopicEnabled()) {
            return availablePermits();
        }
        
        Semaphore semaphore = topicSemaphores.get(topic);
        if (semaphore == null) {
            throw new IllegalArgumentException("Unknown topic: " + topic);
        }
        
        return semaphore.availablePermits();
    }
    
    /**
     * Check if pool is running
     */
    public boolean isRunning() {
        return running;
    }
}
