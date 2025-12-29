package com.github.semaphore.pool.config;

import org.junit.Test;

import java.util.Arrays;

import static org.junit.Assert.*;

/**
 * Unit tests for SemaphorePoolConfig
 */
public class SemaphorePoolConfigTest {
    
    @Test
    public void testDefaultValues() {
        SemaphorePoolConfig config = new SemaphorePoolConfig();
        assertEquals(100, config.getDepth());
        assertEquals(900, config.getBlockTime());
        assertTrue(config.getTopics().isEmpty());
        assertTrue(config.getRatio().isEmpty());
    }
    
    @Test
    public void testSetDepth() {
        SemaphorePoolConfig config = new SemaphorePoolConfig();
        config.setDepth(50);
        assertEquals(50, config.getDepth());
    }
    
    @Test(expected = IllegalArgumentException.class)
    public void testSetDepthInvalid() {
        SemaphorePoolConfig config = new SemaphorePoolConfig();
        config.setDepth(0);
    }
    
    @Test
    public void testSetBlockTime() {
        SemaphorePoolConfig config = new SemaphorePoolConfig();
        config.setBlockTime(500);
        assertEquals(500, config.getBlockTime());
    }
    
    @Test(expected = IllegalArgumentException.class)
    public void testSetBlockTimeInvalid() {
        SemaphorePoolConfig config = new SemaphorePoolConfig();
        config.setBlockTime(-1);
    }
    
    @Test
    public void testMultiTopicConfiguration() {
        SemaphorePoolConfig config = new SemaphorePoolConfig();
        config.setDepth(100);
        config.setTopics(Arrays.asList("MQ", "CNCCQ"));
        config.setRatio(Arrays.asList(0.1, 0.9));
        
        config.validate();
        
        assertTrue(config.isMultiTopicEnabled());
        assertEquals(10, config.getDepthForTopic("MQ"));
        assertEquals(90, config.getDepthForTopic("CNCCQ"));
    }
    
    @Test(expected = IllegalArgumentException.class)
    public void testValidateTopicsWithoutRatio() {
        SemaphorePoolConfig config = new SemaphorePoolConfig();
        config.setTopics(Arrays.asList("MQ", "CNCCQ"));
        config.validate();
    }
    
    @Test(expected = IllegalArgumentException.class)
    public void testValidateMismatchedTopicsAndRatio() {
        SemaphorePoolConfig config = new SemaphorePoolConfig();
        config.setTopics(Arrays.asList("MQ", "CNCCQ"));
        config.setRatio(Arrays.asList(0.5));
        config.validate();
    }
    
    @Test(expected = IllegalArgumentException.class)
    public void testValidateRatioSumNotOne() {
        SemaphorePoolConfig config = new SemaphorePoolConfig();
        config.setTopics(Arrays.asList("MQ", "CNCCQ"));
        config.setRatio(Arrays.asList(0.3, 0.5));
        config.validate();
    }
    
    @Test(expected = IllegalArgumentException.class)
    public void testValidateInvalidRatioValue() {
        SemaphorePoolConfig config = new SemaphorePoolConfig();
        config.setTopics(Arrays.asList("MQ", "CNCCQ"));
        config.setRatio(Arrays.asList(-0.1, 1.1));
        config.validate();
    }
    
    @Test(expected = IllegalArgumentException.class)
    public void testGetDepthForUnknownTopic() {
        SemaphorePoolConfig config = new SemaphorePoolConfig();
        config.setTopics(Arrays.asList("MQ", "CNCCQ"));
        config.setRatio(Arrays.asList(0.1, 0.9));
        config.getDepthForTopic("UNKNOWN");
    }
    
    @Test
    public void testSingleTopicMode() {
        SemaphorePoolConfig config = new SemaphorePoolConfig();
        config.setDepth(100);
        assertFalse(config.isMultiTopicEnabled());
    }
}
