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
./gradlew :domain:doodle-domain:test     # one module
./gradlew :domain:doodle-domain:ktlintFormat
```

Known build issues:
- `./gradlew build` fails at `:bootJar` because the root app has no main class yet. Use `./gradlew build -x bootJar` until it exists.
- The repo sits under `~/Documents`; folder sync (iCloud) duplicates build outputs as `* 2.kt` etc., which breaks compilation or hangs Gradle. Fix: `./gradlew --stop && rm -rf build buildSrc/build buildSrc/.gradle domain/*/build .gradle`.

## Specs (source of truth)

All product and domain specs live in `spec/` (Korean). Start with `spec/README.md` for the document map and precedence rules.
- `spec/prd.md` requirements (FR-*/NFR-*) and policy values (POL-*, §8)
- `spec/glossary.md` ubiquitous language — class/field names must match it
- `spec/*-domain.md` aggregates, invariants (INV-*), commands, events
- `spec/api-spec.md` REST API (HATEOAS/HAL, RFC 9457 errors)
- `spec/open-issues.md` decisions (D-*), open questions (OI-*), spec-vs-code gaps (OI-C*, OI-B*)

When code and spec disagree, record it in `spec/open-issues.md` §3 and fix one of them.

## Modules

- `domain:doodle-domain` — Doodle and Reaction aggregates, `DoodleAccessPolicy`, `DoodleCapabilityPolicy` (pure Kotlin, no Spring)
- `domain:comment-domain` — Comment aggregate (replies via `parentGuid`, depth 1)
- root project — Spring Boot app (no main class yet). Application services live in `io.doubleu0714.footprint.application.*` (e.g. `ReactionService`); they generate guids (`GuidGenerator`), read the time (`Clock`) and create domain events
- `mock-api-1` — build file only, no sources
- Conventions live in `buildSrc` (`footprint.kotlin-conventions`, `footprint.spring-conventions`); ktlint runs in `build`

Domain-layer rules: `.claude/rules/domain-layer.md`, `.claude/rules/kotlin-code.md`, and the `create-domain-model` / `ddd-tactical` skills.

## Architecture

- **Reactive stack**: Spring WebFlux + R2DBC (non-blocking end-to-end). Use `Mono`/`Flux` or Kotlin coroutines (`suspend` functions) for request handling and data access.
- **Database**: MySQL via R2DBC async driver (`io.asyncer:r2dbc-mysql`). The synchronous `mysql-connector-j` is also included.
- **Monitoring**: Spring Boot Actuator with Prometheus metrics export enabled.
- **Serialization**: Jackson with Kotlin module for data class support.

## Testing

- **Domain tests**: `kotlin-test` (JUnit 5) unit tests in each `domain:*` module. No mocks; aggregates and policies are pure functions.
- **Testcontainers** (planned, not created yet): integration tests are meant to use `@ServiceConnection` with a MySQL Testcontainers instance in `TestcontainersConfiguration`, and `TestFootprintApplication` as the test entry point. Neither class exists yet. Docker must be running for these tests.
- **Coroutines testing**: `kotlinx-coroutines-test` is available for testing suspend functions.

## Key Conventions

- Kotlin DSL for Gradle (`build.gradle.kts`)
- Package root: `io.doubleu0714.footprint`
- Strict JSR-305 nullability annotations (`-Xjsr305=strict` compiler flag)
