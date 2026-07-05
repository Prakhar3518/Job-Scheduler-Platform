import clsx from 'clsx';
import { useWorkers } from '@/features/workers/useWorkers';
import { ACTIVE_ORG_ID, ACTIVE_PROJECT_ID } from '@/components/AppShell';

const STATUS_COLOR: Record<string, string> = {
  IDLE: 'text-status-queued',
  BUSY: 'text-status-running',
  DRAINING: 'text-status-claimed',
  OFFLINE: 'text-status-deadletter',
};

function heartbeatAge(lastHeartbeatAt: string | null): { label: string; stale: boolean } {
  if (!lastHeartbeatAt) return { label: 'never', stale: true };
  const ageSeconds = (Date.now() - new Date(lastHeartbeatAt).getTime()) / 1000;
  const stale = ageSeconds > 60; // matches the backend reaper's default threshold
  if (ageSeconds < 60) return { label: `${Math.round(ageSeconds)}s ago`, stale };
  return { label: `${Math.round(ageSeconds / 60)}m ago`, stale };
}

export function WorkersPage() {
  const { data, isLoading } = useWorkers(ACTIVE_ORG_ID, ACTIVE_PROJECT_ID);

  return (
    <div className="p-8">
      <h1 className="text-lg font-semibold text-ink">Workers</h1>
      <p className="mt-1 text-sm text-ink-muted">
        Heartbeats older than 60s are flagged stale — the same threshold the reaper uses to reclaim their jobs.
      </p>

      {isLoading ? (
        <div className="mt-6 text-sm text-ink-muted">Loading workers…</div>
      ) : (
        <table className="mt-6 w-full text-sm">
          <thead>
            <tr className="border-b border-border text-left text-xs text-ink-muted">
              <th className="pb-2 font-normal">Worker</th>
              <th className="pb-2 font-normal">Status</th>
              <th className="pb-2 font-normal">Concurrency</th>
              <th className="pb-2 font-normal">Last heartbeat</th>
              <th className="pb-2 font-normal">Started</th>
            </tr>
          </thead>
          <tbody>
            {data?.content.map((w) => {
              const hb = heartbeatAge(w.lastHeartbeatAt);
              return (
                <tr key={w.id} className="border-b border-border/50">
                  <td className="py-3 font-mono text-ink">{w.workerName}</td>
                  <td className={clsx('py-3 font-mono text-xs', STATUS_COLOR[w.status])}>{w.status}</td>
                  <td className="py-3 font-mono text-ink-muted">{w.concurrency}</td>
                  <td className={clsx('py-3 font-mono text-xs', hb.stale ? 'text-status-failed' : 'text-ink-muted')}>
                    {hb.label}
                  </td>
                  <td className="py-3 font-mono text-ink-muted text-xs">{new Date(w.startedAt).toLocaleString()}</td>
                </tr>
              );
            })}
          </tbody>
        </table>
      )}
    </div>
  );
}
