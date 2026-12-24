import { useSearchParams } from 'react-router-dom';
import CampaignsTab from '../../components/owner/clients/CampaignsTab';
import LoyaltyTab from '../../components/owner/clients/LoyaltyTab';
import ClientsTab from '../../components/owner/clients/ClientsTab';
import Segmented from '../../components/ui/Segmented';
import { t as tr, lazy } from '../../i18n';

type Tab = 'clients' | 'campaigns' | 'loyalty';

const TABS: { value: Tab; label: string }[] = lazy([
  { value: 'clients', label: 'o.clients' },
  { value: 'campaigns', label: 'o.campaigns' },
  { value: 'loyalty', label: 'o.loyalty' },
]);

export default function ClientsPage() {
  const [params, setParams] = useSearchParams();
  const tab: Tab = TABS.some((t) => t.value === params.get('tab')) ? (params.get('tab') as Tab) : 'clients';

  return (
    <>
      <div className="mx-auto w-full max-w-5xl overflow-x-auto px-4 pt-4">
        <Segmented label={tr('o.clientsSections')} value={tab} options={TABS} onChange={(next) => setParams(next === 'clients' ? {} : { tab: next }, { replace: true })} />
      </div>
      {tab === 'clients' && <ClientsTab />}
      {tab === 'campaigns' && <CampaignsTab />}
      {tab === 'loyalty' && <LoyaltyTab />}
    </>
  );
}
