package com.github.semaphore.pool.config;

import org.yaml.snakeyaml.Yaml;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Configuration loader for YAML files with file monitoring support
 */
public class ConfigurationLoader {
    
    private static final String DEFAULT_CONFIG_PATH = "application.yml";
    private final String configPath;
    private final AtomicLong lastModified = new AtomicLong(0);
    
    public ConfigurationLoader() {
        this(DEFAULT_CONFIG_PATH);
    }
    
    public ConfigurationLoader(String configPath) {
        this.configPath = configPath;
    }
    
    /**
     * Load configuration from YAML file
     */
    public SemaphorePoolConfig loadConfig() throws IOException {
        InputStream inputStream = null;
        try {
            // Try to load from file system first
            File configFile = new File(configPath);
            if (configFile.exists()) {
                inputStream = new FileInputStream(configFile);
                lastModified.set(configFile.lastModified());
            } else {
                // Try to load from classpath
                inputStream = getClass().getClassLoader().getResourceAsStream(configPath);
                if (inputStream == null) {
                    throw new IOException("Configuration file not found: " + configPath);
                }
            }
            
            Yaml yaml = new Yaml();
            Map<String, Object> yamlMap = yaml.load(inputStream);
            
            return parseConfig(yamlMap);
        } finally {
            if (inputStream != null) {
                try {
                    inputStream.close();
                } catch (IOException e) {
                    // Ignore close exception
                }
            }
        }
    }
    
    /**
     * Check if configuration file has been modified
     */
    public boolean isConfigModified() {
        File configFile = new File(configPath);
        if (!configFile.exists()) {
            return false;
        }
        
        long currentModified = configFile.lastModified();
        long previousModified = lastModified.get();
        
        return currentModified > previousModified;
    }
    
    /**
     * Parse YAML map to SemaphorePoolConfig
     */
    @SuppressWarnings("unchecked")
    private SemaphorePoolConfig parseConfig(Map<String, Object> yamlMap) {
        SemaphorePoolConfig config = new SemaphorePoolConfig();
        
        if (yamlMap == null) {
            return config;
        }
        
        // Navigate to application.semaphore.pool
        Map<String, Object> application = (Map<String, Object>) yamlMap.get("application");
        if (application == null) {
            return config;
        }
        
        Map<String, Object> semaphore = (Map<String, Object>) application.get("semaphore");
        if (semaphore == null) {
            return config;
        }
        
        Map<String, Object> pool = (Map<String, Object>) semaphore.get("pool");
        if (pool == null) {
            return config;
        }
        
        // Parse depth
        if (pool.containsKey("depth")) {
            Object depthObj = pool.get("depth");
            if (depthObj instanceof Number) {
                config.setDepth(((Number) depthObj).intValue());
            }
        }
        
        // Parse blockTime
        if (pool.containsKey("blockTime")) {
            Object blockTimeObj = pool.get("blockTime");
            if (blockTimeObj instanceof Number) {
                config.setBlockTime(((Number) blockTimeObj).longValue());
            }
        }
        
        // Parse topics
        if (pool.containsKey("topics")) {
            Object topicsObj = pool.get("topics");
            if (topicsObj instanceof List) {
                config.setTopics((List<String>) topicsObj);
            }
        }
        
        // Parse ratio
        if (pool.containsKey("ratio")) {
            Object ratioObj = pool.get("ratio");
            if (ratioObj instanceof List) {
                config.setRatio((List<Double>) ratioObj);
            }
        }
        
        config.validate();
        return config;
    }
}
