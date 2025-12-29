package com.github.semaphore.pool.example;

import com.github.semaphore.pool.SemaphorePool;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Example usage of SemaphorePool for single topic MQ consumption
 */
public class SingleTopicExample {
    
    public static void main(String[] args) throws Exception {
        // Initialize SemaphorePool
        SemaphorePool semaphorePool = new SemaphorePool();
        
        System.out.println("SemaphorePool initialized with config: " + semaphorePool.getConfig());
        System.out.println("Available permits: " + semaphorePool.availablePermits());
        
        // Simulate multiple threads consuming from MQ
        int threadCount = 20;
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger failureCount = new AtomicInteger(0);
        
        for (int i = 0; i < threadCount; i++) {
            final int threadId = i;
            executor.submit(new Runnable() {
                @Override
                public void run() {
                    for (int j = 0; j < 10; j++) {
                        // Try to acquire permit before consuming message
                        if (semaphorePool.tryAcquire()) {
                            try {
                                // Simulate message processing
                                processMessage(threadId, j);
                                successCount.incrementAndGet();
                            } finally {
                                // Release permit after processing
                                semaphorePool.release();
                            }
                        } else {
                            System.out.println("Thread-" + threadId + " failed to acquire permit for message " + j);
                            failureCount.incrementAndGet();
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
        System.out.println("Success count: " + successCount.get());
        System.out.println("Failure count: " + failureCount.get());
        System.out.println("Available permits: " + semaphorePool.availablePermits());
        
        // Shutdown pool
        semaphorePool.shutdown();
    }
    
    private static void processMessage(int threadId, int messageId) {
        System.out.println("Thread-" + threadId + " processing message " + messageId);
        // Simulate processing time
        try {
            Thread.sleep(10);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
