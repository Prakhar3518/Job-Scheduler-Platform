import { useQuery } from '@tanstack/react-query';
import { apiClient } from '@/api/client';
import type { PageResponse, WorkerInfo } from '@/types';

export function useWorkers(orgId: number, projectId: number) {
  return useQuery({
    queryKey: ['workers', orgId, projectId],
    queryFn: async () => {
      const { data } = await apiClient.get<PageResponse<WorkerInfo>>(
        `/organizations/${orgId}/projects/${projectId}/workers`
      );
      return data;
    },
    // Worker status is one of the more time-sensitive views in the
    // dashboard (an operator watching for a stuck/dead worker), so this
    // polls faster than most other list views.
    refetchInterval: 5000,
  });
}

export function useWorkerUtilization(orgId: number, projectId: number) {
  return useQuery({
    queryKey: ['worker-utilization', orgId, projectId],
    queryFn: async () => {
      const { data } = await apiClient.get(`/organizations/${orgId}/projects/${projectId}/workers/utilization`);
      return data;
    },
    refetchInterval: 5000,
  });
}
