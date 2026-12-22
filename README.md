# tdb-prasadam-backend: Prasadam Pre-order Service

[![CI](https://github.com/jsdevadathan14/tdb-prasadam-backend/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/jsdevadathan14/tdb-prasadam-backend/actions/workflows/ci.yml)

A small pre-order service for prasadam (temple food offerings such as Aravana, Appam or Payasam). A devotee
orders items for a chosen collection date, pays in advance, and collects them at a temple counter. It is
built in four problems, each its own pull request: items and orders, order search, daily limits, and
cancellation with a daily collection report.

## Pull requests
| # | Problem | Branch | PR |
|---|---------|--------|----|
| P1 | Items and Orders API | `feature/p1-items` | |
| P2 | Order Search | `feature/p2-order-search` | |
| P3 | Daily Limits | `feature/p3-daily-limits` | |
| P4 | Cancellation and Daily Collection | `feature/p4-cancellation-report` | |

## Requirements
- JDK 21. No local Maven needed: the Maven wrapper (`./mvnw`) downloads the pinned Maven version.

## Run the app
```bash
./mvnw spring-boot:run          # Windows: mvnw.cmd spring-boot:run
```
The app starts on http://localhost:8080 with an in-memory H2 database. Flyway creates the schema on
startup.

## Run the tests
```bash
./mvnw verify                          # all tests (the same command CI runs)
./mvnw test -Dtest=ErrorShapeApiTest   # one test class
```

## API
Each pull request adds its endpoints here.

| Method | Path | What it does |
|--------|------|--------------|

## Tech stack and conventions
- Java 21, Spring Boot 3.5 (Web, Validation, Data JPA), H2, Flyway, Maven wrapper.
- Layered layout: `controller` → `service` → `repository`, with `entity`, `dto` (request/response
  records), `mapper` and `exception` packages.
- Every error uses one JSON shape: `timestamp`, `status`, `error`, `message`, `path`, `fieldErrors`.
- Times use the business time zone `app.time-zone` (default `Asia/Kolkata`) through an injected `Clock`.
- CI: GitHub Actions runs `./mvnw -B verify` on every pull request and on every push to `main`.
