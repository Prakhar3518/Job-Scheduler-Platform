import { useQuery } from '@tanstack/react-query';
import { apiClient } from '@/api/client';
import type { MetricPoint } from '@/types';

export function useQueueMetrics(orgId: number, projectId: number, queueId: number, lastMinutes = 60) {
  return useQuery({
    queryKey: ['metrics', queueId, lastMinutes],
    queryFn: async () => {
      const { data } = await apiClient.get<MetricPoint[]>(
        `/organizations/${orgId}/projects/${projectId}/queues/${queueId}/metrics`,
        { params: { lastMinutes } }
      );
      return data;
    },
    enabled: !!queueId,
    refetchInterval: 15000,
  });
}
