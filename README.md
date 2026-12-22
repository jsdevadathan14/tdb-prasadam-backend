# tdb-prasadam-backend: Prasadam Pre-order Service

[![CI](https://github.com/jsdevadathan14/tdb-prasadam-backend/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/jsdevadathan14/tdb-prasadam-backend/actions/workflows/ci.yml)

A small pre-order service for prasadam (temple food offerings such as Aravana, Appam or Payasam). A devotee
orders items for a chosen collection date, pays in advance, and collects them at a temple counter. It is
built in four problems, each its own pull request: items and orders, order search, daily limits, and
cancellation with a daily collection report.

## Pull requests
| # | Problem | Branch | PR |
|---|---------|--------|----|
| P1 | Items and Orders API | `feature/p1-items` | [#1](https://github.com/jsdevadathan14/tdb-prasadam-backend/pull/1) |
| P2 | Order Search | `feature/p2-order-search` | [#2](https://github.com/jsdevadathan14/tdb-prasadam-backend/pull/2) |
| P3 | Daily Limits | `feature/p3-daily-limits` | [#3](https://github.com/jsdevadathan14/tdb-prasadam-backend/pull/3) |
| P4 | Cancellation and Daily Collection | `feature/p4-cancellation-report` | [#4](https://github.com/jsdevadathan14/tdb-prasadam-backend/pull/4) |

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
Interactive docs (Swagger UI): http://localhost:8080/swagger-ui.html. OpenAPI JSON: http://localhost:8080/v3/api-docs.

Two temples are seeded: `1` Sabarimala Sree Dharma Sastha Temple and `2` Ettumanoor Mahadeva Temple.

| Method | Path | What it does |
|--------|------|--------------|
| POST | `/api/temples/{templeId}/items` | Add a prasadam item (`name`, `price`, `active`, optional `dailyLimit`) |
| GET | `/api/temples/{templeId}/items` | List the temple's items by name |
| GET | `/api/temples/{templeId}/items/{itemId}` | Get one item |
| PUT | `/api/temples/{templeId}/items/{itemId}` | Replace all of an item's fields; leaving out `dailyLimit` removes the limit |
| POST | `/api/temples/{templeId}/orders` | Place an order; the server computes the total and rejects an order over an item's daily limit (409) |
| GET | `/api/temples/{templeId}/orders` | Search orders by `collectionDate`, `status` and `phone` (all optional), in pages: `page` from 0, `size` up to 100 |
| GET | `/api/orders/{orderId}` | Get an order by id |
| POST | `/api/orders/{orderId}/cancel` | Cancel an order, which frees its daily limit and records `cancelledAt`; a second cancel is a 409 |
| GET | `/api/temples/{templeId}/reports/daily-collection?date=2027-01-10` | Total amount, and quantity and amount per item, for orders placed on that date (IST), cancelled ones excluded |

Example (use a `collectionDate` of today or later):
```bash
curl -X POST localhost:8080/api/temples/1/items -H 'Content-Type: application/json' \
  -d '{"name":"Aravana","price":100,"active":true}'
curl -X POST localhost:8080/api/temples/1/orders -H 'Content-Type: application/json' \
  -d '{"devoteeName":"Lakshmi","phone":"+91 98765 43210","collectionCounter":"Pamba",
       "collectionDate":"2027-01-10","items":[{"itemId":1,"quantity":2}]}'
curl localhost:8080/api/orders/1
curl 'localhost:8080/api/temples/1/orders?phone=9876543210&status=PLACED&page=0&size=20'
```

## Tech stack and conventions
- Java 21, Spring Boot 3.5 (Web, Validation, Data JPA), H2, Flyway, springdoc-openapi (Swagger UI),
  Maven wrapper.
- Layered layout: `controller` → `service` → `repository`, with `entity`, `dto` (request/response
  records), `mapper` and `exception` packages.
- Every error uses one JSON shape: `timestamp`, `status`, `error`, `message`, `path`, `fieldErrors`.
- Times use the business time zone `app.time-zone` (default `Asia/Kolkata`) through an injected `Clock`.
- CI: GitHub Actions runs `./mvnw -B verify` on every pull request and on every push to `main`.
