import { useSearchParams } from 'react-router-dom';
import BusinessSettingsForm from '../../components/owner/BusinessSettingsForm';
import CalendarsForm from '../../components/owner/CalendarsForm';
import SurveysPanel from '../../components/owner/SurveysPanel';
import LoyaltySettingsForm from '../../components/owner/LoyaltySettingsForm';
import NotificationSettingsForm from '../../components/owner/NotificationSettingsForm';
import Segmented from '../../components/ui/Segmented';

type Tab = 'business' | 'calendars' | 'surveys' | 'loyalty' | 'notifications';

const TABS: { value: Tab; label: string }[] = [
  { value: 'business', label: 'Business' },
  { value: 'calendars', label: 'Calendars' },
  { value: 'surveys', label: 'Surveys' },
  { value: 'loyalty', label: 'Loyalty' },
  { value: 'notifications', label: 'Notifications' },
];

export default function SettingsPage() {
  const [params, setParams] = useSearchParams();
  const tab: Tab = TABS.some((t) => t.value === params.get('tab')) ? (params.get('tab') as Tab) : 'business';

  return (
    <>
      <div className="mx-auto w-full max-w-2xl overflow-x-auto px-4 pt-4">
        <Segmented
          label="Settings sections"
          value={tab}
          options={TABS}
          onChange={(next) => setParams(next === 'business' ? {} : { tab: next }, { replace: true })}
        />
      </div>
      {tab === 'business' && <BusinessSettingsForm />}
      {tab === 'calendars' && <CalendarsForm />}
      {tab === 'surveys' && <SurveysPanel />}
      {tab === 'loyalty' && <LoyaltySettingsForm />}
      {tab === 'notifications' && <NotificationSettingsForm />}
    </>
  );
}
