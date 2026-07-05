import { useState } from 'react';
import { useParams } from 'react-router-dom';
import clsx from 'clsx';
import {
  useJobTransitions,
  useJobRetryHistory,
  useJobExecutionLogs,
} from '@/features/jobs/useJobHistory';
import { ACTIVE_ORG_ID, ACTIVE_PROJECT_ID } from '@/components/AppShell';

type Tab = 'transitions' | 'retries' | 'logs';

export function JobDetailPage() {
  const { queueId, jobId } = useParams();
  const qId = Number(queueId);
  const jId = Number(jobId);
  const [tab, setTab] = useState<Tab>('transitions');

  return (
    <div className="p-8">
      <h1 className="text-lg font-semibold text-ink">Job #{jId}</h1>
      <p className="mt-1 text-sm text-ink-muted">Full audit trail: state changes, retry attempts, and execution logs.</p>

      <div className="mt-6 flex gap-1 border-b border-border">
        {([
          ['transitions', 'State Transitions'],
          ['retries', 'Retry History'],
          ['logs', 'Execution Logs'],
        ] as [Tab, string][]).map(([t, label]) => (
          <button
            key={t}
            onClick={() => setTab(t)}
            className={clsx(
              'px-3 py-2 text-sm border-b-2 -mb-px transition-colors',
              tab === t ? 'border-accent text-ink' : 'border-transparent text-ink-muted hover:text-ink'
            )}
          >
            {label}
          </button>
        ))}
      </div>

      {tab === 'transitions' && <TransitionsPanel queueId={qId} jobId={jId} />}
      {tab === 'retries' && <RetryHistoryPanel queueId={qId} jobId={jId} />}
      {tab === 'logs' && <ExecutionLogsPanel queueId={qId} jobId={jId} />}
    </div>
  );
}

function TransitionsPanel({ queueId, jobId }: { queueId: number; jobId: number }) {
  const { data } = useJobTransitions(ACTIVE_ORG_ID, ACTIVE_PROJECT_ID, queueId, jobId);

  return (
    <div className="mt-4 space-y-2">
      {data?.content.map((t) => (
        <div key={t.id} className="flex items-center gap-3 rounded-md border border-border bg-bg-surface px-4 py-2 text-sm">
          <span className="font-mono text-xs text-ink-muted w-40 shrink-0">
            {new Date(t.transitionedAt).toLocaleString()}
          </span>
          <span className="font-mono text-ink-muted">{t.fromStatus ?? '(created)'}</span>
          <span className="text-ink-faint">→</span>
          <span className="font-mono text-ink">{t.toStatus}</span>
          {t.reason && <span className="text-xs text-ink-muted truncate">— {t.reason}</span>}
        </div>
      ))}
      {!data?.content.length && <div className="text-sm text-ink-muted">No transitions recorded yet.</div>}
    </div>
  );
}

function RetryHistoryPanel({ queueId, jobId }: { queueId: number; jobId: number }) {
  const { data } = useJobRetryHistory(ACTIVE_ORG_ID, ACTIVE_PROJECT_ID, queueId, jobId);

  if (!data?.content.length) {
    return <div className="mt-6 text-sm text-ink-muted">This job has never been retried.</div>;
  }

  return (
    <table className="mt-4 w-full text-sm">
      <thead>
        <tr className="border-b border-border text-left text-xs text-ink-muted">
          <th className="pb-2 font-normal">Attempt</th>
          <th className="pb-2 font-normal">Failure reason</th>
          <th className="pb-2 font-normal">Delay applied</th>
          <th className="pb-2 font-normal">Retried at</th>
        </tr>
      </thead>
      <tbody>
        {data.content.map((r) => (
          <tr key={r.id} className="border-b border-border/50">
            <td className="py-3 font-mono text-ink">#{r.attemptNumber}</td>
            <td className="py-3 max-w-md truncate text-status-failed" title={r.failureReason ?? ''}>
              {r.failureReason}
            </td>
            <td className="py-3 font-mono text-ink-muted">{r.delayAppliedSeconds}s</td>
            <td className="py-3 font-mono text-ink-muted text-xs">{new Date(r.retriedAt).toLocaleString()}</td>
          </tr>
        ))}
      </tbody>
    </table>
  );
}

function ExecutionLogsPanel({ queueId, jobId }: { queueId: number; jobId: number }) {
  const { data } = useJobExecutionLogs(ACTIVE_ORG_ID, ACTIVE_PROJECT_ID, queueId, jobId);
  const [expanded, setExpanded] = useState<number | null>(null);

  if (!data?.content.length) {
    return <div className="mt-6 text-sm text-ink-muted">No execution attempts logged yet.</div>;
  }

  return (
    <div className="mt-4 space-y-2">
      {data.content.map((log) => (
        <div key={log.id} className="rounded-md border border-border bg-bg-surface p-3 text-sm">
          <div className="flex items-center justify-between">
            <div className="flex items-center gap-3">
              <span
                className={clsx(
                  'font-mono text-xs px-2 py-0.5 rounded-full',
                  log.status === 'SUCCESS' && 'bg-status-completed/20 text-status-completed',
                  log.status === 'FAILURE' && 'bg-status-failed/20 text-status-failed',
                  log.status === 'TIMEOUT' && 'bg-status-retry/20 text-status-retry'
                )}
              >
                {log.status}
              </span>
              <span className="font-mono text-xs text-ink-muted">attempt #{log.attemptNumber}</span>
              <span className="font-mono text-xs text-ink-muted">{log.durationMs}ms</span>
            </div>
            <span className="font-mono text-xs text-ink-muted">{new Date(log.startedAt).toLocaleString()}</span>
          </div>

          {log.errorMessage && (
            <div className="mt-2 text-xs text-status-failed">{log.errorMessage}</div>
          )}

          {log.stackTrace && (
            <button
              onClick={() => setExpanded(expanded === log.id ? null : log.id)}
              className="mt-1 text-xs text-link hover:text-link-hover"
            >
              {expanded === log.id ? 'Hide stack trace' : 'Show stack trace'}
            </button>
          )}
          {expanded === log.id && log.stackTrace && (
            <pre className="mt-2 max-h-64 overflow-auto rounded-md bg-bg p-3 font-mono text-xs text-ink-muted whitespace-pre-wrap">
              {log.stackTrace}
            </pre>
          )}
        </div>
      ))}
    </div>
  );
}
