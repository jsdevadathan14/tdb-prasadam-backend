# CLAUDE.md: Prasadam Pre-order Service (`tdb-prasadam-backend`)

Pre-order service for prasadam (temple food offerings such as Aravana, Appam or Payasam): a devotee
orders and pays in advance, then collects at a temple counter on a chosen date. Built in four problems:
P1 Items and Orders API, P2 Order Search, P3 Daily Limits, P4 Cancellation and Daily Collection.
Each problem is one branch, one PR and one merge into `main`. The brief, with its acceptance
criteria, is in `.claude/assignment/requirements.md`; the decision log is `.claude/assignment/notes.md`.

## Stack
- Java 21, Spring Boot 3.5.x (`spring-boot-starter-parent`), Maven through the wrapper (`./mvnw`).
- Spring Web, Bean Validation, Spring Data JPA, H2 (in-memory), Flyway.
- Tests: JUnit 5, Spring Boot Test, MockMvc, AssertJ, Mockito.
- springdoc-openapi (2.x, the Spring Boot 3 line) serves Swagger UI at `/swagger-ui.html`.
- Do not add other dependencies (Lombok, MapStruct, …) unless the brief or the user asks for them.

## Commands (use the Bash tool, from the repo root)
| What | Command |
|------|---------|
| Build and all tests (the CI command) | `./mvnw -B verify` |
| Quiet test run (harness `TEST_CMD`) | `./mvnw -q verify` |
| One test class | `./mvnw -q test -Dtest=ErrorShapeApiTest` |
| Run the app | `./mvnw spring-boot:run` (port 8080) |

## Layout: layered (HARD RULE)
Base package `com.tdb.prasadam`. Code goes in the
package for its layer, never in a feature package:
```
com.tdb.prasadam
├── TdbPrasadamBackendApplication.java
├── config/       TimeConfig (Clock bean, zone from app.time-zone, default Asia/Kolkata), other @Configuration
├── controller/   REST controllers only: thin, call one service method, return DTOs
├── service/      business rules and @Transactional (interface + impl only if useful)
├── repository/   Spring Data JPA repositories
├── entity/       JPA entities and the enums they use
├── dto/
│   ├── request/  request records with Bean Validation annotations
│   └── response/ response records
├── mapper/       entity <-> DTO mapping (plain classes, no MapStruct)
└── exception/    ApiError, GlobalExceptionHandler, NotFoundException, ConflictException
```
Tests mirror the layers: `controller/` (MockMvc API tests extending `support.ApiTestBase`),
`service/` (plain unit tests with Mockito and a fixed `Clock`), `support/` (`ApiTestBase`,
`FixedClockConfig`).

Rules (a reviewer finding if broken):
- **Flow is controller → service → repository.** Controllers never inject or call a repository.
  Services never return to a controller anything but DTO records (or primitives).
- **Entities never leave the service layer.** Controllers take and return `dto` records only; the
  `mapper/` classes convert entity ↔ DTO and are called from the service.
- **Business rules live in `service/`,** not in controllers (no logic beyond calling the service) and
  not in entities (entities hold state and simple invariants only).
- **Each new feature adds a class in each layer it needs,** e.g. `BookingController`,
  `BookingService`, `BookingRepository`, `Booking` (+ `BookingStatus`), `BookingRequest` /
  `BookingResponse`, `BookingMapper`. Never a feature package (`com.tdb.prasadam.booking`).
- Constructor injection only (no field `@Autowired`). Controllers return `ResponseEntity` or use
  `@ResponseStatus` for 201/204.

## Domain
Entities
- **Temple** (`temples`): `id`, `name`. Reference data seeded by migration; no management API.
- **PrasadamItem** (`prasadam_items`): belongs to a temple; `name` (unique per temple), `price`,
  `active`, and from P3 an optional `dailyLimit` (null = unlimited).
- **PrasadamOrder** (`prasadam_orders`): belongs to a temple; `devoteeName`, `phone`,
  `collectionCounter` (free text), `collectionDate`, `status`, `totalAmount`, `placedAt` and, once
  cancelled, `cancelledAt` (`Instant`).
