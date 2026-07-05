export function MetricCard({ label, value, accent }: { label: string; value: string | number; accent?: boolean }) {
  return (
    <div className="rounded-lg border border-border bg-bg-surface p-4">
      <div className="text-xs text-ink-muted">{label}</div>
      <div className={`mt-1 font-mono text-2xl font-semibold ${accent ? 'text-accent' : 'text-ink'}`}>
        {value}
      </div>
    </div>
  );
}
