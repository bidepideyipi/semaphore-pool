package com.github.semaphore.pool.config;

import java.util.ArrayList;
import java.util.List;

/**
 * Configuration class for Semaphore Pool
 */
public class SemaphorePoolConfig {
    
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
    
    public SemaphorePoolConfig() {
    }
    
    public int getDepth() {
        return depth;
    }
    
    public void setDepth(int depth) {
        if (depth <= 0) {
            throw new IllegalArgumentException("Depth must be greater than 0");
        }
        this.depth = depth;
    }
    
    public long getBlockTime() {
        return blockTime;
    }
    
    public void setBlockTime(long blockTime) {
        if (blockTime < 0) {
            throw new IllegalArgumentException("Block time cannot be negative");
        }
        this.blockTime = blockTime;
    }
    
    public List<String> getTopics() {
        return topics;
    }
    
    public void setTopics(List<String> topics) {
        this.topics = topics != null ? topics : new ArrayList<>();
    }
    
    public List<Double> getRatio() {
        return ratio;
    }
    
    public void setRatio(List<Double> ratio) {
        this.ratio = ratio != null ? ratio : new ArrayList<>();
    }
    
    /**
     * Validate configuration
     */
    public void validate() {
        if (depth <= 0) {
            throw new IllegalArgumentException("Depth must be greater than 0");
        }
        
        if (blockTime < 0) {
            throw new IllegalArgumentException("Block time cannot be negative");
        }
        
        // If topics are configured, ratio must also be configured
        if (!topics.isEmpty()) {
            if (ratio.isEmpty()) {
                throw new IllegalArgumentException("Ratio must be configured when topics are specified");
            }
            
            if (topics.size() != ratio.size()) {
                throw new IllegalArgumentException("Number of topics must match number of ratios");
            }
            
            // Validate ratio sum equals 1.0 (with tolerance)
            double sum = 0.0;
            for (Double r : ratio) {
                if (r == null || r < 0 || r > 1) {
                    throw new IllegalArgumentException("Each ratio must be between 0 and 1");
                }
                sum += r;
            }
            
            if (Math.abs(sum - 1.0) > 0.001) {
                throw new IllegalArgumentException("Sum of ratios must equal 1.0, but got: " + sum);
            }
        }
    }
    
    /**
     * Check if multi-topic mode is enabled
     */
    public boolean isMultiTopicEnabled() {
        return !topics.isEmpty() && !ratio.isEmpty();
    }
    
    /**
     * Get depth for a specific topic
     */
    public int getDepthForTopic(String topic) {
        if (!isMultiTopicEnabled()) {
            return depth;
        }
        
        int index = topics.indexOf(topic);
        if (index < 0) {
            throw new IllegalArgumentException("Unknown topic: " + topic);
        }
        
        return (int) Math.ceil(depth * ratio.get(index));
    }
    
    @Override
    public String toString() {
        return "SemaphorePoolConfig{" +
                "depth=" + depth +
                ", blockTime=" + blockTime +
                ", topics=" + topics +
                ", ratio=" + ratio +
                '}';
    }
}
