import { useEffect, useState } from 'react';
import { createLoyaltyReward, getLoyaltyConfig, listServices, saveLoyaltyGroupTerms, saveLoyaltySettings, updateLoyaltyReward } from '../../api/owner';
import type { EarnMode, LoyaltyGroupTerms, LoyaltyReward, LoyaltySettings, OwnerService, RewardType } from '../../api/types';
import { useAsync } from '../../hooks/useAsync';
import { errorMessage } from '../../lib/errors';
import { REWARD_TYPE_LABEL, rewardBenefit } from '../../lib/loyalty';
import { centsFromInput, inputFromCents } from '../../lib/money';
import StackSheet from '../Shared/StackSheet';
import Button from '../ui/Button';
import ErrorNotice from '../ui/ErrorNotice';
import Field from '../ui/Field';
import SectionLabel from '../ui/SectionLabel';
import Spinner from '../ui/Spinner';
import Toggle from '../ui/Toggle';
import { inputClass } from '../ui/classes';

const number = (text: string): number | null => {
  const n = Number(text.replace(',', '.').trim());
  return text.trim() !== '' && Number.isFinite(n) && n >= 0 ? n : null;
};

interface RulesDraft {
  enabled: boolean;
  earnMode: EarnMode;
  earnRate: string;
  expireAfterMonths: string;
  welcomePoints: string;
  birthdayPoints: string;
}

const draftOf = (s: LoyaltySettings): RulesDraft => ({
  enabled: s.enabled,
  earnMode: s.earnMode,
  earnRate: String(s.earnRate),
  expireAfterMonths: s.expireAfterMonths === null ? '' : String(s.expireAfterMonths),
  welcomePoints: String(s.welcomePoints),
  birthdayPoints: s.birthdayPoints ? String(s.birthdayPoints) : '',
});

