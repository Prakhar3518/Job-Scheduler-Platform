import clsx from 'clsx';
import type { JobStatus } from '@/types';

// Mirrors the linear "happy path" from JobStatus.java's transition map:
// QUEUED -> CLAIMED -> RUNNING -> COMPLETED. Off-path terminal states
// (FAILED/RETRY/DEAD_LETTER/CANCELLED/SCHEDULED) render as a distinct
// single dot rather than trying to force them onto the same track, since
// forcing every status onto one line would misrepresent branches that
// aren't actually sequential.
const HAPPY_PATH: JobStatus[] = ['QUEUED', 'CLAIMED', 'RUNNING', 'COMPLETED'];

const STATUS_COLOR: Record<JobStatus, string> = {
  QUEUED: 'bg-status-queued',
  SCHEDULED: 'bg-status-scheduled',
  CLAIMED: 'bg-status-claimed',
  RUNNING: 'bg-status-running',
  COMPLETED: 'bg-status-completed',
  FAILED: 'bg-status-failed',
  RETRY: 'bg-status-retry',
  DEAD_LETTER: 'bg-status-deadletter',
  CANCELLED: 'bg-status-cancelled',
};

const STATUS_LABEL: Record<JobStatus, string> = {
  QUEUED: 'Queued',
  SCHEDULED: 'Scheduled',
  CLAIMED: 'Claimed',
  RUNNING: 'Running',
  COMPLETED: 'Completed',
  FAILED: 'Failed',
  RETRY: 'Retrying',
  DEAD_LETTER: 'Dead letter',
  CANCELLED: 'Cancelled',
};

export function StatusTrack({ status }: { status: JobStatus }) {
  const happyPathIndex = HAPPY_PATH.indexOf(status);
  const isOnHappyPath = happyPathIndex !== -1;

  return (
    <div className="inline-flex items-center gap-2 font-mono text-xs">
      {isOnHappyPath ? (
        <div className="flex items-center gap-0.5" aria-hidden="true">
          {HAPPY_PATH.map((step, i) => (
            <div
              key={step}
              className={clsx(
                'h-1.5 w-4 rounded-full transition-colors',
                i <= happyPathIndex ? STATUS_COLOR[status] : 'bg-border'
              )}
            />
          ))}
        </div>
      ) : (
        <span className={clsx('h-2 w-2 rounded-full', STATUS_COLOR[status])} aria-hidden="true" />
      )}
      <span className="text-ink-muted">{STATUS_LABEL[status]}</span>
    </div>
  );
}