- **OrderLine** (`order_lines`): belongs to an order; the item, `itemName` and `unitPrice` as they were
  when ordered, `quantity`, `lineTotal`.

Statuses: `PLACED` → `CANCELLED` (final). There are no others.

Rules
| Rule | Problem |
|------|---------|
| The server computes `lineTotal = unitPrice × quantity` and `totalAmount = Σ lineTotal`; the client never sends prices | P1 |
| Every item in an order belongs to the order's temple (else 404) and is active (else 409); an item appears once per order (else 400) | P1 |
| `collectionDate` is today (IST) or later (else 400) | P1 |
| Phone is stored as 10 digits starting 6–9; an optional `+91`, `91` or `0` prefix, spaces and hyphens are stripped, for storage and for search | P1, P2 |
| Orders list: per temple, filter by `collectionDate` and `status`, search by phone, paged, stable order | P2 |
| Quantity in non-cancelled orders per item per **collection date** never exceeds `dailyLimit` (else 409), including under simultaneous requests | P3 |
| Cancelling frees the order's daily limit; cancelling twice is a 409 | P4 |
| The daily collection report covers a temple's non-cancelled orders by the IST date they were **placed**; report total = Σ item totals | P4 |

## Conventions

### Errors: one JSON shape
Every error response (400, 404, 405, 409, 500, …) has the same body, built by the single
`@RestControllerAdvice` `exception.GlobalExceptionHandler`:
```json
{
  "timestamp": "2026-01-05T03:30:00Z",
  "status": 409,
  "error": "Conflict",
  "message": "Booking 12 already covers 10:00–11:00",
  "path": "/api/bookings",
  "fieldErrors": [ { "field": "end", "message": "must be after start" } ]
}
```
- `fieldErrors` is always present (empty unless it is a validation error). Validation failures return
  400 with one entry per invalid field. Malformed JSON, a wrong-type path/query value, or a missing
  parameter also return 400.
- Unknown resource → 404 (`NotFoundException`, message names the id). Clash with the current state
  (duplicate, overlap, wrong status, DB constraint or lock lost) → 409 (`ConflictException`, or the
  mapped `DataIntegrityViolationException` / locking exceptions). Anything unexpected → 500 with the
  generic message `Unexpected error`: never leak stack traces or exception text.
- `timestamp` comes from the injected `Clock`. Add a handler there for any new exception type; never
  build error bodies in controllers.

### Money
- `BigDecimal` only, never `double`/`float`. Scale 2, `RoundingMode.HALF_UP`, a `DECIMAL(12,2)` (or
  wider) column, and compare with `compareTo`, not `equals`. Validate with `@DecimalMin`/`@Digits`.

### Time
- "Now" always comes from the injected `java.time.Clock` bean (`config.TimeConfig`, zone
  `app.time-zone`, default `Asia/Kolkata`): `LocalDateTime.now(clock)`, `Instant.now(clock)`. Never the
  no-argument `now()`. Tests pin the clock (`support.FixedClockConfig`).
- Business date-times are `LocalDate`/`LocalDateTime` in the business zone, ISO-8601 in JSON
  (`2026-01-05T10:00:00`). Audit timestamps (`createdAt`) are `Instant` (UTC).
- Intervals are half-open `[start, end)`. Overlap test: `a.start < b.end && b.start < a.end`.

### Database and migrations
- Flyway owns the schema: `src/main/resources/db/migration/V<n>__<description>.sql`, with
  `spring.jpa.hibernate.ddl-auto=validate`. `V1__baseline.sql` is the empty setup migration; the first
  feature adds `V2__…`. Never edit a migration that has been merged; add a new one.
- Put rules in the schema too: `NOT NULL`, `UNIQUE`, `CHECK` (e.g. `amount > 0`, `start_time < end_time`),
  foreign keys, and an index for every hot lookup / filter / sort column (`CREATE INDEX idx_<table>_<cols>`).
