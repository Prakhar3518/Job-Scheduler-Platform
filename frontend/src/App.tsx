import { BrowserRouter, Routes, Route } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { AppShell } from '@/components/AppShell';
import { RequireAuth } from '@/components/RequireAuth';
import { LoginPage } from '@/pages/LoginPage';
import { DashboardPage } from '@/pages/DashboardPage';
import { QueuesPage } from '@/pages/QueuesPage';
import { QueueDetailPage } from '@/pages/QueueDetailPage';
import { JobDetailPage } from '@/pages/JobDetailPage';
import { WorkersPage } from '@/pages/WorkersPage';
import { MetricsPage } from '@/pages/MetricsPage';

const queryClient = new QueryClient({
  defaultOptions: {
    queries: {
      retry: 1,
      refetchOnWindowFocus: false,
    },
  },
});

export function App() {
  return (
    <QueryClientProvider client={queryClient}>
      <BrowserRouter>
        <Routes>
          <Route path="/login" element={<LoginPage />} />
          <Route element={<RequireAuth />}>
            <Route element={<AppShell />}>
              <Route path="/" element={<DashboardPage />} />
              <Route path="/queues" element={<QueuesPage />} />
              <Route path="/queues/:queueId" element={<QueueDetailPage />} />
              <Route path="/queues/:queueId/jobs/:jobId" element={<JobDetailPage />} />
              <Route path="/workers" element={<WorkersPage />} />
              <Route path="/metrics" element={<MetricsPage />} />
            </Route>
          </Route>
        </Routes>
      </BrowserRouter>
    </QueryClientProvider>
  );
}
