import { useQueues } from '@/features/queues/useQueues';
import { useQueueStats } from '@/features/queues/useQueues';
import { useWorkerUtilization } from '@/features/workers/useWorkers';
import { MetricCard } from '@/components/MetricCard';
import { ACTIVE_ORG_ID, ACTIVE_PROJECT_ID } from '@/components/AppShell';

export function DashboardPage() {
  const queuesQuery = useQueues(ACTIVE_ORG_ID, ACTIVE_PROJECT_ID);
  const utilizationQuery = useWorkerUtilization(ACTIVE_ORG_ID, ACTIVE_PROJECT_ID);

  return (
    <div className="p-8">
      <h1 className="text-lg font-semibold text-ink">Dashboard</h1>
      <p className="mt-1 text-sm text-ink-muted">Live overview of this project's queues and workers.</p>

      <div className="mt-6 grid grid-cols-4 gap-4">
        <MetricCard label="Active queues" value={queuesQuery.data?.totalElements ?? '—'} />
        <MetricCard
          label="Worker utilization"
          value={utilizationQuery.data ? `${Math.round(utilizationQuery.data.utilizationPercent * 100)}%` : '—'}
          accent
        />
        <MetricCard label="Busy workers" value={utilizationQuery.data?.busyWorkers ?? '—'} />
        <MetricCard label="Offline workers" value={utilizationQuery.data?.offlineWorkers ?? '—'} />
      </div>

      <h2 className="mt-8 mb-3 text-sm font-medium text-ink">Queue health</h2>
      <div className="grid grid-cols-3 gap-4">
        {queuesQuery.data?.content.map((q) => (
          <QueueHealthCard key={q.id} queueId={q.id} name={q.name} isPaused={q.isPaused} />
        ))}
      </div>
    </div>
  );
}

function QueueHealthCard({ queueId, name, isPaused }: { queueId: number; name: string; isPaused: boolean }) {
  const stats = useQueueStats(ACTIVE_ORG_ID, ACTIVE_PROJECT_ID, queueId);

  return (
    <div className="rounded-lg border border-border bg-bg-surface p-4">
      <div className="flex items-center justify-between">
        <span className="font-mono text-sm text-ink">{name}</span>
        {isPaused && (
          <span className="rounded-full bg-status-claimed/20 px-2 py-0.5 text-[10px] text-status-claimed">
            paused
          </span>
        )}
      </div>
      {stats.data && (
        <div className="mt-3 grid grid-cols-3 gap-2 text-xs">
          <div><span className="text-ink-muted">pending</span> <span className="font-mono text-ink">{stats.data.pending}</span></div>
          <div><span className="text-ink-muted">running</span> <span className="font-mono text-status-running">{stats.data.running}</span></div>
          <div><span className="text-ink-muted">failed</span> <span className="font-mono text-status-failed">{stats.data.failed}</span></div>
        </div>
      )}
    </div>
  );
}
