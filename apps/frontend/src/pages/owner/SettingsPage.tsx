import { useSearchParams } from 'react-router-dom';
import BusinessSettingsForm from '../../components/owner/BusinessSettingsForm';
import SurveysPanel from '../../components/owner/SurveysPanel';
import LoyaltySettingsForm from '../../components/owner/LoyaltySettingsForm';
import NotificationSettingsForm from '../../components/owner/NotificationSettingsForm';
import TeamPanel from '../../components/owner/TeamPanel';
import AccountPanel from '../../components/owner/AccountPanel';
import Segmented from '../../components/ui/Segmented';
import { t as tr, lazy } from '../../i18n';

type Tab = 'business' | 'team' | 'surveys' | 'loyalty' | 'notifications' | 'account';

const TABS: { value: Tab; label: string }[] = lazy([
  { value: 'business', label: 'o.business' },
  { value: 'team', label: 'o.team' },
  { value: 'surveys', label: 'o.surveys' },
  { value: 'loyalty', label: 'o.loyalty' },
  { value: 'notifications', label: 'o.notifications' },
  { value: 'account', label: 'account.tab' },
]);

export default function SettingsPage() {
  const [params, setParams] = useSearchParams();
  const tab: Tab = TABS.some((t) => t.value === params.get('tab')) ? (params.get('tab') as Tab) : 'business';

  return (
    <>
      <div className="mx-auto w-full max-w-2xl overflow-x-auto px-4 pt-4">
        <Segmented
          label={tr('o.settingsSections')}
          value={tab}
          options={TABS}
          onChange={(next) => setParams(next === 'business' ? {} : { tab: next }, { replace: true })}
        />
      </div>
      {tab === 'business' && <BusinessSettingsForm />}
      {tab === 'team' && <TeamPanel />}
      {tab === 'surveys' && <SurveysPanel />}
      {tab === 'loyalty' && <LoyaltySettingsForm />}
      {tab === 'notifications' && <NotificationSettingsForm />}
      {tab === 'account' && <AccountPanel />}
    </>
  );
}
