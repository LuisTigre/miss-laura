import { useState, type FormEvent } from 'react';
import { createTenant, inviteOwner, listTenants, setTenantActive } from '../../api/admin';
import { getMe } from '../../api/owner';
import { approveSignup, dismissSignup, listSignups } from '../../api/signup';
import type { SignupRequest, TenantSummary } from '../../api/types';
import Button from '../../components/ui/Button';
import ErrorNotice from '../../components/ui/ErrorNotice';
import Field from '../../components/ui/Field';
import Spinner from '../../components/ui/Spinner';
import { inputClass } from '../../components/ui/classes';
import { confirmDialog } from '../../components/Shared/confirmDialog';
import { useAuth } from '../../contexts/AuthContext';
import { useAsync } from '../../hooks/useAsync';
import { errorMessage } from '../../lib/errors';
import { formatIn } from '../../lib/time';
import { currentLang, LANGUAGES, t as tr } from '../../i18n';

/** The language the owner reads: her welcome email and first screen use it. */
function LanguageSelect({ value, onChange, className = inputClass }: { value: string; onChange: (lang: string) => void; className?: string }) {
  return (
    <select className={className} value={value} onChange={(e) => onChange(e.target.value)} aria-label={tr('account.ownerLanguage')}>
      {LANGUAGES.map((l) => (
        <option key={l.value} value={l.value}>
          {l.label}
        </option>
      ))}
    </select>
  );
}

/** Turns a business name into an address: "Beta Hair Studio" → "beta-hair-studio". */
function slugify(name: string): string {
  return name
    .normalize('NFD')
    .replace(/[\u0300-\u036f]/g, '')
    .toLowerCase()
    .replace(/[^a-z0-9]+/g, '-')
    .replace(/^-+|-+$/g, '')
    .slice(0, 60);
}

/** Requests to join from the public page: approving makes the business and sends the invitation in their language. */
function SignupRequests({ onCreated }: { onCreated: () => void }) {
  const requests = useAsync(listSignups, 'signups');
  const [notice, setNotice] = useState<string | null>(null);
  if (requests.error) return <ErrorNotice message={requests.error} onRetry={requests.reload} />;
  if (!requests.data) return null;
  return (
    <section className="mb-6 rounded-2xl border border-hud-border bg-card-bg p-5">
      <h2 className="text-[16px] font-extrabold">
        {tr('admin.signups.title')} {requests.data.length > 0 && <span className="ml-1 rounded-full bg-brand px-2 py-0.5 text-[12px] text-on-brand">{requests.data.length}</span>}
      </h2>
      {notice && <p className="mt-2 text-[13px] font-semibold text-success">{notice}</p>}
      {requests.data.length === 0 ? (
        <p className="mt-2 text-[14px] text-text-dimmed">{tr('admin.signups.none')}</p>
      ) : (
        <ul className="mt-3 space-y-3">
          {requests.data.map((r) => (
            <SignupRow
              key={r.id}
              request={r}
              onDone={(message) => {
                setNotice(message);
                requests.reload();
                onCreated();
              }}
            />
          ))}
        </ul>
      )}
    </section>
  );
}

function SignupRow({ request, onDone }: { request: SignupRequest; onDone: (message: string | null) => void }) {
  const [slug, setSlug] = useState(slugify(request.businessName));
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const run = async (work: () => Promise<string | null>) => {
    setBusy(true);
    setError(null);
    try {
      onDone(await work());
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setBusy(false);
    }
  };
  return (
    <li className="rounded-xl border border-hud-border p-4">
      <div className="flex flex-wrap items-baseline justify-between gap-2">
        <p className="font-bold">
          {request.businessName} <span className="font-normal text-text-dimmed">· {tr(`landing.types.${request.businessType}`)}</span>
        </p>
        <span className="text-[12px] text-text-dimmed">{tr('admin.signups.sentOn', { date: formatIn(request.createdAt, 'd MMM yyyy, HH:mm') })}</span>
      </div>
      <p className="mt-1 text-[14px]">
        {request.name} · {request.email}
        {request.phone && ` · ${request.phone}`} · {request.language.toUpperCase()}
      </p>
      {request.message && <p className="mt-2 whitespace-pre-line rounded-lg bg-main-bg/60 p-3 text-[13px] text-text-dimmed">{request.message}</p>}
      <div className="mt-3 flex flex-wrap items-end gap-2">
        <div className="min-w-[200px] flex-1">
          <Field label={tr('admin.signups.address')}>
            <input className={inputClass} value={slug} onChange={(e) => setSlug(slugify(e.target.value))} />
          </Field>
        </div>
        <Button
          disabled={busy || !slug}
          onClick={() =>
            run(async () => {
              await approveSignup(request.id, slug);
              return tr('admin.signups.approved', { business: request.businessName, email: request.email });
            })
          }
        >
          {tr('admin.signups.approve')}
        </Button>
        <Button
          variant="ghost"
          disabled={busy}
          onClick={() =>
            run(async () => {
              await dismissSignup(request.id);
              return null;
            })
          }
        >
          {tr('admin.signups.dismiss')}
        </Button>
      </div>
      {error && <p className="mt-2 text-[13px] font-semibold text-danger">{error}</p>}
    </li>
  );
}

