package com.github.semaphore.pool.autoconfigure;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.List;

/**
 * Configuration properties for Semaphore Pool
 * 
 * Binds to application.semaphore.pool.* properties
 */
@ConfigurationProperties(prefix = "application.semaphore.pool")
public class SemaphorePoolProperties {
    
    /**
     * Maximum number of tokens in the pool
     */
    private int depth = 100;
    
    /**
     * Block time in milliseconds when tokens are exhausted
     */
    private long blockTime = 900;
    
    /**
     * List of MQ topics
     */
    private List<String> topics = new ArrayList<>();
    
    /**
     * Traffic ratio for each topic (must sum to 1.0)
     */
    private List<Double> ratio = new ArrayList<>();
    
    /**
     * Enable or disable auto-configuration
     */
    private boolean enabled = true;
    
    public int getDepth() {
        return depth;
    }
    
    public void setDepth(int depth) {
        this.depth = depth;
    }
    
    public long getBlockTime() {
        return blockTime;
    }
    
    public void setBlockTime(long blockTime) {
        this.blockTime = blockTime;
    }
    
    public List<String> getTopics() {
        return topics;
    }
    
    public void setTopics(List<String> topics) {
        this.topics = topics;
    }
    
    public List<Double> getRatio() {
        return ratio;
    }
    
    public void setRatio(List<Double> ratio) {
        this.ratio = ratio;
    }
    
    public boolean isEnabled() {
        return enabled;
    }
    
    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }
    
    @Override
    public String toString() {
        return "SemaphorePoolProperties{" +
                "depth=" + depth +
                ", blockTime=" + blockTime +
                ", topics=" + topics +
                ", ratio=" + ratio +
                ", enabled=" + enabled +
                '}';
    }
}
