import { useState } from 'react';
import { listServices, listStaff } from '../../api/owner';
import type { StaffMember } from '../../api/types';
import { useAsync } from '../../hooks/useAsync';
import { hoursSummary } from '../../lib/staff';
import Button from '../ui/Button';
import EmptyState from '../ui/EmptyState';
import ErrorNotice from '../ui/ErrorNotice';
import Spinner from '../ui/Spinner';
import StaffSheet from './StaffSheet';

/** Settings > Team: the staff members. With none, the business works as one person, one client at a time. */
export default function TeamPanel() {
  const staff = useAsync(listStaff, 'owner-staff');
  const services = useAsync(async () => (await listServices()).filter((s) => s.active), 'services-active');
  const [editing, setEditing] = useState<StaffMember | 'new' | null>(null);
  const list = staff.data ?? [];
  const serviceName = new Map((services.data ?? []).map((s) => [s.id, s.name]));

  const servicesText = (m: StaffMember) =>
    m.allServices ? 'Every service' : m.serviceIds.map((id) => serviceName.get(id)).filter(Boolean).join(', ') || 'No services';

  return (
    <div className="mx-auto w-full max-w-2xl px-4 py-4 pb-8">
      <div className="mb-3 flex items-start justify-between gap-3">
        <p className="text-[13px] text-text-dimmed">
          With a team, you can take one client per free staff member at the same time. Each group or link decides whether the client picks who, or
          someone is assigned.
        </p>
        <Button small className="shrink-0" onClick={() => setEditing('new')}>
          <span className="material-symbols-outlined text-[18px]">add</span>
          Add
        </Button>
      </div>
      {staff.error && <ErrorNotice message={staff.error} onRetry={staff.reload} />}
      {staff.loading && !staff.data && <Spinner />}
      {staff.data && list.length === 0 && (
        <EmptyState icon="groups" title="Just you for now">
          Add staff members to take several clients at the same time.
        </EmptyState>
      )}
      <ul className="space-y-2">
        {list.map((m) => (
          <li key={m.id}>
            <button type="button" onClick={() => setEditing(m)} className="w-full rounded-2xl border border-hud-border bg-card-bg p-3.5 text-left hover:border-brand/60">
              <span className="flex items-center justify-between gap-2">
                <span className="flex min-w-0 items-center gap-2">
                  <span className="h-3 w-3 shrink-0 rounded-full" style={{ backgroundColor: m.color }} />
                  <span className="truncate text-[15px] font-semibold">{m.name}</span>
                </span>
                {!m.active && <span className="shrink-0 rounded-full bg-hover px-2 py-0.5 text-[11px] font-bold text-text-dimmed">Turned off</span>}
              </span>
              <span className="mt-0.5 block truncate text-[12px] text-text-dimmed">{servicesText(m)}</span>
              <span className="mt-0.5 block truncate text-[12px] text-text-dimmed">{hoursSummary(m.hours)}</span>
            </button>
          </li>
        ))}
      </ul>
      {editing && services.data && (
        <StaffSheet
          key={editing === 'new' ? 'new' : editing.id}
          staff={editing === 'new' ? undefined : editing}
          nextSortOrder={list.length === 0 ? 0 : Math.max(...list.map((m) => m.sortOrder)) + 1}
          services={services.data}
          onClose={() => setEditing(null)}
          onSaved={() => {
            setEditing(null);
            staff.reload();
          }}
        />
      )}
    </div>
  );
}
