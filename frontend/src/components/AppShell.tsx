import { NavLink, Outlet } from 'react-router-dom';
import clsx from 'clsx';
import { getCurrentUser, useLogout } from '@/features/auth/useAuth';
import { useJobEvents } from '@/hooks/useJobEvents';

const NAV_ITEMS = [
  { to: '/', label: 'Dashboard', end: true },
  { to: '/projects', label: 'Projects' },
  { to: '/queues', label: 'Queues' },
  { to: '/workers', label: 'Workers' },
  { to: '/dlq', label: 'Dead Letter Queue' },
  { to: '/metrics', label: 'Metrics' },
];

// Hardcoded for this reference build — a real deployment would derive these
// from the URL (e.g. /o/:orgId/p/:projectId/*) via React Router params and
// a project switcher in the topbar. Kept simple here since the backend
// contract (org/project scoping) is the part worth demonstrating in depth;
// a full multi-tenant project-switcher UI is a straightforward but lower-
// value addition on top of it.
export const ACTIVE_ORG_ID = 1;
export const ACTIVE_PROJECT_ID = 1;

export function AppShell() {
  const user = getCurrentUser();
  const logout = useLogout();
  useJobEvents(ACTIVE_PROJECT_ID);

  return (
    <div className="flex h-screen">
      <aside className="w-56 shrink-0 border-r border-border bg-bg-surface p-4 flex flex-col">
        <div className="mb-8 px-2">
          <div className="font-mono text-sm font-semibold tracking-tight text-ink">job-scheduler</div>
          <div className="font-mono text-[10px] text-ink-faint">console v1.0</div>
        </div>

        <nav className="flex-1 space-y-1">
          {NAV_ITEMS.map((item) => (
            <NavLink
              key={item.to}
              to={item.to}
              end={item.end}
              className={({ isActive }) =>
                clsx(
                  'block rounded-md px-3 py-2 text-sm transition-colors',
                  isActive
                    ? 'bg-bg-raised text-ink font-medium'
                    : 'text-ink-muted hover:bg-bg-raised hover:text-ink'
                )
              }
            >
              {item.label}
            </NavLink>
          ))}
        </nav>

        <div className="border-t border-border pt-3 px-2">
          <div className="text-xs text-ink-muted truncate">{user?.email}</div>
          <button
            onClick={() => logout.mutate()}
            className="mt-2 text-xs text-link hover:text-link-hover"
          >
            Sign out
          </button>
        </div>
      </aside>

      <main className="flex-1 overflow-y-auto bg-bg">
        <Outlet />
      </main>
    </div>
  );
}