function NewBusiness({ onCreated }: { onCreated: () => void }) {
  const [name, setName] = useState('');
  const [slug, setSlug] = useState('');
  const [slugTouched, setSlugTouched] = useState(false);
  const [email, setEmail] = useState('');
  const [language, setLanguage] = useState<string>(currentLang());
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [done, setDone] = useState<string | null>(null);

  const submit = async (e: FormEvent) => {
    e.preventDefault();
    setBusy(true);
    setError(null);
    setDone(null);
    try {
      const created = await createTenant({ name: name.trim(), slug: slug.trim(), ownerEmail: email.trim(), language });
      setDone(tr('o.nameIsReadyTheInvitation', { name: created.name, value: email.trim() }));
      setName('');
      setSlug('');
      setSlugTouched(false);
      setEmail('');
      onCreated();
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setBusy(false);
    }
  };

  return (
    <form onSubmit={submit} className="space-y-4 rounded-2xl border border-hud-border bg-card-bg p-4">
      <h2 className="font-display text-lg font-extrabold">{tr('o.addABusiness')}</h2>
      <Field label={tr('o.businessName')}>
        <input
          className={inputClass}
          required
          maxLength={160}
          value={name}
          onChange={(e) => {
            setName(e.target.value);
            if (!slugTouched) setSlug(slugify(e.target.value));
          }}
          placeholder="Beta Hair Studio"
        />
      </Field>
      <Field label={tr('o.address')} hint={tr('o.clientsBookAtOriginValue', { origin: window.location.origin, value: slug || 'address' })}>
        <input
          className={inputClass}
          required
          pattern="[a-z0-9][a-z0-9-]{1,58}[a-z0-9]"
          value={slug}
          onChange={(e) => {
            setSlugTouched(true);
            setSlug(e.target.value.toLowerCase());
          }}
          placeholder="beta-hair-studio"
        />
      </Field>
      <Field label={tr('o.ownersEmail')} hint={tr('o.theyGetAnInvitationAnd')}>
        <input className={inputClass} type="email" required value={email} onChange={(e) => setEmail(e.target.value)} placeholder="owner@example.com" />
      </Field>
      <Field label={tr('account.ownerLanguage')} hint={tr('account.ownerLanguageHint')}>
        <LanguageSelect value={language} onChange={setLanguage} />
      </Field>
      {error && <p className="text-[13px] font-semibold text-danger">{error}</p>}
      {done && <p className="text-[13px] font-semibold text-emerald-500">{done}</p>}
      <Button type="submit" disabled={busy} block>
        {busy ? tr('o.adding') : tr('o.addAndSendInvitation')}
      </Button>
    </form>
  );
}

