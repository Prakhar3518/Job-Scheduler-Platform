# API Documentation

Base path: `/api/v1`. Live interactive docs (Swagger UI) are available at `/swagger-ui.html` once `api-server` is running — this document is the static reference for review without needing to run the app.

All authenticated endpoints require `Authorization: Bearer <accessToken>`. All list endpoints return the shared `PageResponse<T>` envelope: `{ content, page, size, totalElements, totalPages, last }`.

## Authentication — `/auth`

| Method | Path | Auth | Description |
|---|---|---|---|
| POST | `/auth/register` | Public | Create an account. Always assigns `USER` role — no self-service path to `ADMIN` exists anywhere. |
| POST | `/auth/login` | Public | Returns `{ accessToken, refreshToken, tokenType, expiresInSeconds, user }`. |
| POST | `/auth/refresh` | Public (body carries the refresh token) | Rotates the refresh token. Reusing an already-rotated token revokes **all** active sessions for that user (compromise assumed). |
| POST | `/auth/logout` | Public (body carries the refresh token) | Revokes the given refresh token only. |

## Organizations — `/organizations`

| Method | Path | Auth | Description |
|---|---|---|---|
| POST | `/organizations` | Authenticated | Create an org. Creator automatically becomes `ORG_ADMIN`. |
| GET | `/organizations/{id}` | Member | Get org details. |
| GET | `/organizations/{id}/members` | Member | Paginated member list. |
| POST | `/organizations/{id}/members` | **ORG_ADMIN** | Add a member by email + role. |
| DELETE | `/organizations/{id}/members/{userId}` | **ORG_ADMIN** | Remove a member (cannot remove the owner). |

## Projects — `/organizations/{orgId}/projects`

| Method | Path | Auth | Description |
|---|---|---|---|
| POST | `/` | Member | Create a project. |
| GET | `/{projectId}` | Member | Get project. |
| GET | `/` | Member | List, searchable (`?search=`), sortable (`?sortBy=name\|createdAt\|updatedAt&direction=asc\|desc`). |
| PATCH | `/{projectId}` | Member | Update name/description. Slug is immutable. |
| DELETE | `/{projectId}` | **ORG_ADMIN** | Irreversible — cascades to every queue/job underneath. |

## Queues — `/organizations/{o}/projects/{p}/queues`

| Method | Path | Auth | Description |
|---|---|---|---|
| POST | `/` | Member | Create a queue. |
| GET | `/{queueId}` | Member | Get queue. |
| GET | `/` | Member | List, sortable by `name\|priority\|createdAt`. |
| PATCH | `/{queueId}/config` | Member | Update concurrency/rate-limit/priority/retry-policy. **Requires the current `version`** — a stale value returns `409 STALE_VERSION`. |
| POST | `/{queueId}/pause` | Member | Stop claiming new jobs; in-flight jobs finish normally. |
| POST | `/{queueId}/resume` | Member | Undo pause. |
| POST | `/{queueId}/enable` | Member | Enable a disabled queue. |
| POST | `/{queueId}/disable` | Member | Disable — also rejects new job *submissions*, not just claiming (distinct from pause). |
| GET | `/{queueId}/stats` | Member | `{ pending, running, failed, completed, deadLettered, cancelled, total }`. |
| DELETE | `/{queueId}` | **ORG_ADMIN** | Irreversible — cascades to every job in the queue. |

## Jobs — `/organizations/{o}/projects/{p}/queues/{q}/jobs`

| Method | Path | Auth | Description |
|---|---|---|---|
| POST | `/` | Member | Submit a job. See request shape below — response shape varies by `jobKind`. |
| GET | `/{jobId}` | Member | Get a job. |
| GET | `/` | Member | Job Explorer: filter by `?status=` and `?jobType=`, sortable by `priority\|nextRunAt\|createdAt\|status`. |
| POST | `/{jobId}/cancel` | Member | Only legal while `QUEUED`/`SCHEDULED` — cannot cancel a job already `RUNNING`. |
| GET | `/{jobId}/transitions` | Member | Full state-change audit trail. |
| GET | `/{jobId}/retry-history` | Member | Every retry attempt, most recent first. |
| GET | `/{jobId}/execution-logs` | Member | Every execution attempt, including stack traces on failure. |

