import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { apiClient } from '@/api/client';
import type { DeadLetterEntry, PageResponse } from '@/types';

const base = (orgId: number, projectId: number, queueId: number) =>
  `/organizations/${orgId}/projects/${projectId}/queues/${queueId}/dlq`;

export function useDeadLetterEntries(orgId: number, projectId: number, queueId: number) {
  return useQuery({
    queryKey: ['dlq', queueId],
    queryFn: async () => {
      const { data } = await apiClient.get<PageResponse<DeadLetterEntry>>(base(orgId, projectId, queueId));
      return data;
    },
    enabled: !!queueId,
  });
}

export function useRetryDlqEntry(orgId: number, projectId: number, queueId: number) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (entryId: number) => apiClient.post(`${base(orgId, projectId, queueId)}/${entryId}/retry`),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['dlq', queueId] }),
  });
}

export function useDeleteDlqEntry(orgId: number, projectId: number, queueId: number) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (entryId: number) => apiClient.delete(`${base(orgId, projectId, queueId)}/${entryId}`),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['dlq', queueId] }),
  });
}
