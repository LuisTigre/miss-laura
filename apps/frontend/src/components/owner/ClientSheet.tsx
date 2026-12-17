import { useState } from 'react';
import { getClient, updateClient } from '../../api/owner';
import type { Client, OwnerAppointment } from '../../api/types';
import { useAsync } from '../../hooks/useAsync';
import { errorMessage } from '../../lib/errors';
import { formatDateShort, formatTime } from '../../lib/time';
import StackSheet from '../Shared/StackSheet';
import Button from '../ui/Button';
import ErrorNotice from '../ui/ErrorNotice';
import Field from '../ui/Field';
import SectionLabel from '../ui/SectionLabel';
import Spinner from '../ui/Spinner';
import StatusPill from '../ui/StatusPill';
import { inputClass } from '../ui/classes';
import AppointmentSheet from './AppointmentSheet';

export default function ClientSheet({ clientId, onClose, onChanged }: { clientId: string; onClose: () => void; onChanged: () => void }) {
  const detail = useAsync(() => getClient(clientId), `client:${clientId}`);
  const [selected, setSelected] = useState<OwnerAppointment | null>(null);

  return (
    <>
      <StackSheet title={detail.data?.client.fullName ?? 'Client'} subtitle={detail.data?.client.phone ?? undefined} onClose={onClose}>
        {detail.loading && !detail.data && <Spinner />}
        {detail.error && <ErrorNotice message={detail.error} onRetry={detail.reload} />}
        {detail.data && (
          <ClientBody
            key={detail.data.client.id}
            client={detail.data.client}
            appointments={detail.data.appointments}
            onSaved={() => {
              detail.reload();
              onChanged();
            }}
            onOpenAppointment={setSelected}
          />
        )}
      </StackSheet>
      {selected && (
        <AppointmentSheet
          level={1}
          appointment={selected}
          onClose={() => setSelected(null)}
          onChanged={() => {
            detail.reload();
            onChanged();
          }}
        />
      )}
    </>
  );
}

function ClientBody({
  client,
  appointments,
  onSaved,
  onOpenAppointment,
}: {
  client: Client;
  appointments: OwnerAppointment[];
  onSaved: () => void;
  onOpenAppointment: (a: OwnerAppointment) => void;
}) {
  const [fullName, setFullName] = useState(client.fullName);
  const [phone, setPhone] = useState(client.phone ?? '');
  const [email, setEmail] = useState(client.email ?? '');
  const [instagram, setInstagram] = useState(client.instagram ?? '');
  const [notes, setNotes] = useState(client.notes ?? '');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [saved, setSaved] = useState(false);

  const save = async () => {
    if (!fullName.trim()) return setError('The name cannot be empty.');
    setBusy(true);
    setError(null);
    try {
      await updateClient(client.id, { fullName: fullName.trim(), phone: phone.trim() || null, email: email.trim() || null, instagram: instagram.trim() || null, notes: notes.trim() || null });
      setSaved(true);
      onSaved();
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setBusy(false);
    }
  };

  const touch = <T,>(set: (v: T) => void) => (v: T) => {
    set(v);
    setSaved(false);
  };

  return (
    <div className="space-y-4 px-4 pt-4">
      <Field label="Full name">
        <input className={inputClass} value={fullName} onChange={(e) => touch(setFullName)(e.target.value)} />
      </Field>
      <div className="grid grid-cols-2 gap-3">
        <Field label="Phone">
          <input className={inputClass} type="tel" inputMode="tel" value={phone} onChange={(e) => touch(setPhone)(e.target.value)} />
        </Field>
        <Field label="Instagram">
          <input className={inputClass} value={instagram} onChange={(e) => touch(setInstagram)(e.target.value)} />
        </Field>
      </div>
      <Field label="Email">
        <input className={inputClass} type="email" inputMode="email" value={email} onChange={(e) => touch(setEmail)(e.target.value)} />
      </Field>
      <Field label="Notes">
        <textarea className={`${inputClass} min-h-20 resize-none`} value={notes} onChange={(e) => touch(setNotes)(e.target.value)} placeholder="Hair type, preferences, allergies..." />
      </Field>
      {error && (
        <p role="alert" className="rounded-xl border border-danger/25 bg-danger/10 px-3.5 py-2.5 text-[14px] font-semibold text-danger">
          {error}
        </p>
      )}
      <Button block disabled={busy || saved} onClick={save}>
        {busy ? 'Saving…' : saved ? 'Saved' : 'Save client'}
      </Button>

      <div>
        <SectionLabel className="mb-1">History ({appointments.length})</SectionLabel>
        {appointments.length === 0 && <p className="py-3 text-[13px] text-text-dimmed">No appointments yet.</p>}
        <ul className="-mx-4">
          {appointments.map((a) => (
            <li key={a.id}>
              <button
                type="button"
                onClick={() => onOpenAppointment(a)}
                className="flex w-full items-center gap-3 border-b border-hud-border px-4 py-2.5 text-left hover:bg-hover"
              >
                <span className="min-w-0 flex-1">
                  <span className="block truncate text-[14px] font-semibold">{a.serviceName}</span>
                  <span className="block text-[12px] text-text-dimmed">
                    {formatDateShort(a.startAt)}, {formatTime(a.startAt)}
                  </span>
                </span>
                <StatusPill status={a.status} />
              </button>
            </li>
          ))}
        </ul>
      </div>
    </div>
  );
}
