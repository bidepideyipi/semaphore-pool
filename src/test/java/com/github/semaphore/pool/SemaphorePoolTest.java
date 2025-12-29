package com.github.semaphore.pool;

import com.github.semaphore.pool.config.ConfigurationLoader;
import com.github.semaphore.pool.config.SemaphorePoolConfig;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.Assert.*;

/**
 * Unit tests for SemaphorePool
 */
public class SemaphorePoolTest {
    
    private SemaphorePool semaphorePool;
    
    @Before
    public void setUp() throws Exception {
        semaphorePool = new SemaphorePool();
    }
    
    @After
    public void tearDown() {
        if (semaphorePool != null) {
            semaphorePool.shutdown();
        }
    }
    
    @Test
    public void testInitialization() {
        assertNotNull(semaphorePool);
        assertTrue(semaphorePool.isRunning());
        assertEquals(100, semaphorePool.getConfig().getDepth());
    }
    
    @Test
    public void testTryAcquireAndRelease() {
        boolean acquired = semaphorePool.tryAcquire();
        assertTrue(acquired);
        
        int beforeRelease = semaphorePool.availablePermits();
        semaphorePool.release();
        int afterRelease = semaphorePool.availablePermits();
        
        assertEquals(beforeRelease + 1, afterRelease);
    }
    
    @Test
    public void testTryAcquireTimeout() throws Exception {
        // Acquire all permits
        int depth = semaphorePool.getConfig().getDepth();
        for (int i = 0; i < depth; i++) {
            semaphorePool.tryAcquire();
        }
        
        // Try to acquire one more should fail
        long startTime = System.currentTimeMillis();
        boolean acquired = semaphorePool.tryAcquire();
        long endTime = System.currentTimeMillis();
        
        assertFalse(acquired);
        // Should wait approximately blockTime (900ms)
        assertTrue(endTime - startTime >= 800);
    }
    
    @Test
    public void testConcurrentAcquisition() throws Exception {
        final int threadCount = 10;
        final CountDownLatch latch = new CountDownLatch(threadCount);
        final AtomicInteger successCount = new AtomicInteger(0);
        
        for (int i = 0; i < threadCount; i++) {
            new Thread(new Runnable() {
                @Override
                public void run() {
                    try {
                        if (semaphorePool.tryAcquire()) {
                            successCount.incrementAndGet();
                            Thread.sleep(50);
                            semaphorePool.release();
                        }
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    } finally {
                        latch.countDown();
                    }
                }
            }).start();
        }
        
        latch.await(5, TimeUnit.SECONDS);
        assertEquals(threadCount, successCount.get());
    }
    
    @Test
    public void testTokenReset() throws Exception {
        // Acquire some permits
        for (int i = 0; i < 10; i++) {
            semaphorePool.tryAcquire();
        }
        
        int beforeReset = semaphorePool.availablePermits();
        
        // Wait for token reset (slightly more than 1 second)
        Thread.sleep(1200);
        
        int afterReset = semaphorePool.availablePermits();
        
        // After reset, should have full depth
        assertEquals(semaphorePool.getConfig().getDepth(), afterReset);
        assertTrue(afterReset > beforeReset);
    }
    
    @Test
    public void testMultiTopicMode() throws Exception {
        SemaphorePool multiTopicPool = new SemaphorePool("src/test/resources/application-multi-topic.yml");
        
        try {
            assertTrue(multiTopicPool.getConfig().isMultiTopicEnabled());
            
            // Test MQ topic
            boolean mqAcquired = multiTopicPool.tryAcquire("MQ");
            assertTrue(mqAcquired);
            multiTopicPool.release("MQ");
            
            // Test CNCCQ topic
            boolean cnccqAcquired = multiTopicPool.tryAcquire("CNCCQ");
            assertTrue(cnccqAcquired);
            multiTopicPool.release("CNCCQ");
            
            // Verify depth distribution (10% for MQ, 90% for CNCCQ)
            assertEquals(10, multiTopicPool.getConfig().getDepthForTopic("MQ"));
            assertEquals(90, multiTopicPool.getConfig().getDepthForTopic("CNCCQ"));
        } finally {
            multiTopicPool.shutdown();
        }
    }
    
    @Test(expected = IllegalArgumentException.class)
    public void testUnknownTopic() throws Exception {
        SemaphorePool multiTopicPool = new SemaphorePool("src/test/resources/application-multi-topic.yml");
        try {
            multiTopicPool.tryAcquire("UNKNOWN");
        } finally {
            multiTopicPool.shutdown();
        }
    }
    
    @Test
    public void testShutdown() {
        assertTrue(semaphorePool.isRunning());
        semaphorePool.shutdown();
        assertFalse(semaphorePool.isRunning());
    }
    
    @Test
    public void testAvailablePermits() {
        int initial = semaphorePool.availablePermits();
        assertEquals(100, initial);
        
        semaphorePool.tryAcquire();
        assertEquals(initial - 1, semaphorePool.availablePermits());
        
        semaphorePool.release();
        assertEquals(initial, semaphorePool.availablePermits());
    }
}
