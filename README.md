# Distributed Job Scheduling Platform

A background job scheduling system in the spirit of BullMQ, Sidekiq, and Hangfire: organizations own projects, projects own queues, queues hold jobs, and a pool of worker processes claims and executes them. Built to demonstrate concurrency correctness, API design, and operational tooling at production quality rather than as a toy CRUD app.

## Architecture

```
┌─────────────┐     ┌──────────────┐     ┌─────────────────┐
│   React     │────▶│  Spring Boot  │────▶│     MySQL 8      │
│  Dashboard  │◀────│   API Server  │◀────│  (source of truth)│
└─────────────┘ WS  └──────────────┘     └─────────────────┘
                            │
                            ▼
                     ┌──────────────┐
                     │ Worker Pool  │  (N independent processes)
                     │ poll → claim │
                     │ → execute    │
                     └──────────────┘
```

Two Spring Boot deployables share one `common` module of JPA entities and enums, but coordinate only through the database — no direct RPC between them.

- **`api-server`** — REST API, auth, dashboard backend, WebSocket push, the abandoned-job reaper, and the recurring-job dispatcher.
- **`worker-service`** — polling and execution engine. No web stack; it's not a web service and doesn't carry the overhead of one.
- **`common`** — shared entities and enums, so both processes agree on the schema mapping.

This split is what makes worker scaling free: `docker compose up --scale worker-service=5` works because every worker instance independently contends for jobs through the same atomic claim query.

## Job claiming

```sql
SELECT id FROM jobs
WHERE queue_id = ? AND status = 'QUEUED' AND next_run_at <= NOW()
  AND (depends_on_job_id IS NULL OR EXISTS (
      SELECT 1 FROM jobs dep WHERE dep.id = depends_on_job_id AND dep.status = 'COMPLETED'
  ))
ORDER BY priority DESC, next_run_at ASC
LIMIT ?
FOR UPDATE SKIP LOCKED;

UPDATE jobs SET status = 'CLAIMED', claimed_by_worker_id = ?, claimed_at = NOW()
WHERE id IN (...);
```

`SKIP LOCKED` lets N workers poll the same queue without blocking each other or double-claiming a row. Job claiming uses pessimistic row locks for this reason; queue configuration edits use optimistic locking (`@Version`) instead, since that's low-contention, admin-driven traffic where a clear conflict error is better UX than a lock. Pause/resume uses pessimistic locking again, since it's a boolean flip a human might click twice in a row.

## Job lifecycle

```
SCHEDULED → QUEUED → CLAIMED → RUNNING → COMPLETED
                                   │
                                 FAILED → RETRY → QUEUED (loop)
                                   │
                              DEAD_LETTER
```

Legal transitions are defined once, in `JobStatus.canTransitionTo()`, and every status change in the system goes through `JobStateMachine` — no code path sets `job.status` directly. That single choke point makes illegal transitions structurally impossible, guarantees every change gets an audit row in the same transaction it occurs in, and drives the WebSocket push with no call site able to forget it.

## Setup

### Local
```bash
mysql -u root < schema.sql
cd job-scheduler-platform
mvn clean install
mvn spring-boot:run -pl api-server                                  # terminal 1
WORKER_TARGET_PROJECT_ID=1 mvn spring-boot:run -pl worker-service   # terminal 2
cd frontend && npm install && npm run dev                            # terminal 3
```

### Docker
```bash
cp .env.example .env    # set WORKER_TARGET_PROJECT_ID after creating a project
docker compose up
```
Dashboard at `localhost:3000`, API at `localhost:8080`, Swagger UI at `localhost:8080/swagger-ui.html`.

## Documentation

- `docs/architecture.png` / `.svg` — system diagram
- `docs/erd.png` / `.svg` — full 18-table schema
- `docs/job-lifecycle-sequence.png`, `docs/auth-refresh-sequence.png` — sequence diagrams
- `docs/API.md` — full endpoint reference
- `docs/DESIGN_DECISIONS.md` — extended rationale behind the choices below
- `/swagger-ui.html` — live interactive API docs