- Seed reference data through a Flyway migration, so every instance sees the same data.

### Paging
- Any list that can grow without bound takes `page` (0-based, default 0) and `size` (default 20,
  max 100, validated), has a stable sort (ending in the id), and returns
  `{ "content": [...], "page", "size", "totalElements", "totalPages" }` as a response record (never
  Spring's `Page` itself).
- A list bounded by its natural scope (e.g. one day's slots) may be a plain JSON array; say so in notes.md.

### Concurrency: enforced by the database
- Correctness must hold with several app instances on one database, so the guarantee comes from the
  database, never from JVM locks (`synchronized`, in-memory maps).
- Pick per case and record it as a `D:` line: a `UNIQUE` constraint (duplicates), a pessimistic lock
  (`@Lock(PESSIMISTIC_WRITE)` on the parent row, then check, then write), an optimistic `@Version`, or an
  atomic conditional `UPDATE … WHERE stock >= :qty`.
- Lost races (constraint violation, lock timeout, stale version) map to 409 in the error shape, never 500.
- Retries that must not double-apply use an `Idempotency-Key` header stored under a `UNIQUE` constraint.
- Prove it with a test: a thread pool and a start latch firing N requests at once, then assert exactly
  one success and the database row count.

### Transactions
- `@Transactional` on service methods only (`readOnly = true` for queries), never on controllers or
  repositories. A check-then-write lives in one transaction. `spring.jpa.open-in-view` is off, so map to
  DTOs inside the transaction.

### Validation
- Bean Validation on request records (`@NotBlank`, `@NotNull`, `@Size`, `@Positive`, `@Email`,
  `@Pattern`, …) with clear messages, and `@Valid` on the `@RequestBody`. Constrain query/path params
  too (`@Min`, `@Max`).
- Cross-field and state rules are checked in the service and thrown as 400 (with the field name) or
  409; never silently corrected.
- Normalise input in one place (trim, lower-case emails) before checks and storage.

### Tests: one per acceptance criterion
- Every acceptance criterion has at least one automated test named after it:
  `@DisplayName("Qn-ACm: <criterion in a few words>")` (use the brief's label, e.g. `P2-AC3`), so the
  PR's "How to test" can list them.
- API behaviour: `@SpringBootTest` + MockMvc via `support.ApiTestBase` (H2 + Flyway, pinned clock);
  assert status and the response body, including the error shape. Pure logic: plain unit tests in `service/`.
- Tests are independent: clean the tables you write in `@BeforeEach`; never rely on test order.

### CI
- `.github/workflows/ci.yml` runs `./mvnw -B verify` on every pull request and on pushes to `main`
  (ubuntu-latest, Temurin 21, Maven cache).
- Every PR must be green before it is merged (`/land-pr` checks `gh-pinned pr checks <N>`), and the
  final submission needs a green run on `main`. `mvnw` is stored executable in git (mode 100755).

## Git workflow
- `main` holds only the setup commit plus merge commits. All work happens on the problem branches:

| # | Problem | Branch |
|---|---------|--------|
| P1 | Items and Orders API | `feature/p1-items` |
| P2 | Order Search | `feature/p2-order-search` |
| P3 | Daily Limits | `feature/p3-daily-limits` |
| P4 | Cancellation and Daily Collection | `feature/p4-cancellation-report` |

- Cut each branch from the latest `main` (`git switch main && git pull --ff-only` first). Branch names
  must match `BRANCH_REGEX` in `.claude/harness.env`.
- Commit in small, meaningful steps (`Add booking schema and entity`, `Reject overlapping bookings`).
  Never `fix`, `changes`, `wip` or `final` (the commit-msg hook blocks them).
- Each PR goes `/raise-pr` → `/review-pr <N>` → `/land-pr <N>`. Merge style: `MERGE_STYLE` in harness.env.
- README: each PR fills its own row of the `## Pull requests` table.

### PR description template (from the brief; use these headings exactly)
```
## Problem
## Assumptions
## Decisions & trade-offs
## How to test
```
