import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { apiClient } from '@/api/client';
import type { Job, JobStatus, PageResponse } from '@/types';

const base = (orgId: number, projectId: number, queueId: number) =>
  `/organizations/${orgId}/projects/${projectId}/queues/${queueId}/jobs`;

export interface JobFilters {
  status?: JobStatus;
  jobType?: string;
  page?: number;
  size?: number;
}

export function useJobs(orgId: number, projectId: number, queueId: number, filters: JobFilters) {
  return useQuery({
    queryKey: ['jobs', queueId, filters],
    queryFn: async () => {
      const { data } = await apiClient.get<PageResponse<Job>>(base(orgId, projectId, queueId), {
        params: filters,
      });
      return data;
    },
    enabled: !!queueId,
  });
}

export function useCancelJob(orgId: number, projectId: number, queueId: number) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: async (jobId: number) => {
      const { data } = await apiClient.post<Job>(`${base(orgId, projectId, queueId)}/${jobId}/cancel`);
      return data;
    },
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['jobs', queueId] }),
  });
}
