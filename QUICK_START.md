# Quick Start Guide

## 1. Installation

### Add JAR to your project

```bash
# Option 1: Copy JAR to lib folder
cp target/semaphore-pool-1.0.0.jar /path/to/your/project/lib/

# Option 2: Install to local Maven repository
mvn install:install-file \
  -Dfile=target/semaphore-pool-1.0.0.jar \
  -DgroupId=com.github.semaphore \
  -DartifactId=semaphore-pool \
  -Dversion=1.0.0 \
  -Dpackaging=jar
```

### Add dependency (if using Maven)

```xml
<dependency>
    <groupId>com.github.semaphore</groupId>
    <artifactId>semaphore-pool</artifactId>
    <version>1.0.0</version>
</dependency>

<dependency>
    <groupId>org.yaml</groupId>
    <artifactId>snakeyaml</artifactId>
    <version>1.33</version>
</dependency>
```

## 2. Configuration

Create `application.yml` in your resources folder:

```yaml
application:
  semaphore:
    pool:
      depth: 100
      blockTime: 900
```

## 3. Basic Usage (Single Topic)

```java
import com.github.semaphore.pool.SemaphorePool;
import java.util.concurrent.TimeUnit;

public class MQConsumer {
    private SemaphorePool semaphorePool;
    
    // Initialize in constructor or @PostConstruct
    public void init() throws Exception {
        semaphorePool = new SemaphorePool();
        System.out.println("SemaphorePool initialized: " + semaphorePool.getConfig());
    }
    
    // Your MQ consumer method
    public void onMessage(Message message) {
        // Try to acquire permit
        if (semaphorePool.tryAcquire()) {
            try {
                // Process message
                processMessage(message);
            } finally {
                // Always release permit
                semaphorePool.release();
            }
        } else {
            // Rate limit exceeded
            System.out.println("Rate limit exceeded, skipping message");
        }
    }
    
    private void processMessage(Message message) {
        // Your business logic here
        System.out.println("Processing message: " + message);
    }
    
    // Shutdown when application stops
    public void destroy() {
        semaphorePool.shutdown();
    }
}
```

## 4. Multi-Topic Usage

### Configuration (application.yml)

```yaml
application:
  semaphore:
    pool:
      depth: 100
      blockTime: 900
      topics:
        - MQ
        - CNCCQ
      ratio:
        - 0.1
        - 0.9
```

### Code

```java
import com.github.semaphore.pool.SemaphorePool;
import java.util.concurrent.TimeUnit;

public class MultiTopicConsumer {
    private SemaphorePool semaphorePool;
    
    public void init() throws Exception {
        semaphorePool = new SemaphorePool();
    }
    
    // Consumer for MQ topic (10% of tokens = 10 tokens)
    public void onMQMessage(Message message) {
        if (semaphorePool.tryAcquire("MQ")) {
            try {
                processMQMessage(message);
            } finally {
                semaphorePool.release("MQ");
            }
        }
    }
    
    // Consumer for CNCCQ topic (90% of tokens = 90 tokens)
    public void onCNCCQMessage(Message message) {
        if (semaphorePool.tryAcquire("CNCCQ")) {
            try {
                processCNCCQMessage(message);
            } finally {
                semaphorePool.release("CNCCQ");
            }
        }
    }
    
    public void destroy() {
        semaphorePool.shutdown();
    }
}
```

## 5. Spring Boot Integration

### Auto-Configuration (Recommended)

When using Spring Boot, the library provides **auto-configuration** support. Simply add the JAR and configure in `application.yml`:

```yaml
application:
  semaphore:
    pool:
      depth: 100
      blockTime: 900
      # Optional: multi-topic configuration
      topics:
        - MQ
        - CNCCQ
      ratio:
        - 0.1
        - 0.9
```

The `SemaphorePool` bean will be automatically created and registered. Just inject it:

```java
import com.github.semaphore.pool.SemaphorePool;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Service
public class MessageConsumerService {
    
    @Autowired
    private SemaphorePool semaphorePool;  // Auto-injected by Spring
    
    public void consumeMessage(Message message) {
        if (semaphorePool.tryAcquire()) {
            try {
                // Process message
                processMessage(message);
            } finally {
                semaphorePool.release();
            }
        }
    }
}
```

### Disable Auto-Configuration

If you want to disable auto-configuration:

```yaml
application:
  semaphore:
    pool:
      enabled: false
```

