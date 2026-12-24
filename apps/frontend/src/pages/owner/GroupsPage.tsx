import { useState } from 'react';
import { duplicateGroup, listGroups, listLinks } from '../../api/owner';
import type { Group } from '../../api/types';
import GroupMenu from '../../components/owner/GroupMenu';
import GroupSheet from '../../components/owner/GroupSheet';
import CopyButton from '../../components/ui/CopyButton';
import { linkUrl } from '../../lib/links';
import EmptyState from '../../components/ui/EmptyState';
import ErrorNotice from '../../components/ui/ErrorNotice';
import Spinner from '../../components/ui/Spinner';
import { useHeaderAction } from '../../contexts/HeaderActionsContext';
import { useAsync } from '../../hooks/useAsync';
import { errorMessage } from '../../lib/errors';
import { SELECTION_LABEL } from '../../lib/rules';
import { getBusinessRules } from '../../lib/businessRules';
import { t } from '../../i18n';

export default function GroupsPage() {
  const groups = useAsync(listGroups, 'owner-groups');
  const business = useAsync(getBusinessRules, 'business-rules');
  // Working links of each group, for the row's Copy link button and menu. Personal links belong to one client and stay out.
  const links = useAsync(() => listLinks({}), 'owner-links-quick');
  const linksOf = (groupId: string) => (links.data ?? []).filter((l) => l.groupId === groupId && l.clientId === null && l.status === 'ACTIVE');
  const [editing, setEditing] = useState<Group | 'new' | null>(null);
  const [error, setError] = useState<string | null>(null);

  useHeaderAction(t('o.newGroup'), () => setEditing('new'));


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
        {t('o.aGroupIsASet')}
      </p>
      {groups.error && <ErrorNotice message={groups.error} onRetry={groups.reload} />}
      {error && <ErrorNotice message={error} />}
      {groups.loading && !groups.data && <Spinner />}
      {groups.data && groups.data.length === 0 && (
        <EmptyState icon="diversity_3" title={t('o.noGroupsYet')}>
          {t('o.addAGroupWithThe')}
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
                  {t('count.service', { count: group.services.length })} ·{' '}
                  {SELECTION_LABEL[group.rules.serviceSelection ?? group.inherited.serviceSelection]}
                  {!group.active && t('o.paused')}
                </span>
                {linksOf(group.id)[0] && (
                  <span className="block truncate text-[12px] text-brand">{linkUrl(linksOf(group.id)[0].slug).replace(/^https?:\/\//, '')}</span>
                )}
              </span>
            </button>
            {linksOf(group.id).length > 0 ? (
              <CopyButton text={linkUrl(linksOf(group.id)[0].slug)} label={t('o.copyLink')} />
            ) : (
              links.data && (
                <button type="button" onClick={() => setEditing(group)} className="shrink-0 px-2 text-[12px] font-semibold text-text-dimmed hover:text-text-main">
                  {t('o.noLinkYet')}
                </button>
              )
            )}
            <GroupMenu groupName={group.name} links={linksOf(group.id)} onDuplicate={() => duplicate(group)} />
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
