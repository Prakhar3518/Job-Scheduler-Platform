export type JobStatus =
  | 'QUEUED' | 'SCHEDULED' | 'CLAIMED' | 'RUNNING'
  | 'COMPLETED' | 'FAILED' | 'RETRY' | 'DEAD_LETTER' | 'CANCELLED';

export type JobKind = 'IMMEDIATE' | 'DELAYED' | 'SCHEDULED' | 'RECURRING' | 'BATCH';

export interface PageResponse<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  last: boolean;
}

export interface Organization {
  id: number;
  name: string;
  slug: string;
  ownerId: number;
  createdAt: string;
}

export interface Project {
  id: number;
  organizationId: number;
  name: string;
  slug: string;
  description: string | null;
  createdAt: string;
  updatedAt: string;
}

export interface Queue {
  id: number;
  projectId: number;
  name: string;
  description: string | null;
  maxConcurrency: number;
  rateLimitPerSec: number | null;
  defaultRetryPolicyId: number | null;
  priority: number;
  isPaused: boolean;
  isEnabled: boolean;
  version: number;
  createdAt: string;
  updatedAt: string;
}

export interface QueueStats {
  queueId: number;
  pending: number;
  running: number;
  failed: number;
  completed: number;
  deadLettered: number;
  cancelled: number;
  total: number;
}

export interface Job {
  id: number;
  queueId: number;
  jobType: string;
  payload: Record<string, unknown>;
  metadata: Record<string, unknown> | null;
  idempotencyKey: string | null;
  priority: number;
  status: JobStatus;
  jobKind: JobKind;
  nextRunAt: string;
  timeoutSeconds: number;
  retryPolicyId: number | null;
  maxRetries: number;
  retryCount: number;
  batchId: number | null;
  claimedByWorkerId: number | null;
  claimedAt: string | null;
  startedAt: string | null;
  completedAt: string | null;
  createdAt: string;
  updatedAt: string;
}

export interface WorkerInfo {
  id: number;
  workerName: string;
  queueId: number | null;
  projectId: number;
  status: 'IDLE' | 'BUSY' | 'DRAINING' | 'OFFLINE';
  concurrency: number;
  startedAt: string;
  stoppedAt: string | null;
  lastHeartbeatAt: string | null;
}

export interface DeadLetterEntry {
  id: number;
  jobId: number;
  jobType: string;
  queueId: number;
  finalError: string | null;
  totalAttempts: number;
  movedAt: string;
  resolved: boolean;
  resolvedAction: string | null;
  resolvedAt: string | null;
}

export interface MetricPoint {
  bucketStart: string;
  jobsCompleted: number;
  jobsFailed: number;
  jobsRetried: number;
  avgDurationMs: number | null;
  jobsPerSecond: number;
  successRate: number;
  failureRate: number;
  retryRate: number;
}

export interface UserSummary {
  id: number;
  email: string;
  fullName: string;
  roles: string[];
}
