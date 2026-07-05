import { useState, type FormEvent } from 'react';
import { useLogin } from '@/features/auth/useAuth';

export function LoginPage() {
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const login = useLogin();

  function handleSubmit(e: FormEvent) {
    e.preventDefault();
    login.mutate({ email, password });
  }

  return (
    <div className="flex h-screen items-center justify-center bg-bg">
      <div className="w-full max-w-sm rounded-lg border border-border bg-bg-surface p-8">
        <div className="mb-6">
          <div className="font-mono text-sm font-semibold text-ink">job-scheduler</div>
          <div className="mt-1 text-xs text-ink-muted">Sign in to your console</div>
        </div>

        <form onSubmit={handleSubmit} className="space-y-4">
          <div>
            <label className="block text-xs text-ink-muted mb-1" htmlFor="email">Email</label>
            <input
              id="email"
              type="email"
              required
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              className="w-full rounded-md border border-border bg-bg px-3 py-2 text-sm text-ink outline-none focus:border-link"
            />
          </div>
          <div>
            <label className="block text-xs text-ink-muted mb-1" htmlFor="password">Password</label>
            <input
              id="password"
              type="password"
              required
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              className="w-full rounded-md border border-border bg-bg px-3 py-2 text-sm text-ink outline-none focus:border-link"
            />
          </div>

          {login.isError && (
            <div className="rounded-md border border-status-failed/30 bg-status-failed/10 px-3 py-2 text-xs text-status-failed">
              Email or password is incorrect.
            </div>
          )}

          <button
            type="submit"
            disabled={login.isPending}
            className="w-full rounded-md bg-accent px-3 py-2 text-sm font-medium text-bg hover:bg-accent-dim disabled:opacity-50"
          >
            {login.isPending ? 'Signing in…' : 'Sign in'}
          </button>
        </form>
      </div>
    </div>
  );
}
