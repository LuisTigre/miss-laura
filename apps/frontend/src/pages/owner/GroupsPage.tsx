import { useState } from 'react';
import { duplicateGroup, listCalendars, listGroups, listLinks } from '../../api/owner';
import type { Group } from '../../api/types';
import GroupLinkButton from '../../components/owner/GroupLinkButton';
import GroupSheet from '../../components/owner/GroupSheet';
import EmptyState from '../../components/ui/EmptyState';
import ErrorNotice from '../../components/ui/ErrorNotice';
import Spinner from '../../components/ui/Spinner';
import { useHeaderAction } from '../../contexts/HeaderActionsContext';
import { useAsync } from '../../hooks/useAsync';
import { errorMessage } from '../../lib/errors';
import { SELECTION_LABEL } from '../../lib/rules';
import { getBusinessRules } from '../../lib/businessRules';

export default function GroupsPage() {
  const groups = useAsync(listGroups, 'owner-groups');
  const calendars = useAsync(listCalendars, 'owner-calendars');
  const business = useAsync(getBusinessRules, 'business-rules');
  // Working links of each group, for the quick copy button. Personal links belong to one client and stay out.
  const links = useAsync(() => listLinks({}), 'owner-links-quick');
  const linksOf = (groupId: string) => (links.data ?? []).filter((l) => l.groupId === groupId && l.clientId === null && l.status === 'ACTIVE');
  const [editing, setEditing] = useState<Group | 'new' | null>(null);
  const [error, setError] = useState<string | null>(null);

  useHeaderAction('New group', () => setEditing('new'));

  const calendarName = (id: string) => calendars.data?.find((c) => c.id === id)?.name ?? '';

  const duplicate = async (group: Group) => {
    setError(null);
    try {
      await duplicateGroup(group.id);
      groups.reload();
    } catch (err) {
      setError(errorMessage(err));
    }
  };

  return (
    <div className="mx-auto w-full max-w-3xl pb-6">
      <p className="px-4 pb-1 pt-4 text-[13px] text-text-dimmed">
        A group is a set of clients with its own services, prices, times and booking links. Clients never see the group, only the link.
      </p>
      {groups.error && <ErrorNotice message={groups.error} onRetry={groups.reload} />}
      {error && <ErrorNotice message={error} />}
      {groups.loading && !groups.data && <Spinner />}
      {groups.data && groups.data.length === 0 && (
        <EmptyState icon="diversity_3" title="No groups yet">
          Add a group with the + at the top, then give it services, times and a link.
        </EmptyState>
      )}
      <ul className="mt-2 border-t border-hud-border">
        {(groups.data ?? []).map((group) => (
          <li key={group.id} className="flex items-center gap-1 border-b border-hud-border pl-4 pr-2">
            <button type="button" onClick={() => setEditing(group)} className="flex min-w-0 flex-1 items-center gap-3 py-3 text-left">
              <span className="h-10 w-1.5 shrink-0 rounded-full" style={{ backgroundColor: group.color }} aria-hidden />
              <span className={`min-w-0 flex-1 ${group.active ? '' : 'opacity-55'}`}>
                <span className="block truncate text-[15px] font-semibold">{group.name}</span>
                <span className="block truncate text-[12px] text-text-dimmed">
                  {calendarName(group.calendarId) || 'Calendar'} · {group.services.length} {group.services.length === 1 ? 'service' : 'services'} ·{' '}
                  {SELECTION_LABEL[group.rules.serviceSelection ?? group.inherited.serviceSelection]}
                  {!group.active && ' · Paused'}
                </span>
              </span>
            </button>
            <GroupLinkButton groupName={group.name} links={linksOf(group.id)} />
            <button
              type="button"
              aria-label={`Duplicate ${group.name}`}
              title="Duplicate group"
              onClick={() => duplicate(group)}
              className="flex h-9 w-9 shrink-0 items-center justify-center rounded-full text-text-dimmed hover:bg-hover hover:text-text-main"
            >
              <span className="material-symbols-outlined text-[20px]">library_add</span>
            </button>
          </li>
        ))}
      </ul>

      {editing && business.data && (
        <GroupSheet
          group={editing === 'new' ? undefined : editing}
          businessRules={business.data}
          onClose={() => setEditing(null)}
          onSaved={() => {
            setEditing(null);
            groups.reload();
            links.reload();
          }}
        />
      )}
    </div>
  );
}
