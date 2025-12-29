# Changelog

All notable changes to this project will be documented in this file.

## [1.0.0] - 2025-12-29

### Added
- Initial release of Semaphore Pool library
- Core `SemaphorePool` class with thread-safe rate limiting
- `Semaphore`-based token bucket implementation
- `AtomicInteger` for thread-safe counter operations
- YAML configuration support via `ConfigurationLoader`
- Configuration model `SemaphorePoolConfig` with validation
- Automatic token reset every 1 second
- Configuration change monitoring every 1 second
- Multi-topic support with configurable traffic ratios
- Single topic and multi-topic operation modes
- Graceful shutdown with background thread cleanup
- Fair semaphore with FIFO permit acquisition
- Comprehensive unit tests (21 tests, 100% passing)
- Example implementations:
  - `SingleTopicExample` for basic usage
  - `MultiTopicExample` for multi-topic usage
- Complete documentation:
  - PRD.md - Product Requirements Document
  - README.md - Usage guide and API reference
  - QUICK_START.md - Quick start guide
  - PROJECT_SUMMARY.md - Project overview

### Features
- JDK 1.8 compatibility
- Zero external dependencies (except SnakeYAML)
- Thread-safe concurrent operations
- Configurable block time on token exhaustion
- Available permits monitoring
- Dynamic configuration reload without restart
- Topic-based token distribution
- Ratio-based traffic shaping

### Configuration
- `application.semaphore.pool.depth` - Maximum tokens (default: 100)
- `application.semaphore.pool.blockTime` - Block time in ms (default: 900)
- `application.semaphore.pool.topics` - List of MQ topics (optional)
- `application.semaphore.pool.ratio` - Traffic ratio per topic (optional)

### API
- `tryAcquire()` - Acquire permit using blockTime from config
- `tryAcquire(topic)` - Acquire permit for specific topic
- `release()` - Release permit
- `release(topic)` - Release permit for specific topic
- `availablePermits()` - Get available permits count
- `availablePermits(topic)` - Get available permits for topic
- `getConfig()` - Get current configuration
- `shutdown()` - Stop background tasks
- `isRunning()` - Check if pool is running

### Build
- Maven 3.x build system
- JAR packaging (20KB final size)
- Automated testing with JUnit 4
- Compiler plugin for Java 1.8 compatibility

### Documentation
- Complete PRD with requirements and design
- README with usage examples and best practices
- Quick start guide for rapid integration
- Example code for common scenarios
- API reference documentation
- Configuration guide
- Troubleshooting section

### Tests
- Configuration validation tests (12 tests)
- Integration tests (9 tests)
- Concurrent access testing
- Token reset verification
- Multi-topic distribution tests
- Timeout handling tests
- Shutdown tests

---

## Future Releases (Planned)

### [1.1.0] - TBD
- Metrics export (JMX support)
- Prometheus integration
- Adaptive rate limiting based on downstream health
- Priority-based token acquisition
- Token burst allowance for spikes

### [2.0.0] - TBD
- Distributed semaphore pool (Redis-based)
- Spring Boot starter integration
- Custom token reset strategies
- Event listeners for state changes
- Dashboard UI for monitoring

---

## Version Numbering

This project follows [Semantic Versioning](https://semver.org/):
- MAJOR version for incompatible API changes
- MINOR version for backwards-compatible functionality
- PATCH version for backwards-compatible bug fixes

## Support

For issues, questions, or contributions, please refer to the project documentation.