### `POST /jobs` request body

```jsonc
{
  "jobType": "send_email",              // required — must match a registered JobHandler
  "payload": { "to": "a@b.com" },       // required
  "metadata": { "source": "signup" },   // optional
  "jobKind": "IMMEDIATE",               // IMMEDIATE | DELAYED | SCHEDULED | RECURRING | BATCH

  "delaySeconds": 60,                   // required if DELAYED
  "scheduledAt": "2026-08-01T09:00:00", // required if SCHEDULED, or first-fire time for RECURRING
  "cronExpression": "0 0 * * * *",      // required if RECURRING (6-field: sec min hour day month weekday)
  "additionalBatchPayloads": [ {...} ], // optional, BATCH only — extra payloads sharing one batch_id

  "dependsOnJobId": 1042,               // optional — this job won't be claimable until job 1042 COMPLETES
  "idempotencyKey": "order-42-confirm", // optional — resubmitting the same key returns the existing job, not a duplicate
  "priority": 10,
  "timeoutSeconds": 300,
  "retryPolicyId": 3,                   // optional — overrides the queue's default policy
  "maxRetries": 5
}
```

**Response shape depends on `jobKind`:**
- `IMMEDIATE` / `DELAYED` / `SCHEDULED` → single `JobResponse`
- `RECURRING` → `ScheduledJobResponse` (there's no single `Job` row yet — only the cron template; materialized jobs appear via the Job Explorer as each tick fires)
- `BATCH` → `JobResponse[]`

## Dead Letter Queue — `/organizations/{o}/projects/{p}/queues/{q}/dlq`

| Method | Path | Auth | Description |
|---|---|---|---|
| GET | `/` | Member | List unresolved entries. |
| GET | `/{entryId}` | Member | Inspect one entry — includes `aiFailureSummary`, a plain-English explanation of the likely failure cause (see `FailureSummaryService`). |
| POST | `/{entryId}/retry` | Member | Requeue the job (`retryCount` reset to 0). |
| DELETE | `/{entryId}` | Member | Dismiss — does **not** delete the underlying job or its audit trail. |
| GET | `/export` | Member | CSV export of all unresolved entries. |

## Workers — `/organizations/{o}/projects/{p}/workers`

| Method | Path | Auth | Description |
|---|---|---|---|
| GET | `/` | Member | List workers with their latest heartbeat timestamp. |
| GET | `/utilization` | Member | Live snapshot: `{ totalWorkers, busyWorkers, idleWorkers, offlineWorkers, utilizationPercent }`. |

## Metrics — `/organizations/{o}/projects/{p}/queues/{q}/metrics`

| Method | Path | Auth | Description |
|---|---|---|---|
| GET | `/?lastMinutes=60` | Member | Time-series, one point per minute bucket: `{ bucketStart, jobsCompleted, jobsFailed, jobsRetried, avgDurationMs, jobsPerSecond, successRate, failureRate, retryRate }`. |

## Error response shape (every non-2xx)

```json
{
  "timestamp": "2026-07-05T10:00:00Z",
  "status": 409,
  "errorCode": "STALE_VERSION",
  "message": "Queue was modified by someone else. Please reload and try again.",
  "path": "/api/v1/organizations/1/projects/1/queues/5/config",
  "fieldErrors": null
}
```
`fieldErrors` is populated only for `400 VALIDATION_FAILED` responses from `@Valid` bean-validation failures, mapping field name → message.

## WebSocket

STOMP over SockJS at `/ws`. Subscribe to `/topic/projects/{projectId}/jobs` for live push on every job state change (including creation) — payload: `{ jobId, queueId, status, updatedAt }`.