### Manual Configuration (Advanced)

If you need more control, you can define your own bean:

```java
import com.github.semaphore.pool.SemaphorePool;
import com.github.semaphore.pool.config.SemaphorePoolConfig;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.Arrays;

@Configuration
public class SemaphorePoolConfig {
    
    @Bean
    public SemaphorePool semaphorePool() {
        SemaphorePoolConfig config = new SemaphorePoolConfig();
        config.setDepth(200);  // Custom depth
        config.setBlockTime(500);
        config.setTopics(Arrays.asList("MQ", "CNCCQ"));
        config.setRatio(Arrays.asList(0.2, 0.8));
        
        return new SemaphorePool(config);
    }
}
```

**Note**: Manual bean definition will override auto-configuration.

### Spring Boot Properties

All configuration properties for Spring Boot:

| Property | Type | Default | Description |
|----------|------|---------|-------------|
| `application.semaphore.pool.enabled` | boolean | true | Enable/disable auto-configuration |
| `application.semaphore.pool.depth` | int | 100 | Maximum tokens |
| `application.semaphore.pool.blockTime` | long | 900 | Block time in ms |
| `application.semaphore.pool.topics` | List<String> | [] | MQ topic names |
| `application.semaphore.pool.ratio` | List<Double> | [] | Traffic ratios |
```

## 6. Monitoring

```java
// Check available permits
int available = semaphorePool.availablePermits();
System.out.println("Available permits: " + available);

// For multi-topic
int mqAvailable = semaphorePool.availablePermits("MQ");
int cnccqAvailable = semaphorePool.availablePermits("CNCCQ");

// Get current configuration
SemaphorePoolConfig config = semaphorePool.getConfig();
System.out.println("Current depth: " + config.getDepth());
System.out.println("Block time: " + config.getBlockTime());
```

## 7. Best Practices

### ✅ DO

```java
// Always use try-finally
if (pool.tryAcquire()) {
    try {
        processMessage();
    } finally {
        pool.release();  // Always release
    }
}

// blockTime is configured in application.yml
// No need to pass timeout parameter
pool.tryAcquire();  // Uses config.blockTime

// Shutdown gracefully
@PreDestroy
public void cleanup() {
    pool.shutdown();
}
```

### ❌ DON'T

```java
// Don't forget to release
if (pool.tryAcquire()) {
    processMessage();
    // Missing release() - RESOURCE LEAK!
}

// Don't acquire without timeout
// This would block indefinitely
// pool.acquire();  // DON'T USE

// Don't release without acquire
// This will cause incorrect permit count
pool.release();  // Without prior acquire
```

## 8. Troubleshooting

### Issue: Too many failed acquisitions

**Solution**: Increase `depth` in configuration

```yaml
application:
  semaphore:
    pool:
      depth: 200  # Increased from 100
```

### Issue: Configuration changes not taking effect

**Check**:
1. Configuration file location is correct
2. File has been modified (check timestamp)
3. Wait at least 1 second for auto-reload
4. Check logs for reload messages

### Issue: Unbalanced multi-topic distribution

**Solution**: Verify ratios sum to 1.0

```yaml
ratio:
  - 0.1   # 10%
  - 0.9   # 90%
  # Sum must equal 1.0
```

## 9. Performance Tuning

### For High Throughput

```yaml
application:
  semaphore:
    pool:
      depth: 1000      # More tokens
      blockTime: 100   # Shorter block time
```

### For Strict Rate Limiting

```yaml
application:
  semaphore:
    pool:
      depth: 50        # Fewer tokens
      blockTime: 1000  # Longer block time
```

## 10. Testing Your Integration

```java
@Test
public void testRateLimiting() throws Exception {
    SemaphorePool pool = new SemaphorePool();
    
    int successCount = 0;
    for (int i = 0; i < 150; i++) {
        if (pool.tryAcquire()) {
            successCount++;
            pool.release();
        }
    }
    
    // Should acquire up to depth (100) before reset
    assertTrue(successCount <= 100);
    
    pool.shutdown();
}
```

---

## Need Help?

- Check [README.md](README.md) for detailed API reference
- Check [PRD.md](PRD.md) for design specifications
- Check example code in `src/main/java/com/github/semaphore/pool/example/`
- Run example: `mvn exec:java -Dexec.mainClass="com.github.semaphore.pool.example.SingleTopicExample"`
