# Design Decisions

## Two deployables sharing one database

`api-server` and `worker-service` never call each other directly. They coordinate entirely through MySQL: the API writes `jobs` rows, workers poll and claim them, status flows back through the same tables. This is the same model Sidekiq, Celery, and Hangfire use.

A message queue (RabbitMQ, SQS) would remove the polling overhead but would also mean solving exactly-once delivery at the queue layer in addition to keeping the database in sync — more moving parts for a project centered on demonstrating database-level concurrency primitives clearly. Polling a well-indexed query every second is cheap enough that the tradeoff favors simplicity here.

## Three locking strategies for three problems

| Operation | Strategy | Reason |
|---|---|---|
| Job claiming | `SKIP LOCKED`, non-blocking | High contention across N workers; optimistic retries would thrash under load |
| Queue config edits | Optimistic (`@Version`) | Low-contention admin traffic; a clear conflict message beats a lock |
| Pause / resume / enable / disable | Pessimistic, blocking | A human might double-click; the second click should see the already-applied state, not race against it |

## Refresh tokens are opaque, not JWT

A JWT refresh token can't be revoked before its natural expiry without a separate blocklist, which puts you back to needing database-backed state anyway, split awkwardly across two representations. An opaque random token, with only its SHA-256 hash stored, makes single-token revocation a single indexed update, and reuse detection falls out naturally from the same table.

## Organizations as a real access-control boundary

`organization_memberships` carries its own `org_role` (`ORG_ADMIN` / `MEMBER`), independent of the platform-level `Role`, and every authorization check for org-scoped resources goes through one class, `OrganizationAccessService`. Billing, email invitations, and org-level quotas were left out — they would add breadth without adding to the parts of the system this project is meant to demonstrate.

## JobStateMachine as the single point of mutation

Every job status change goes through one method in one class per deployable, which validates the transition against `JobStatus.canTransitionTo`, writes an audit row in the same transaction, and fires the WebSocket push — all three happen unconditionally, so no call site can do one without the others. `worker-service` has its own copy of this class since it's a separate deployable with its own repository beans, but both delegate the legality check to the same enum in `common`, so the rules can't drift even though the wiring is duplicated.

## Distributed locking via MySQL named locks

Two scheduled tasks — the recurring-job dispatcher and the metrics aggregator — need "only one instance runs this tick" semantics once `api-server` is horizontally scaled. A custom locks table would need its own stale-lock cleanup for the case where the lock holder crashes; MySQL's `GET_LOCK`/`RELEASE_LOCK` are session-scoped and release automatically when the holding connection drops, which avoids that problem outright. The one sharp edge: acquire and release must happen on the same physical connection, not just the same logical transaction, since connection pooling can otherwise hand two separate `@Transactional` calls different underlying connections. `DistributedLock.runIfLocked()` wraps acquire, task, and release in a single transaction for exactly this reason.

## Rate limiting as a database-side sliding window

An in-memory rate limiter is scoped to one process, so it would undercount the moment more than one worker is running — each instance only knows about its own claims. Since `claimed_at` is already shared database state, the claim query counts jobs claimed across the whole queue in the last second and shrinks its own batch size accordingly, which keeps the limit correct regardless of how many workers are running.

## Workflow dependencies via a single foreign key

`jobs.depends_on_job_id` supports linear dependencies — job B waits for job A — folded into the claim query as an `EXISTS` check. A full DAG scheduler with multiple predecessors and cycle detection is a legitimately larger feature than what "run this after that" calls for, and was scoped down deliberately rather than attempted partially.

## AI failure summaries as a pluggable interface

`FailureSummaryService` is an interface with one default implementation, a heuristic pattern-matcher over common exception signatures (connection refused, timeout, out of memory, auth failures) that requires no external API and works offline. Every call site depends on the interface, not the concrete class, so a real LLM-backed implementation is a drop-in replacement without touching anything else.

## Explicit non-goals

- Full queue sharding (consistent-hash partition assignment) — a worker can be pinned to a single queue via configuration, which is a partial answer, not general sharding.
- An external message broker for WebSocket fan-out — the in-memory broker is correct for one `api-server` instance; scaling that horizontally needs a STOMP relay, which is a larger infrastructure change than anything else in this list.
- Forcibly terminating a job execution thread on timeout — `Thread.interrupt()` is cooperative in the JVM, and no amount of application code changes that.