/** Settings > Loyalty: the on/off switch, the earning rules, the terms of each group and the rewards. */
export default function LoyaltySettingsForm() {
  const config = useAsync(getLoyaltyConfig, 'loyalty-config');
  const services = useAsync(async () => (await listServices()).filter((s) => s.active), 'services-active');
  const [draft, setDraft] = useState<RulesDraft | null>(null);
  const [saved, setSaved] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [editing, setEditing] = useState<LoyaltyReward | 'new' | null>(null);

  useEffect(() => {
    if (config.data) {
      const next = draftOf(config.data.settings);
      // eslint-disable-next-line react-hooks/set-state-in-effect
      setDraft(next);
      setSaved(JSON.stringify(next));
    }
  }, [config.data]);

  if (config.error) return <ErrorNotice message={config.error} onRetry={config.reload} />;
  if (!draft || !config.data) return <Spinner />;

  const set = <K extends keyof RulesDraft>(key: K, value: RulesDraft[K]) => setDraft({ ...draft, [key]: value });
  const dirty = JSON.stringify(draft) !== saved;
  const perAmount = draft.earnMode === 'PER_AMOUNT';

  const save = async () => {
    const rate = number(draft.earnRate);
    const welcome = number(draft.welcomePoints || '0');
    const birthday = draft.birthdayPoints.trim() === '' ? 0 : number(draft.birthdayPoints);
    const months = draft.expireAfterMonths.trim() === '' ? null : number(draft.expireAfterMonths);
    if (rate === null) return setError('Please enter how many points a client earns.');
    if (welcome === null || birthday === null) return setError('Welcome and birthday points must be whole numbers, or empty.');
    if (months !== null && (months < 1 || months > 120 || !Number.isInteger(months))) return setError('Points can expire after 1 to 120 months. Leave it empty for never.');
    setBusy(true);
    setError(null);
    try {
      await saveLoyaltySettings({
        enabled: draft.enabled,
        earnMode: draft.earnMode,
        earnRate: rate,
        expireAfterMonths: months,
        welcomePoints: Math.floor(welcome),
        birthdayPoints: Math.floor(birthday) || null,
      });
      config.reload();
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setBusy(false);
    }
  };

  const serviceList = services.data ?? [];

  return (
    <div className="mx-auto w-full max-w-2xl space-y-6 px-4 py-4 pb-8">
      <section className="rounded-2xl border border-hud-border bg-card-bg p-4">
        <div className="flex items-center gap-3">
          <div className="min-w-0 flex-1">
            <div className="text-[15px] font-semibold">Loyalty program</div>
            <div className="text-[12px] text-text-dimmed">
              {draft.enabled
                ? 'On. Points are earned when you mark a visit Completed.'
                : 'Off. Nothing is recorded and clients see nothing about points.'}
            </div>
          </div>
          <Toggle checked={draft.enabled} onChange={(on) => set('enabled', on)} label="Loyalty program" />
        </div>
      </section>

      <section className="space-y-4" aria-label="Earning rules">
        <SectionLabel>How clients earn</SectionLabel>
        <Field label="Earn by">
          <select className={inputClass} value={draft.earnMode} onChange={(e) => set('earnMode', e.target.value as EarnMode)}>
            <option value="PER_VISIT">Each completed visit</option>
            <option value="PER_AMOUNT">Money spent</option>
          </select>
        </Field>
        <Field label={perAmount ? 'Points per 1 zł spent' : 'Points per visit'} hint={perAmount ? 'Counted on the total after any reward. 0.1 gives 1 point for each 10 zł.' : 'Every completed visit earns this many points.'}>
          <input className={inputClass} inputMode="decimal" value={draft.earnRate} onChange={(e) => set('earnRate', e.target.value)} />
        </Field>
        <div className="grid gap-4 sm:grid-cols-2">
          <Field label="Welcome points" hint="Given once, on her first completed visit.">
            <input className={inputClass} inputMode="numeric" value={draft.welcomePoints} onChange={(e) => set('welcomePoints', e.target.value)} />
          </Field>
          <Field label="Birthday points" hint="Given once a year, if you recorded her birthday.">
            <input className={inputClass} inputMode="numeric" value={draft.birthdayPoints} placeholder="None" onChange={(e) => set('birthdayPoints', e.target.value)} />
          </Field>
        </div>
        <Field label="Points expire after (months)" hint="Empty: points never expire. The oldest points go first.">
          <input className={inputClass} inputMode="numeric" value={draft.expireAfterMonths} placeholder="Never" onChange={(e) => set('expireAfterMonths', e.target.value)} />
        </Field>
        {error && (
          <p role="alert" className="rounded-xl border border-danger/25 bg-danger/10 px-3.5 py-2.5 text-[14px] font-semibold text-danger">
            {error}
          </p>
        )}
        <Button block disabled={busy || !dirty} onClick={save}>
          {busy ? 'Saving…' : dirty ? 'Save loyalty settings' : 'Saved'}
        </Button>
      </section>

      <section className="space-y-3" aria-label="Rewards">
        <div className="flex items-center gap-3">
          <SectionLabel className="flex-1">Rewards</SectionLabel>
          <Button small variant="soft" onClick={() => setEditing('new')}>
            <span className="material-symbols-outlined text-[18px]">add</span>
            Add reward
          </Button>
        </div>
        {config.data.rewards.length === 0 ? (
          <p className="rounded-2xl border border-dashed border-hud-border px-4 py-6 text-center text-[13px] text-text-dimmed">
            No rewards yet. Add one, for example 100 points for 50 zł off.
          </p>
        ) : (
          <ul className="divide-y divide-hud-border rounded-2xl border border-hud-border bg-card-bg">
            {config.data.rewards.map((reward) => (
              <li key={reward.id}>
                <button type="button" onClick={() => setEditing(reward)} className="flex w-full items-center gap-3 px-4 py-3 text-left hover:bg-hover">
                  <span className="min-w-0 flex-1">
                    <span className={`block truncate text-[15px] font-semibold ${reward.active ? '' : 'text-text-dimmed line-through'}`}>{reward.name}</span>
                    <span className="block text-[12px] text-text-dimmed">
                      {rewardBenefit(reward, serviceList.find((s) => s.id === reward.serviceId)?.name)}
                      {reward.active ? '' : ' · switched off'}
                    </span>
                  </span>
                  <span className="shrink-0 rounded-full border border-hud-border px-2.5 py-0.5 text-[13px] font-bold">{reward.pointsCost} pts</span>
                  <span className="material-symbols-outlined text-text-dimmed">chevron_right</span>
                </button>
              </li>
            ))}
          </ul>
        )}
      </section>

      <section className="space-y-3" aria-label="Group terms">
        <SectionLabel>Client groups</SectionLabel>
        <p className="-mt-1 text-[13px] text-text-dimmed">Each group can earn faster or slower, use its own rule, or not take part.</p>
        {config.data.groups.map((terms) => (
          <GroupTermsCard key={terms.groupId} terms={terms} business={draft} onSaved={config.reload} />
        ))}
      </section>

      {editing && (
        <RewardSheet
          reward={editing === 'new' ? null : editing}
          services={serviceList}
          onClose={() => setEditing(null)}
          onSaved={() => {
            setEditing(null);
            config.reload();
          }}
        />
      )}
    </div>
  );
}

