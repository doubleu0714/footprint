# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project Overview

Footprint is a Spring Boot 3.5.10 reactive web application written in Kotlin 2.3.10, targeting Java 21. It uses Spring WebFlux for non-blocking HTTP handling and R2DBC for async MySQL database access.

## Build & Development Commands

```bash
./gradlew build          # Build the project
./gradlew bootRun        # Run the application
./gradlew test           # Run all tests
./gradlew clean build    # Clean and rebuild
```

Run a single test class:
```bash
./gradlew test --tests "io.doubleu0714.footprint.SomeTestClass"
```

## Architecture

- **Reactive stack**: Spring WebFlux + R2DBC (non-blocking end-to-end). Use `Mono`/`Flux` or Kotlin coroutines (`suspend` functions) for request handling and data access.
- **Database**: MySQL via R2DBC async driver (`io.asyncer:r2dbc-mysql`). The synchronous `mysql-connector-j` is also included.
- **Monitoring**: Spring Boot Actuator with Prometheus metrics export enabled.
- **Serialization**: Jackson with Kotlin module for data class support.

## Testing

- **Testcontainers**: Integration tests use `@ServiceConnection` with a MySQL Testcontainers instance defined in `TestcontainersConfiguration`. Docker must be running for tests.
- **Test entry point**: `TestFootprintApplication` allows running the full app with the Testcontainers-backed config.
- **Coroutines testing**: `kotlinx-coroutines-test` is available for testing suspend functions.

## Key Conventions

- Kotlin DSL for Gradle (`build.gradle.kts`)
- Package root: `io.doubleu0714.footprint`
- Strict JSR-305 nullability annotations (`-Xjsr305=strict` compiler flag)
