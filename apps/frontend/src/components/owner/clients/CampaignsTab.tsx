import { useState } from 'react';
import { listGroups, listSegments, listServices } from '../../../api/owner';
import type { Segment } from '../../../api/types';
import { useAsync } from '../../../hooks/useAsync';
import { describeFilter } from '../../../lib/segments';
import Button from '../../ui/Button';
import EmptyState from '../../ui/EmptyState';
import ErrorNotice from '../../ui/ErrorNotice';
import Spinner from '../../ui/Spinner';
import SegmentSheet from './SegmentSheet';

/** Campaigns tab: saved segments with a live count of who matches and who agreed to marketing. */
export default function CampaignsTab() {
  const segments = useAsync(listSegments, 'segments');
  const services = useAsync(listServices, 'owner-services');
  const groups = useAsync(listGroups, 'owner-groups');
  const [editing, setEditing] = useState<Segment | 'new' | null>(null);
  const serviceList = services.data ?? [];
  const groupList = groups.data ?? [];

  const done = () => {
    setEditing(null);
    segments.reload();
  };

  return (
    <div className="mx-auto w-full max-w-3xl">
      <div className="flex items-start gap-3 px-4 py-4">
        <p className="min-w-0 flex-1 text-[13px] text-text-dimmed">
          A segment is a saved set of filters. The counts update as clients book. A campaign list only includes clients who agreed to hear from you.
        </p>
        <Button small onClick={() => setEditing('new')}>
          <span className="material-symbols-outlined text-[18px]">add</span>
          New segment
        </Button>
      </div>

      {segments.error && <ErrorNotice message={segments.error} onRetry={segments.reload} />}
      {segments.loading && !segments.data && <Spinner />}
      {segments.data && segments.data.length === 0 && (
        <EmptyState icon="campaign" title="No segments yet">
          Set filters on the Clients tab and choose “Save as segment”, or start one here.
        </EmptyState>
      )}
      <ul className="border-t border-hud-border">
        {segments.data?.map((segment) => (
          <li key={segment.id}>
            <button type="button" onClick={() => setEditing(segment)} className="flex w-full items-center gap-3 border-b border-hud-border px-4 py-3.5 text-left hover:bg-hover">
              <span className="min-w-0 flex-1">
                <span className="block truncate text-[15px] font-semibold">{segment.name}</span>
                <span className="block truncate text-[12px] text-text-dimmed">{describeFilter(segment.filter, serviceList, groupList)}</span>
              </span>
              <span className="shrink-0 text-right">
                <span className="block text-[15px] font-bold">{segment.count}</span>
                <span className="block text-[11px] text-success">{segment.campaignCount} agreed</span>
              </span>
              <span className="material-symbols-outlined text-text-dimmed">chevron_right</span>
            </button>
          </li>
        ))}
      </ul>

      <div className="mx-4 mt-6 flex items-start gap-3 rounded-2xl border border-dashed border-hud-border px-4 py-3.5 text-[13px] text-text-dimmed">
        <span className="material-symbols-outlined text-[20px]">mail</span>
        <p>Sending messages from here comes later. For now, download a campaign list and send it from your own email or messaging tool.</p>
      </div>

      {editing && (
        <SegmentSheet
          segment={editing === 'new' ? undefined : editing}
          services={serviceList.filter((s) => s.active)}
          groups={groupList}
          onClose={() => setEditing(null)}
          onSaved={done}
        />
      )}
    </div>
  );
}
