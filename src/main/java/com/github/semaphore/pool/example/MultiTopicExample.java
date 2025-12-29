package com.github.semaphore.pool.example;

import com.github.semaphore.pool.SemaphorePool;

import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Example usage of SemaphorePool for multi-topic MQ consumption
 */
public class MultiTopicExample {
    
    public static void main(String[] args) throws Exception {
        // Initialize SemaphorePool with multi-topic configuration
        SemaphorePool semaphorePool = new SemaphorePool("src/test/resources/application-multi-topic.yml");
        
        System.out.println("SemaphorePool initialized with config: " + semaphorePool.getConfig());
        System.out.println("Available permits for MQ: " + semaphorePool.availablePermits("MQ"));
        System.out.println("Available permits for CNCCQ: " + semaphorePool.availablePermits("CNCCQ"));
        
        // Simulate multiple threads consuming from different topics
        int threadCount = 20;
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        
        final AtomicInteger mqSuccess = new AtomicInteger(0);
        final AtomicInteger mqFailure = new AtomicInteger(0);
        final AtomicInteger cnccqSuccess = new AtomicInteger(0);
        final AtomicInteger cnccqFailure = new AtomicInteger(0);
        
        final String[] topics = {"MQ", "CNCCQ"};
        final Random random = new Random();
        
        for (int i = 0; i < threadCount; i++) {
            final int threadId = i;
            executor.submit(new Runnable() {
                @Override
                public void run() {
                    for (int j = 0; j < 10; j++) {
                        // Randomly select topic (90% CNCCQ, 10% MQ to match ratio)
                        String topic = random.nextDouble() < 0.9 ? "CNCCQ" : "MQ";
                        
                        // Try to acquire permit for specific topic
                        if (semaphorePool.tryAcquire(topic)) {
                            try {
                                // Simulate message processing
                                processMessage(threadId, topic, j);
                                
                                if ("MQ".equals(topic)) {
                                    mqSuccess.incrementAndGet();
                                } else {
                                    cnccqSuccess.incrementAndGet();
                                }
                            } finally {
                                // Release permit for specific topic
                                semaphorePool.release(topic);
                            }
                        } else {
                            System.out.println("Thread-" + threadId + " failed to acquire permit for " + topic + " message " + j);
                            
                            if ("MQ".equals(topic)) {
                                mqFailure.incrementAndGet();
                            } else {
                                cnccqFailure.incrementAndGet();
                            }
                        }
                        
                        // Small delay between messages
                        try {
                            Thread.sleep(50);
                        } catch (InterruptedException e) {
                            Thread.currentThread().interrupt();
                            break;
                        }
                    }
                }
            });
        }
        
        // Wait for completion
        executor.shutdown();
        executor.awaitTermination(30, TimeUnit.SECONDS);
        
        System.out.println("\n=== Execution Summary ===");
        System.out.println("MQ - Success: " + mqSuccess.get() + ", Failure: " + mqFailure.get());
        System.out.println("CNCCQ - Success: " + cnccqSuccess.get() + ", Failure: " + cnccqFailure.get());
        System.out.println("Available permits for MQ: " + semaphorePool.availablePermits("MQ"));
        System.out.println("Available permits for CNCCQ: " + semaphorePool.availablePermits("CNCCQ"));
        
        // Shutdown pool
        semaphorePool.shutdown();
    }
    
    private static void processMessage(int threadId, String topic, int messageId) {
        System.out.println("Thread-" + threadId + " processing " + topic + " message " + messageId);
        // Simulate processing time
        try {
            Thread.sleep(10);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