function BusinessRow({ tenant, onChanged }: { tenant: TenantSummary; onChanged: () => void }) {
  const [inviting, setInviting] = useState(false);
  const [email, setEmail] = useState('');
  const [language, setLanguage] = useState<string>(currentLang());
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const run = async (action: () => Promise<unknown>) => {
    setBusy(true);
    setError(null);
    try {
      await action();
      onChanged();
      return true;
    } catch (err) {
      setError(errorMessage(err));
      return false;
    } finally {
      setBusy(false);
    }
  };

  const toggle = async () => {
    if (tenant.active) {
      const ok = await confirmDialog({
        title: tr('o.switchOffName', { name: tenant.name }),
        message: tr('o.itsBookingPageStopsTaking'),
        confirmLabel: tr('o.switchOff'),
        danger: true,
      });
      if (!ok) return;
    }
    await run(() => setTenantActive(tenant.id, !tenant.active));
  };

  const sendInvite = async (e: FormEvent) => {
    e.preventDefault();
    if (await run(() => inviteOwner(tenant.id, email.trim(), language))) {
      setEmail('');
      setInviting(false);
    }
  };

  return (
    <li className={`px-4 py-4 ${tenant.active ? '' : 'opacity-60'}`}>
      <div className="flex items-start justify-between gap-3">
        {tenant.logoUrl ? (
          <img src={tenant.logoUrl} alt="" className="h-10 w-10 shrink-0 rounded-lg border border-hud-border object-cover" />
        ) : (
          <span className="flex h-10 w-10 shrink-0 items-center justify-center rounded-lg bg-brand/15 font-display font-extrabold text-brand" aria-hidden>
            {tenant.name.slice(0, 1).toUpperCase()}
          </span>
        )}
        <div className="min-w-0 flex-1">
          <div className="flex flex-wrap items-center gap-2">
            <span className="font-bold">{tenant.name}</span>
            {tenant.legacy && <span className="rounded-full bg-brand/15 px-2 py-0.5 text-[11px] font-bold text-brand">{tr('o.firstBusiness')}</span>}
            {!tenant.active && <span className="rounded-full bg-hover px-2 py-0.5 text-[11px] font-bold text-text-dimmed">{tr('o.switchedOff2')}</span>}
          </div>
          <a href={tenant.legacy ? '/book' : `/${tenant.slug}`} target="_blank" rel="noreferrer" className="text-[13px] text-brand hover:underline">
            /{tenant.legacy ? 'book' : tenant.slug}
          </a>
          <div className="mt-1 text-[12px] text-text-dimmed">
            {tenant.owners.length > 0 ? tr('o.runByValue', { value: tenant.owners.join(', ') }) : tr('o.noOwnerHasSignedIn')} · {tr('account.added', { date: formatIn(tenant.createdAt, 'd MMM yyyy') })}
          </div>
          {tenant.invites.length > 0 && (
            <div className="mt-1 text-[12px] text-text-dimmed">
              {tr('o.invited')}{' '}{tenant.invites.map((i) => tr('account.inviteUntil', { email: i.email, date: formatIn(i.expiresAt, 'd MMM') })).join(', ')}
            </div>
          )}
        </div>
        <div className="flex shrink-0 gap-1.5">
          <Button small variant="soft" disabled={busy} onClick={() => setInviting((v) => !v)}>
            {tr('o.invite')}
          </Button>
          {!tenant.legacy && (
            <Button small variant={tenant.active ? 'ghost' : 'soft'} disabled={busy} onClick={toggle}>
              {tenant.active ? tr('o.switchOff') : tr('o.switchOn')}
            </Button>
          )}
        </div>
      </div>
      {inviting && (
        <form onSubmit={sendInvite} className="mt-3 flex gap-2">
          <input className={inputClass} type="email" required value={email} onChange={(e) => setEmail(e.target.value)} placeholder="owner@example.com" />
          <LanguageSelect value={language} onChange={setLanguage} className={`${inputClass} w-auto shrink-0`} />
          <Button type="submit" small disabled={busy} className="h-auto shrink-0">
            {tr('o.send')}
          </Button>
        </form>
      )}
      {error && <p className="mt-2 text-[13px] font-semibold text-danger">{error}</p>}
    </li>
  );
}

/** For the people who run the platform: every business, adding new ones and inviting their owners. */
export default function AdminPage() {
  const { user, logout } = useAuth();
  const me = useAsync(getMe, `me:${user?.id ?? ''}`);
  const tenants = useAsync(listTenants, 'tenants');

  if (me.loading && !me.data) return <Spinner />;
  if (me.data && !me.data.admin) {
    return (
      <div className="mx-auto max-w-sm px-6 pt-16 text-center text-text-main">
        <span className="material-symbols-outlined text-[40px] text-brand">lock</span>
        <h1 className="mt-2 font-display text-xl font-extrabold">{tr('o.platformAdminsOnly')}</h1>
        <p className="mt-2 text-[14px] text-text-dimmed">{tr('o.youAreSignedInAs')}{' '}{user?.email}.</p>
        <Button variant="soft" block className="mt-5" onClick={logout}>
          {tr('o.signOut')}
        </Button>
      </div>
    );
  }

  return (
    <div className="min-h-dvh bg-main-bg text-text-main">
      <header className="border-b border-hud-border bg-card-bg px-4 py-3.5">
        <div className="mx-auto flex max-w-2xl items-center justify-between">
          <h1 className="font-display text-xl font-extrabold text-brand">{tr('o.businesses')}</h1>
          <div className="flex items-center gap-3 text-[13px]">
            {me.data?.owner && (
              <a href="/" className="font-semibold text-brand hover:underline">
                {tr('o.myPanel')}
              </a>
            )}
            <button type="button" onClick={logout} className="font-semibold text-text-dimmed hover:text-text-main">
              {tr('o.signOut')}
            </button>
          </div>
        </div>
      </header>
      <main className="mx-auto max-w-2xl space-y-6 px-4 py-6">
        <SignupRequests onCreated={tenants.reload} />
        <NewBusiness onCreated={tenants.reload} />
        {tenants.error && <ErrorNotice message={tenants.error} onRetry={tenants.reload} />}
        {tenants.loading && !tenants.data && <Spinner />}
        {tenants.data && (
          <ul className="divide-y divide-hud-border overflow-hidden rounded-2xl border border-hud-border bg-card-bg">
            {tenants.data.map((t) => (
              <BusinessRow key={t.id} tenant={t} onChanged={tenants.reload} />
            ))}
          </ul>
        )}
      </main>
    </div>
  );
}