function GroupTermsCard({ terms, business, onSaved }: { terms: LoyaltyGroupTerms; business: RulesDraft; onSaved: () => void }) {
  const [takesPart, setTakesPart] = useState(!terms.optedOut);
  const [multiplier, setMultiplier] = useState(String(terms.multiplier));
  const [own, setOwn] = useState<EarnMode | ''>(terms.earnMode ?? '');
  const [rate, setRate] = useState(terms.earnRate === null ? '' : String(terms.earnRate));
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [saved, setSaved] = useState(true);

  const touch = <T,>(set: (v: T) => void) => (v: T) => {
    set(v);
    setSaved(false);
  };

  const save = async () => {
    const m = number(multiplier);
    if (m === null || m > 10) return setError('The multiplier must be between 0 and 10.');
    const r = own === '' ? null : number(rate);
    if (own !== '' && r === null) return setError('Enter the points for this rule.');
    setBusy(true);
    setError(null);
    try {
      await saveLoyaltyGroupTerms({ groupId: terms.groupId, optedOut: !takesPart, multiplier: m, earnMode: own === '' ? null : own, earnRate: r });
      setSaved(true);
      onSaved();
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setBusy(false);
    }
  };

  return (
    <div className="rounded-2xl border border-hud-border bg-card-bg p-4">
      <div className="flex items-center gap-3">
        <div className="min-w-0 flex-1">
          <div className="truncate text-[15px] font-semibold">{terms.groupName}</div>
          <div className="text-[12px] text-text-dimmed">{takesPart ? 'Earns points' : 'Does not take part'}</div>
        </div>
        <Toggle checked={takesPart} onChange={touch(setTakesPart)} label={`${terms.groupName} earns points`} />
      </div>
      {takesPart && (
        <div className="mt-3 grid gap-3 sm:grid-cols-3">
          <Field label="Multiplier" hint="1.5: half as much again">
            <input className={inputClass} inputMode="decimal" value={multiplier} onChange={(e) => touch(setMultiplier)(e.target.value)} />
          </Field>
          <Field label="Own rule">
            <select className={inputClass} value={own} onChange={(e) => touch(setOwn)(e.target.value as EarnMode | '')}>
              <option value="">Same as business</option>
              <option value="PER_VISIT">Each visit</option>
              <option value="PER_AMOUNT">Money spent</option>
            </select>
          </Field>
          {own !== '' && (
            <Field label={own === 'PER_AMOUNT' ? 'Points per 1 zł' : 'Points per visit'}>
              <input className={inputClass} inputMode="decimal" value={rate} placeholder={business.earnRate} onChange={(e) => touch(setRate)(e.target.value)} />
            </Field>
          )}
        </div>
      )}
      {error && <p role="alert" className="mt-2 text-[13px] font-semibold text-danger">{error}</p>}
      {!saved && (
        <Button small block className="mt-3" disabled={busy} onClick={save}>
          {busy ? 'Saving…' : 'Save group terms'}
        </Button>
      )}
    </div>
  );
}

