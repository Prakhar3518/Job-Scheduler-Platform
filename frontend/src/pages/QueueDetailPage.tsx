import { useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import clsx from 'clsx';
import { useJobs, useCancelJob } from '@/features/jobs/useJobs';
import { useDeadLetterEntries, useRetryDlqEntry, useDeleteDlqEntry } from '@/features/dlq/useDlq';
import { useQueueStats } from '@/features/queues/useQueues';
import { StatusTrack } from '@/components/StatusTrack';
import { MetricCard } from '@/components/MetricCard';
import { ACTIVE_ORG_ID, ACTIVE_PROJECT_ID } from '@/components/AppShell';
import type { JobStatus } from '@/types';

type Tab = 'jobs' | 'dlq';

export function QueueDetailPage() {
  const { queueId } = useParams();
  const id = Number(queueId);
  const [tab, setTab] = useState<Tab>('jobs');

  const stats = useQueueStats(ACTIVE_ORG_ID, ACTIVE_PROJECT_ID, id);

  return (
    <div className="p-8">
      <h1 className="text-lg font-semibold text-ink">Queue #{id}</h1>

      {stats.data && (
        <div className="mt-4 grid grid-cols-6 gap-3">
          <MetricCard label="Pending" value={stats.data.pending} />
          <MetricCard label="Running" value={stats.data.running} accent />
          <MetricCard label="Failed" value={stats.data.failed} />
          <MetricCard label="Completed" value={stats.data.completed} />
          <MetricCard label="Dead letter" value={stats.data.deadLettered} />
          <MetricCard label="Cancelled" value={stats.data.cancelled} />
        </div>
      )}

      <div className="mt-6 flex gap-1 border-b border-border">
        {(['jobs', 'dlq'] as Tab[]).map((t) => (
          <button
            key={t}
            onClick={() => setTab(t)}
            className={clsx(
              'px-3 py-2 text-sm border-b-2 -mb-px transition-colors',
              tab === t ? 'border-accent text-ink' : 'border-transparent text-ink-muted hover:text-ink'
            )}
          >
            {t === 'jobs' ? 'Job Explorer' : 'Dead Letter Queue'}
          </button>
        ))}
      </div>

      {tab === 'jobs' ? <JobExplorer queueId={id} /> : <DlqPanel queueId={id} />}
    </div>
  );
}

function JobExplorer({ queueId }: { queueId: number }) {
  const [status, setStatus] = useState<JobStatus | undefined>(undefined);
  const jobsQuery = useJobs(ACTIVE_ORG_ID, ACTIVE_PROJECT_ID, queueId, { status, size: 20 });
  const cancelJob = useCancelJob(ACTIVE_ORG_ID, ACTIVE_PROJECT_ID, queueId);

  return (
    <div className="mt-4">
      <select
        value={status ?? ''}
        onChange={(e) => setStatus((e.target.value || undefined) as JobStatus | undefined)}
        className="rounded-md border border-border bg-bg-surface px-2 py-1 text-xs text-ink"
      >
        <option value="">All statuses</option>
        {['QUEUED', 'RUNNING', 'COMPLETED', 'FAILED', 'DEAD_LETTER', 'CANCELLED'].map((s) => (
          <option key={s} value={s}>{s}</option>
        ))}
      </select>

      <table className="mt-4 w-full text-sm">
        <thead>
          <tr className="border-b border-border text-left text-xs text-ink-muted">
            <th className="pb-2 font-normal">ID</th>
            <th className="pb-2 font-normal">Type</th>
            <th className="pb-2 font-normal">Status</th>
            <th className="pb-2 font-normal">Attempts</th>
            <th className="pb-2 font-normal">Created</th>
            <th className="pb-2 font-normal"></th>
          </tr>
        </thead>
        <tbody>
          {jobsQuery.data?.content.map((job) => (
            <tr key={job.id} className="border-b border-border/50">
              <td className="py-3 font-mono text-ink-muted">
                <Link to={`/queues/${queueId}/jobs/${job.id}`} className="text-link hover:text-link-hover">
                  #{job.id}
                </Link>
              </td>
              <td className="py-3 font-mono text-ink">{job.jobType}</td>
              <td className="py-3"><StatusTrack status={job.status} /></td>
              <td className="py-3 font-mono text-ink-muted">{job.retryCount}/{job.maxRetries}</td>
              <td className="py-3 font-mono text-ink-muted text-xs">{new Date(job.createdAt).toLocaleString()}</td>
              <td className="py-3 text-right">
                {(job.status === 'QUEUED' || job.status === 'SCHEDULED') && (
                  <button
                    onClick={() => cancelJob.mutate(job.id)}
                    className="text-xs text-status-failed hover:opacity-80"
                  >
                    Cancel
                  </button>
                )}
              </td>
            </tr>
          ))}
        </tbody>
      </table>

      {!jobsQuery.data?.content.length && !jobsQuery.isLoading && (
        <div className="mt-6 rounded-lg border border-dashed border-border p-8 text-center text-sm text-ink-muted">
          No jobs match this filter.
        </div>
      )}
    </div>
  );
}

function DlqPanel({ queueId }: { queueId: number }) {
  const dlqQuery = useDeadLetterEntries(ACTIVE_ORG_ID, ACTIVE_PROJECT_ID, queueId);
  const retry = useRetryDlqEntry(ACTIVE_ORG_ID, ACTIVE_PROJECT_ID, queueId);
  const del = useDeleteDlqEntry(ACTIVE_ORG_ID, ACTIVE_PROJECT_ID, queueId);

  if (!dlqQuery.data?.content.length) {
    return (
      <div className="mt-6 rounded-lg border border-dashed border-border p-8 text-center text-sm text-ink-muted">
        Nothing in the dead letter queue. Jobs land here after exhausting all retries.
      </div>
    );
  }

  return (
    <table className="mt-4 w-full text-sm">
      <thead>
        <tr className="border-b border-border text-left text-xs text-ink-muted">
          <th className="pb-2 font-normal">Job</th>
          <th className="pb-2 font-normal">Error</th>
          <th className="pb-2 font-normal">Attempts</th>
          <th className="pb-2 font-normal">Moved at</th>
          <th className="pb-2 font-normal"></th>
        </tr>
      </thead>
      <tbody>
        {dlqQuery.data.content.map((entry) => (
          <tr key={entry.id} className="border-b border-border/50 align-top">
            <td className="py-3 font-mono text-ink">#{entry.jobId} <span className="text-ink-muted">({entry.jobType})</span></td>
            <td className="py-3 max-w-xs truncate text-status-failed" title={entry.finalError ?? ''}>
              {entry.finalError}
            </td>
            <td className="py-3 font-mono text-ink-muted">{entry.totalAttempts}</td>
            <td className="py-3 font-mono text-ink-muted text-xs">{new Date(entry.movedAt).toLocaleString()}</td>
            <td className="py-3 text-right space-x-3">
              <button onClick={() => retry.mutate(entry.id)} className="text-xs text-link hover:text-link-hover">
                Retry
              </button>
              <button onClick={() => del.mutate(entry.id)} className="text-xs text-status-failed hover:opacity-80">
                Dismiss
              </button>
            </td>
          </tr>
        ))}
      </tbody>
    </table>
  );
}
