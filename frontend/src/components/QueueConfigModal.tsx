import { useState } from 'react';
import type { Queue } from '@/types';
import { useUpdateQueueConfig } from '@/features/queues/useUpdateQueueConfig';

export function QueueConfigModal({
  orgId,
  projectId,
  queue,
  onClose,
}: {
  orgId: number;
  projectId: number;
  queue: Queue;
  onClose: () => void;
}) {
  const [maxConcurrency, setMaxConcurrency] = useState(queue.maxConcurrency);
  const [rateLimitPerSec, setRateLimitPerSec] = useState<number | ''>(queue.rateLimitPerSec ?? '');
  const [priority, setPriority] = useState(queue.priority);
  const update = useUpdateQueueConfig(orgId, projectId, queue.id);

  function handleSave() {
    update.mutate(
      {
        maxConcurrency,
        rateLimitPerSec: rateLimitPerSec === '' ? null : Number(rateLimitPerSec),
        defaultRetryPolicyId: queue.defaultRetryPolicyId,
        priority,
        version: queue.version, // the optimistic-lock token the backend requires
      },
      { onSuccess: onClose }
    );
  }

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/50">
      <div className="w-full max-w-md rounded-lg border border-border bg-bg-surface p-6">
        <h2 className="text-sm font-semibold text-ink">Configure "{queue.name}"</h2>

        <div className="mt-4 space-y-4">
          <div>
            <label className="block text-xs text-ink-muted mb-1">Max concurrency</label>
            <input
              type="number"
              min={1}
              value={maxConcurrency}
              onChange={(e) => setMaxConcurrency(Number(e.target.value))}
              className="w-full rounded-md border border-border bg-bg px-3 py-2 text-sm text-ink font-mono outline-none focus:border-link"
            />
          </div>

          <div>
            <label className="block text-xs text-ink-muted mb-1">Rate limit (jobs/sec, blank = unlimited)</label>
            <input
              type="number"
              min={1}
              value={rateLimitPerSec}
              onChange={(e) => setRateLimitPerSec(e.target.value === '' ? '' : Number(e.target.value))}
              className="w-full rounded-md border border-border bg-bg px-3 py-2 text-sm text-ink font-mono outline-none focus:border-link"
              placeholder="unlimited"
            />
          </div>

          <div>
            <label className="block text-xs text-ink-muted mb-1">Priority (higher served first)</label>
            <input
              type="number"
              value={priority}
              onChange={(e) => setPriority(Number(e.target.value))}
              className="w-full rounded-md border border-border bg-bg px-3 py-2 text-sm text-ink font-mono outline-none focus:border-link"
            />
          </div>
        </div>

        {update.isError && (
          <div className="mt-4 rounded-md border border-status-failed/30 bg-status-failed/10 px-3 py-2 text-xs text-status-failed">
            {(update.error as any)?.response?.status === 409
              ? 'Someone else changed this queue\'s config in the meantime. Close this dialog and reopen it to see the latest values.'
              : 'Failed to save changes.'}
          </div>
        )}

        <div className="mt-6 flex justify-end gap-2">
          <button onClick={onClose} className="rounded-md px-3 py-2 text-sm text-ink-muted hover:text-ink">
            Cancel
          </button>
          <button
            onClick={handleSave}
            disabled={update.isPending}
            className="rounded-md bg-accent px-3 py-2 text-sm font-medium text-bg hover:bg-accent-dim disabled:opacity-50"
          >
            {update.isPending ? 'Saving…' : 'Save'}
          </button>
        </div>
      </div>
    </div>
  );
}