function RewardSheet({ reward, services, onClose, onSaved }: { reward: LoyaltyReward | null; services: OwnerService[]; onClose: () => void; onSaved: () => void }) {
  const [name, setName] = useState(reward?.name ?? '');
  const [cost, setCost] = useState(reward ? String(reward.pointsCost) : '');
  const [type, setType] = useState<RewardType>(reward?.type ?? 'DISCOUNT_AMOUNT');
  const [value, setValue] = useState(reward?.value == null ? '' : reward.type === 'DISCOUNT_AMOUNT' ? inputFromCents(reward.value) : String(reward.value));
  const [serviceId, setServiceId] = useState(reward?.serviceId ?? services[0]?.id ?? '');
  const [active, setActive] = useState(reward?.active ?? true);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const save = async () => {
    const points = number(cost);
    if (!name.trim()) return setError('Give the reward a name.');
    if (points === null || points < 1 || !Number.isInteger(points)) return setError('Enter how many points it costs.');
    let amount: number | null = null;
    if (type === 'DISCOUNT_AMOUNT') {
      amount = centsFromInput(value);
      if (amount <= 0) return setError('Enter how much it takes off.');
    } else if (type === 'DISCOUNT_PERCENT') {
      amount = number(value);
      if (amount === null || amount < 1 || amount > 100 || !Number.isInteger(amount)) return setError('Percent must be between 1 and 100.');
    } else if (!serviceId) {
      return setError('Choose the free service.');
    }
    setBusy(true);
    setError(null);
    const input = { name: name.trim(), pointsCost: points, type, serviceId: type === 'FREE_SERVICE' ? serviceId : null, value: amount, active };
    try {
      if (reward) await updateLoyaltyReward(reward.id, input);
      else await createLoyaltyReward(input);
      onSaved();
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setBusy(false);
    }
  };

  return (
    <StackSheet title={reward ? 'Edit reward' : 'New reward'} onClose={onClose}>
      <div className="space-y-4 px-4 pb-4 pt-4">
        <Field label="Name">
          <input className={inputClass} value={name} maxLength={120} placeholder="50 zł off" onChange={(e) => setName(e.target.value)} />
        </Field>
        <Field label="Points it costs">
          <input className={inputClass} inputMode="numeric" value={cost} onChange={(e) => setCost(e.target.value)} />
        </Field>
        <Field label="What she gets">
          <select className={inputClass} value={type} onChange={(e) => setType(e.target.value as RewardType)}>
            {(Object.keys(REWARD_TYPE_LABEL) as RewardType[]).map((t) => (
              <option key={t} value={t}>
                {REWARD_TYPE_LABEL[t]}
              </option>
            ))}
          </select>
        </Field>
        {type !== 'FREE_SERVICE' ? (
          <Field label={type === 'DISCOUNT_AMOUNT' ? 'Amount off (zł)' : 'Percent off'}>
            <input className={inputClass} inputMode="decimal" value={value} onChange={(e) => setValue(e.target.value)} />
          </Field>
        ) : (
          <Field label="Service">
            <select className={inputClass} value={serviceId} onChange={(e) => setServiceId(e.target.value)}>
              {services.map((s) => (
                <option key={s.id} value={s.id}>
                  {s.name}
                </option>
              ))}
            </select>
          </Field>
        )}
        <div className="flex items-center gap-3">
          <div className="min-w-0 flex-1">
            <div className="text-[15px] font-semibold">Available</div>
            <div className="text-[12px] text-text-dimmed">Rewards are never deleted, because past visits refer to them. Switch one off to stop offering it.</div>
          </div>
          <Toggle checked={active} onChange={setActive} label="Reward available" />
        </div>
        {error && (
          <p role="alert" className="rounded-xl border border-danger/25 bg-danger/10 px-3.5 py-2.5 text-[14px] font-semibold text-danger">
            {error}
          </p>
        )}
        <Button block disabled={busy} onClick={save}>
          {busy ? 'Saving…' : 'Save reward'}
        </Button>
      </div>
    </StackSheet>
  );
}
