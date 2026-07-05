import { useQuery } from '@tanstack/react-query';
import { apiClient } from '@/api/client';
import type { PageResponse } from '@/types';

interface StateTransition {
  id: number;
  fromStatus: string | null;
  toStatus: string;
  reason: string | null;
  workerId: number | null;
  transitionedAt: string;
}

interface RetryHistoryEntry {
  id: number;
  attemptNumber: number;
  failureReason: string | null;
  delayAppliedSeconds: number;
  retriedAt: string;
}

interface ExecutionLogEntry {
  id: number;
  workerId: number | null;
  attemptNumber: number;
  status: 'SUCCESS' | 'FAILURE' | 'TIMEOUT';
  startedAt: string;
  finishedAt: string;
  durationMs: number;
  errorMessage: string | null;
  stackTrace: string | null;
}

const base = (orgId: number, projectId: number, queueId: number, jobId: number) =>
  `/organizations/${orgId}/projects/${projectId}/queues/${queueId}/jobs/${jobId}`;

export function useJobTransitions(orgId: number, projectId: number, queueId: number, jobId: number) {
  return useQuery({
    queryKey: ['job-transitions', jobId],
    queryFn: async () => {
      const { data } = await apiClient.get<PageResponse<StateTransition>>(`${base(orgId, projectId, queueId, jobId)}/transitions`);
      return data;
    },
    enabled: !!jobId,
  });
}

export function useJobRetryHistory(orgId: number, projectId: number, queueId: number, jobId: number) {
  return useQuery({
    queryKey: ['job-retry-history', jobId],
    queryFn: async () => {
      const { data } = await apiClient.get<PageResponse<RetryHistoryEntry>>(`${base(orgId, projectId, queueId, jobId)}/retry-history`);
      return data;
    },
    enabled: !!jobId,
  });
}

export function useJobExecutionLogs(orgId: number, projectId: number, queueId: number, jobId: number) {
  return useQuery({
    queryKey: ['job-execution-logs', jobId],
    queryFn: async () => {
      const { data } = await apiClient.get<PageResponse<ExecutionLogEntry>>(`${base(orgId, projectId, queueId, jobId)}/execution-logs`);
      return data;
    },
    enabled: !!jobId,
  });
}
