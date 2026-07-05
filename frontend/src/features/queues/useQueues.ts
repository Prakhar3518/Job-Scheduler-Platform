import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { apiClient } from '@/api/client';
import type { PageResponse, Queue, QueueStats } from '@/types';

const base = (orgId: number, projectId: number) =>
  `/organizations/${orgId}/projects/${projectId}/queues`;

export function useQueues(orgId: number, projectId: number) {
  return useQuery({
    queryKey: ['queues', orgId, projectId],
    queryFn: async () => {
      const { data } = await apiClient.get<PageResponse<Queue>>(base(orgId, projectId));
      return data;
    },
  });
}

export function useQueueStats(orgId: number, projectId: number, queueId: number) {
  return useQuery({
    queryKey: ['queue-stats', queueId],
    queryFn: async () => {
      const { data } = await apiClient.get<QueueStats>(`${base(orgId, projectId)}/${queueId}/stats`);
      return data;
    },
    // Stats poll every 5s as a fallback for anything the WebSocket feed
    // doesn't cover — belt-and-suspenders for a
    // dashboard where staleness is more costly than a small amount of
    // redundant polling.
    refetchInterval: 5000,
  });
}

export function useSetQueuePaused(orgId: number, projectId: number) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: async ({ queueId, paused }: { queueId: number; paused: boolean }) => {
      const action = paused ? 'pause' : 'resume';
      const { data } = await apiClient.post<Queue>(`${base(orgId, projectId)}/${queueId}/${action}`);
      return data;
    },
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['queues', orgId, projectId] }),
  });
}
