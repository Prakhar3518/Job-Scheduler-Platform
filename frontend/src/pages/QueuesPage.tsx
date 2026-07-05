import { useState } from 'react';
import { Link } from 'react-router-dom';
import { useQueues, useSetQueuePaused } from '@/features/queues/useQueues';
import { ACTIVE_ORG_ID, ACTIVE_PROJECT_ID } from '@/components/AppShell';
import { QueueConfigModal } from '@/components/QueueConfigModal';
import type { Queue } from '@/types';

export function QueuesPage() {
  const { data, isLoading } = useQueues(ACTIVE_ORG_ID, ACTIVE_PROJECT_ID);
  const setPaused = useSetQueuePaused(ACTIVE_ORG_ID, ACTIVE_PROJECT_ID);
  const [configuring, setConfiguring] = useState<Queue | null>(null);

  return (
    <div className="p-8">
      <h1 className="text-lg font-semibold text-ink">Queues</h1>
      <p className="mt-1 text-sm text-ink-muted">Configure concurrency, pause processing, and inspect throughput.</p>

      {isLoading ? (
        <div className="mt-6 text-sm text-ink-muted">Loading queues…</div>
      ) : !data?.content.length ? (
        <div className="mt-6 rounded-lg border border-dashed border-border p-8 text-center text-sm text-ink-muted">
          No queues yet. Create one from a project to start scheduling jobs.
        </div>
      ) : (
        <table className="mt-6 w-full text-sm">
          <thead>
            <tr className="border-b border-border text-left text-xs text-ink-muted">
              <th className="pb-2 font-normal">Name</th>
              <th className="pb-2 font-normal">Max concurrency</th>
              <th className="pb-2 font-normal">Priority</th>
              <th className="pb-2 font-normal">Status</th>
              <th className="pb-2 font-normal"></th>
            </tr>
          </thead>
          <tbody>
            {data.content.map((q) => (
              <tr key={q.id} className="border-b border-border/50">
                <td className="py-3">
                  <Link to={`/queues/${q.id}`} className="font-mono text-link hover:text-link-hover">
                    {q.name}
                  </Link>
                </td>
                <td className="py-3 font-mono text-ink-muted">{q.maxConcurrency}</td>
                <td className="py-3 font-mono text-ink-muted">{q.priority}</td>
                <td className="py-3">
                  {!q.isEnabled ? (
                    <span className="text-status-deadletter">disabled</span>
                  ) : q.isPaused ? (
                    <span className="text-status-claimed">paused</span>
                  ) : (
                    <span className="text-status-completed">active</span>
                  )}
                </td>
                <td className="py-3 text-right space-x-3">
                  <button
                    onClick={() => setConfiguring(q)}
                    className="text-xs text-link hover:text-link-hover"
                  >
                    Configure
                  </button>
                  <button
                    onClick={() => setPaused.mutate({ queueId: q.id, paused: !q.isPaused })}
                    className="text-xs text-link hover:text-link-hover"
                  >
                    {q.isPaused ? 'Resume' : 'Pause'}
                  </button>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      )}

      {configuring && (
        <QueueConfigModal
          orgId={ACTIVE_ORG_ID}
          projectId={ACTIVE_PROJECT_ID}
          queue={configuring}
          onClose={() => setConfiguring(null)}
        />
      )}
    </div>
  );
}
