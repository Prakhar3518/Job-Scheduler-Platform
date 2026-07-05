import { useMutation, useQueryClient } from '@tanstack/react-query';
import { apiClient } from '@/api/client';
import type { Queue } from '@/types';

interface QueueConfigUpdate {
  maxConcurrency: number;
  rateLimitPerSec: number | null;
  defaultRetryPolicyId: number | null;
  priority: number;
  version: number;
}

/**
 * Split out from useQueues.ts's other mutations because this one carries
 * the optimistic-lock `version` field the backend's QueueConfigUpdateRequest
 * requires — a 409 here means someone else changed the queue's config
 * since this form was opened, and the UI needs to surface that distinctly
 * from a generic error.
 */
export function useUpdateQueueConfig(orgId: number, projectId: number, queueId: number) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: async (update: QueueConfigUpdate) => {
      const { data } = await apiClient.patch<Queue>(
        `/organizations/${orgId}/projects/${projectId}/queues/${queueId}/config`,
        update
      );
      return data;
    },
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['queues', orgId, projectId] });
    },
  });
}
