import { useSearchParams } from 'react-router-dom';
import CampaignsTab from '../../components/owner/clients/CampaignsTab';
import ClientsTab from '../../components/owner/clients/ClientsTab';
import Segmented from '../../components/ui/Segmented';

type Tab = 'clients' | 'campaigns';

/** Loyalty (Part 4) gets its own entry here when it exists. */
const TABS: { value: Tab; label: string }[] = [
  { value: 'clients', label: 'Clients' },
  { value: 'campaigns', label: 'Campaigns' },
];

export default function ClientsPage() {
  const [params, setParams] = useSearchParams();
  const tab: Tab = TABS.some((t) => t.value === params.get('tab')) ? (params.get('tab') as Tab) : 'clients';

  return (
    <>
      <div className="mx-auto w-full max-w-5xl overflow-x-auto px-4 pt-4">
        <Segmented label="Clients sections" value={tab} options={TABS} onChange={(next) => setParams(next === 'clients' ? {} : { tab: next }, { replace: true })} />
      </div>
      {tab === 'clients' ? <ClientsTab /> : <CampaignsTab />}
    </>
  );
}