## Design decisions

| Decision | Rationale |
|---|---|
| Two deployables, shared DB, no direct RPC | Independent scaling; a worker crash doesn't affect the API |
| `SKIP LOCKED` for claiming, optimistic locking for config, pessimistic for pause/resume | Three different contention profiles, three matching strategies |
| Refresh tokens are opaque and DB-backed, not JWT | Instant single-token revocation and reuse detection without a blocklist |
| Organizations are a real access-control boundary | Org-scoped roles (`ORG_ADMIN`/`MEMBER`) distinct from platform roles, enforced through one gate (`OrganizationAccessService`) |
| Recurring-job dispatcher and metrics aggregator use MySQL named locks | Correct under horizontally scaled `api-server` replicas without a custom lock table |
| Rate limiting enforced as a DB-side sliding window | Correct across the whole worker fleet; an in-memory per-process counter would undercount |
| Workflow dependencies via a single self-referencing FK | Covers "run this after that" without the complexity of a full DAG scheduler |

## Bonus features

| Feature | Status |
|---|---|
| WebSocket live updates | Full — every job state change, including creation |
| Role-based access control | Full — platform roles + org-scoped roles |
| Rate limiting | Full — DB-side sliding window, correct under horizontal worker scaling |
| Distributed locking | Full — MySQL `GET_LOCK`/`RELEASE_LOCK`, used by the dispatcher and metrics aggregator |
| Workflow dependencies | Linear chains only, no multi-predecessor DAG or cycle detection |
| AI-generated failure summaries | Pluggable `FailureSummaryService` interface with a heuristic default; swapping in an LLM-backed implementation is one class |
| Queue sharding | Manual pinning via `WORKER_TARGET_QUEUE_ID`, not consistent-hash partitioning |
| Event-driven execution | State changes push WebSocket events; core execution remains poll-based by design |

## Known limitations

- Job execution timeouts cannot forcibly kill a misbehaving handler thread — `Thread.interrupt()` is cooperative in the JVM. The platform marks the job as timed out and moves on; it cannot guarantee the underlying thread stops.
- The WebSocket broker is Spring's in-memory `SimpleBroker`, correct for a single `api-server` instance. Scaling the API server horizontally would need an external STOMP relay.
- Workflow dependencies are linear chains, not a general DAG.
- The Java modules were structurally validated (imports, method signatures, and cross-file consistency checked by hand) but not built end-to-end with `mvn`, since this environment's network doesn't reach Maven Central. Run `mvn clean install` as the first step locally. The database schema was validated against a live MySQL-compatible instance, and the frontend was built and type-checked successfully.

## Testing

JUnit 5 and Mockito, focused on the logic most likely to hide a subtle bug:

- `JobStateMachineTest`, `RetryServiceTest` — illegal-transition guards and the `FAILED → RETRY → QUEUED` hop sequence
- `RetryDelayCalculatorTest` — all three backoff strategies and the max-delay cap
- `JobServiceTest` — idempotency dedup, per-kind field validation
- `OrganizationAccessServiceTest` — platform-admin bypass and membership boundaries
- `QueueServiceTest` — optimistic-lock version checking, pessimistic pause/resume, stats aggregation
- `AuthServiceTest`, `JwtServiceTest` — no self-service path to `ADMIN`, token tamper rejection

```bash
mvn test -pl api-server -am
mvn test -pl worker-service -am
```

## Repository layout

```
job-scheduler-platform/
├── common/            # shared JPA entities and enums
├── api-server/        # REST API, auth, dashboard backend, reaper, dispatcher, WebSocket
├── worker-service/    # polling and execution engine
├── frontend/          # React + Vite + TypeScript + Tailwind dashboard
├── docs/              # diagrams, API reference, design decisions
├── schema.sql
├── docker-compose.yml
└── .env.example
```
