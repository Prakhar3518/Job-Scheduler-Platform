import { useState } from 'react';
import {
  LineChart, Line, AreaChart, Area, XAxis, YAxis, CartesianGrid, Tooltip, ResponsiveContainer,
} from 'recharts';
import { useQueues } from '@/features/queues/useQueues';
import { useQueueMetrics } from '@/features/queues/useMetrics';
import { ACTIVE_ORG_ID, ACTIVE_PROJECT_ID } from '@/components/AppShell';

const CHART_COLORS = {
  throughput: '#F5A623',
  success: '#34D399',
  failure: '#F87171',
  retry: '#FB923C',
  duration: '#5B7CFA',
};

function formatTime(iso: string) {
  return new Date(iso).toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' });
}

export function MetricsPage() {
  const queuesQuery = useQueues(ACTIVE_ORG_ID, ACTIVE_PROJECT_ID);
  const [selectedQueueId, setSelectedQueueId] = useState<number | null>(null);

  const activeQueueId = selectedQueueId ?? queuesQuery.data?.content[0]?.id ?? 0;
  const metricsQuery = useQueueMetrics(ACTIVE_ORG_ID, ACTIVE_PROJECT_ID, activeQueueId);

  const chartData = (metricsQuery.data ?? []).map((m) => ({
    time: formatTime(m.bucketStart),
    jobsPerSecond: Number(m.jobsPerSecond.toFixed(2)),
    successRate: Number((m.successRate * 100).toFixed(1)),
    failureRate: Number((m.failureRate * 100).toFixed(1)),
    retryRate: Number((m.retryRate * 100).toFixed(1)),
    avgDurationMs: m.avgDurationMs ?? 0,
  }));

  return (
    <div className="p-8">
      <div className="flex items-center justify-between">
        <div>
          <h1 className="text-lg font-semibold text-ink">Metrics</h1>
          <p className="mt-1 text-sm text-ink-muted">Per-minute rollups: throughput, duration, and success/failure/retry rate.</p>
        </div>
        <select
          value={activeQueueId}
          onChange={(e) => setSelectedQueueId(Number(e.target.value))}
          className="rounded-md border border-border bg-bg-surface px-2 py-1 text-xs text-ink"
        >
          {queuesQuery.data?.content.map((q) => (
            <option key={q.id} value={q.id}>{q.name}</option>
          ))}
        </select>
      </div>

      {!chartData.length ? (
        <div className="mt-6 rounded-lg border border-dashed border-border p-8 text-center text-sm text-ink-muted">
          No metrics yet for this queue. Rollups are computed once per minute as jobs execute
          (see MetricsAggregationService) — this fills in once there's execution activity.
        </div>
      ) : (
        <div className="mt-6 grid grid-cols-2 gap-6">
          <ChartCard title="Throughput (jobs/sec)">
            <ResponsiveContainer width="100%" height={220}>
              <AreaChart data={chartData}>
                <CartesianGrid strokeDasharray="3 3" stroke="#232838" />
                <XAxis dataKey="time" stroke="#8B93A7" fontSize={11} />
                <YAxis stroke="#8B93A7" fontSize={11} />
                <Tooltip contentStyle={{ background: '#131720', border: '1px solid #232838', fontSize: 12 }} />
                <Area type="monotone" dataKey="jobsPerSecond" stroke={CHART_COLORS.throughput} fill={CHART_COLORS.throughput} fillOpacity={0.15} />
              </AreaChart>
            </ResponsiveContainer>
          </ChartCard>

          <ChartCard title="Average execution duration (ms)">
            <ResponsiveContainer width="100%" height={220}>
              <LineChart data={chartData}>
                <CartesianGrid strokeDasharray="3 3" stroke="#232838" />
                <XAxis dataKey="time" stroke="#8B93A7" fontSize={11} />
                <YAxis stroke="#8B93A7" fontSize={11} />
                <Tooltip contentStyle={{ background: '#131720', border: '1px solid #232838', fontSize: 12 }} />
                <Line type="monotone" dataKey="avgDurationMs" stroke={CHART_COLORS.duration} strokeWidth={2} dot={false} />
              </LineChart>
            </ResponsiveContainer>
          </ChartCard>

          <ChartCard title="Success / failure / retry rate (%)" span2>
            <ResponsiveContainer width="100%" height={240}>
              <LineChart data={chartData}>
                <CartesianGrid strokeDasharray="3 3" stroke="#232838" />
                <XAxis dataKey="time" stroke="#8B93A7" fontSize={11} />
                <YAxis stroke="#8B93A7" fontSize={11} />
                <Tooltip contentStyle={{ background: '#131720', border: '1px solid #232838', fontSize: 12 }} />
                <Line type="monotone" dataKey="successRate" stroke={CHART_COLORS.success} strokeWidth={2} dot={false} name="Success %" />
                <Line type="monotone" dataKey="failureRate" stroke={CHART_COLORS.failure} strokeWidth={2} dot={false} name="Failure %" />
                <Line type="monotone" dataKey="retryRate" stroke={CHART_COLORS.retry} strokeWidth={2} dot={false} name="Retry %" />
              </LineChart>
            </ResponsiveContainer>
          </ChartCard>
        </div>
      )}
    </div>
  );
}

function ChartCard({ title, children, span2 }: { title: string; children: React.ReactNode; span2?: boolean }) {
  return (
    <div className={`rounded-lg border border-border bg-bg-surface p-4 ${span2 ? 'col-span-2' : ''}`}>
      <div className="mb-2 text-xs text-ink-muted">{title}</div>
      {children}
    </div>
  );
}
