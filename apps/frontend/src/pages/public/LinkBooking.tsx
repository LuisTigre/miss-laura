import { useMemo, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { getAvailability, getLinkPage } from '../../api/public';
import { doesService } from '../../lib/staff';
import type { PublicAppointment, PublicLinkPage, PublicLoyalty, PublicService, SurveyAnswers, PublicStaff } from '../../api/types';
import BookingForm from '../../components/public/BookingForm';
import BookingSummary from '../../components/public/BookingSummary';
import MonthCalendar from '../../components/public/MonthCalendar';
import { ContactLine, usePublicBusiness } from '../../components/public/PublicLayout';
import SurveyForm from '../../components/public/SurveyForm';
import { CatalogGrid, ServiceDetail, ServiceFacts } from '../../components/public/ServiceCatalog';
import Button from '../../components/ui/Button';
import CopyButton from '../../components/ui/CopyButton';
import EmptyState from '../../components/ui/EmptyState';
import ErrorNotice from '../../components/ui/ErrorNotice';
import Spinner from '../../components/ui/Spinner';
import { useAsync } from '../../hooks/useAsync';
import { errorStatus } from '../../lib/errors';
import { firstMissing } from '../../lib/survey';
import { businessHome } from '../../lib/publicScope';
import {
  addDays,
  formatDay,
  formatDuration,
  formatIn,
  formatTime,
  monthEnd,
  monthStart,
  todayKey,
  visitorZone,
  visitorZoneDiffers,
  type DayKey,
  zoneCity,
  businessTimeZone,
} from '../../lib/time';
import { t } from '../../i18n';


export default function LinkBooking() {
  const { linkSlug = '' } = useParams();
  const page = useAsync(async () => {
    try {
      return await getLinkPage(linkSlug);
    } catch (err) {
      if (errorStatus(err) === 404) return null;
      throw err;
    }
  }, `link:${linkSlug}`);
  const [confirmed, setConfirmed] = useState<PublicAppointment | null>(null);

  if (confirmed) return <Confirmation booking={confirmed} />;

  if (page.loading && page.data === undefined) return <Spinner />;
  if (page.error) {
    return <ErrorNotice message={page.error} onRetry={page.reload} />;
  }
  if (!page.data) return <InactiveLink />;

  return <Flow key={page.data.slug} link={page.data} onBooked={setConfirmed} />;
}

function InactiveLink() {
  const business = usePublicBusiness();
  return (
    <div className="text-center">
      <EmptyState icon="link_off" title={t('public.link.goneTitle')}>
        {t('public.link.gone')}
      </EmptyState>
      {(business.contactPhone || business.instagramHandle) && (
        <div className="mt-2 text-[13px] text-text-dimmed">
          <ContactLine business={business} />
        </div>
      )}
    </div>
  );
}

/** The steps before the calendar: choosing a service, when the link lets the client choose and offers more than one. */
function Flow({ link, onBooked }: { link: PublicLinkPage; onBooked: (b: PublicAppointment) => void }) {
  const [chosenId, setChosenId] = useState<string | null>(null);
  const [answers, setAnswers] = useState<SurveyAnswers>({});
  const [surveyDone, setSurveyDone] = useState(false);
  /** The chosen staff member's id, 'ANY' for whoever is free, or null before the step. */
  const [staffPick, setStaffPick] = useState<string | null>(null);
  const picks = link.serviceSelection === 'CLIENT_CHOOSES';
  const single = link.services.length === 1 ? link.services[0] : null;
  const service: PublicService | null = picks
    ? (single ?? link.services.find((s) => s.id === chosenId) ?? null)
    : (link.services[0] ?? null);

  if (picks && link.services.length === 0) {
    return (
      <EmptyState icon="event_busy" title={t('public.link.noServicesTitle')}>
        {t('public.link.noServicesBody')}
      </EmptyState>
    );
  }
  if (picks && !service) {
    return <ServiceStep link={link} onPick={(s) => setChosenId(s.id)} />;
  }
  const backToServices = picks && !single ? () => { setChosenId(null); setStaffPick(null); } : undefined;
  // The client picks who only when the link lets her and more than one person does this service.
  const eligible = link.staffChoice === 'CLIENT_CHOOSES' ? link.staff.filter((s) => doesService(s, service?.id)) : [];
  if (eligible.length > 1 && staffPick === null) {
    return <StaffStep link={link} service={service} staff={eligible} onPick={setStaffPick} onBack={backToServices} />;
  }
  const chosenStaff = eligible.find((s) => s.id === staffPick) ?? null;
  if (link.survey && link.survey.position === 'BEFORE_TIME' && !surveyDone) {
    return <SurveyStep link={link} service={service} answers={answers} onChange={setAnswers} onDone={() => setSurveyDone(true)} onBack={picks && !single ? () => setChosenId(null) : undefined} />;
  }
  return (
    <Picker
      link={link}
      service={service}
      answers={answers}
      onAnswers={setAnswers}
      onChangeService={backToServices}
      staff={chosenStaff}
      onChangeStaff={eligible.length > 1 ? () => setStaffPick(null) : undefined}
      onBooked={onBooked}
    />
  );
}

/** "With whom?": the staff members who do the service, and "anyone" for the first one free. */
function StaffStep({
  link,
  service,
  staff,
  onPick,
  onBack,
}: {
  link: PublicLinkPage;
  service: PublicService | null;
  staff: PublicStaff[];
  onPick: (id: string) => void;
  onBack?: () => void;
}) {
  const row = 'flex w-full items-center gap-3.5 rounded-2xl border border-hud-border bg-card-bg p-4 text-left transition-colors hover:border-brand/60 active:bg-hover';
  return (
    <div>
      <LinkHeader link={link} />
      {service && (
        <div className="mb-4 flex items-center justify-between gap-3 text-[14px]">
          <span className="font-semibold">{service.name}</span>
          {onBack && (
            <button type="button" onClick={onBack} className="text-[13px] font-semibold text-brand">
              {t('common.change')}
            </button>
          )}
        </div>
      )}
      <h2 className="mb-3 text-[10px] font-extrabold uppercase tracking-[2px] text-text-dimmed">{t('public.link.withWhom')}</h2>
      <ul className="space-y-3">
        <li>
          <button type="button" onClick={() => onPick('ANY')} className={row}>
            <span className="flex h-10 w-10 shrink-0 items-center justify-center rounded-full bg-hover">
              <span className="material-symbols-outlined text-[22px] text-text-dimmed">groups</span>
            </span>
            <span className="min-w-0 flex-1">
              <span className="block font-display text-[16px] font-bold leading-tight">{t('public.link.anyone')}</span>
              <span className="mt-0.5 block text-[13px] text-text-dimmed">{t('public.link.anyoneHint')}</span>
            </span>
            <span className="material-symbols-outlined text-text-dimmed">chevron_right</span>
          </button>
        </li>
        {staff.map((s) => (
          <li key={s.id}>
            <button type="button" onClick={() => onPick(s.id)} className={row}>
              <span className="flex h-10 w-10 shrink-0 items-center justify-center rounded-full text-[16px] font-bold text-white" style={{ backgroundColor: s.color }}>
                {s.name.slice(0, 1).toUpperCase()}
              </span>
              <span className="min-w-0 flex-1 font-display text-[16px] font-bold leading-tight">{s.name}</span>
              <span className="material-symbols-outlined text-text-dimmed">chevron_right</span>
            </button>
          </li>
        ))}
      </ul>
    </div>
  );
}

/** The survey that comes before the calendar. The same answers go on to the booking form. */
function SurveyStep({
  link,
  service,
  answers,
  onChange,
  onDone,
  onBack,
}: {
  link: PublicLinkPage;
  service: PublicService | null;
  answers: SurveyAnswers;
  onChange: (next: SurveyAnswers) => void;
  onDone: () => void;
  onBack?: () => void;
}) {
  const survey = link.survey!;
  const [error, setError] = useState<string | null>(null);
  const next = () => {
    const missing = firstMissing(survey.questions, answers);
    if (missing) return setError(t('public.link.pleaseAnswer', { label: missing.label }));
    onDone();
  };
  return (
    <div>
      <LinkHeader link={link} />
      <h2 className="mb-1 font-display text-[18px] font-bold leading-tight">{service ? service.name : link.name}</h2>
      <h3 className="mb-3 text-[10px] font-extrabold uppercase tracking-[2px] text-text-dimmed">{t('public.link.aFewQuestions')}</h3>
      <SurveyForm survey={survey} answers={answers} onChange={(a) => { setError(null); onChange(a); }} />
      {error && (
        <p role="alert" className="mt-4 rounded-xl border border-danger/25 bg-danger/10 px-3.5 py-2.5 text-[14px] font-semibold text-danger">
          {error}
        </p>
      )}
      <div className="mt-5 space-y-2">
        <Button block onClick={next}>
          {t('public.link.chooseTime')}
        </Button>
        {onBack && (
          <Button block variant="ghost" onClick={onBack}>
            {t('public.link.changeService')}
          </Button>
        )}
      </div>
    </div>
  );
}

function ServiceStep({ link, onPick }: { link: PublicLinkPage; onPick: (s: PublicService) => void }) {
  const [openId, setOpenId] = useState<string | null>(null);
  if (link.displayStyle === 'CATALOG') {
    const open = link.services.find((s) => s.id === openId);
    if (open) return <ServiceDetail service={open} onBook={() => onPick(open)} onBack={() => setOpenId(null)} />;
    return (
      <div>
        <LinkHeader link={link} />
        <h2 className="mb-3 text-[10px] font-extrabold uppercase tracking-[2px] text-text-dimmed">{t('public.link.chooseService')}</h2>
        <CatalogGrid services={link.services} onOpen={(s) => setOpenId(s.id)} />
      </div>
    );
  }
  return (
    <div>
      <LinkHeader link={link} />
      <h2 className="mb-3 text-[10px] font-extrabold uppercase tracking-[2px] text-text-dimmed">{t('public.link.chooseService')}</h2>
      <ul className="space-y-3">
        {link.services.map((service) => (
          <li key={service.id}>
            <button
              type="button"
              onClick={() => onPick(service)}
              className="flex w-full items-center gap-3.5 rounded-2xl border border-hud-border bg-card-bg p-4 text-left transition-colors hover:border-brand/60 active:bg-hover"
            >
              <span className="min-w-0 flex-1">
                <span className="block font-display text-[16px] font-bold leading-tight">{service.name}</span>
                {service.description && <span className="mt-0.5 line-clamp-2 block text-[13px] text-text-dimmed">{service.description}</span>}
                <ServiceFacts service={service} />
              </span>
              <span className="material-symbols-outlined text-text-dimmed">chevron_right</span>
            </button>
          </li>
        ))}
      </ul>
    </div>
  );
}

/** Her points and the next reward. Only her personal link carries this; a group link never does. */
function LoyaltyCard({ loyalty }: { loyalty: PublicLoyalty }) {
  const next = loyalty.nextReward;
  return (
    <div className="mb-3 flex items-center gap-3 rounded-2xl border border-brand/30 bg-brand/10 px-4 py-3" role="status" aria-label={t('public.link.loyaltyLabel')}>
      <span className="material-symbols-outlined text-[24px] text-brand">loyalty</span>
      <div className="min-w-0 flex-1">
        <div className="text-[15px] font-bold">
          {t('public.link.youHavePoints', { count: loyalty.points })}
        </div>
        <div className="text-[13px] text-text-dimmed">
          {next ? t('public.link.pointsToGo', { count: next.pointsToGo, reward: next.name }) : t('public.link.usePoints')}
        </div>
      </div>
    </div>
  );
}

function LinkHeader({ link }: { link: PublicLinkPage }) {
  return (
    <div className="mb-5">
      {link.personal && link.prefill?.fullName && (
        <p className="mb-2 text-[14px] text-text-dimmed">{t('public.link.madeForYou', { name: link.prefill.fullName.split(' ')[0] })}</p>
      )}
      {link.personal && link.loyalty && <LoyaltyCard loyalty={link.loyalty} />}
      {link.bookingIntro && <p className="mb-3 whitespace-pre-line text-[15px] leading-relaxed text-text-dimmed">{link.bookingIntro}</p>}
      {link.description && <p className="whitespace-pre-line text-[14px] text-text-dimmed">{link.description}</p>}
    </div>
  );
}

function Picker({
  link,
  service,
  answers,
  onAnswers,
  onChangeService,
  staff,
  onChangeStaff,
  onBooked,
}: {
  link: PublicLinkPage;
  service: PublicService | null;
  answers: SurveyAnswers;
  onAnswers: (next: SurveyAnswers) => void;
  onChangeService?: () => void;
  /** The staff member she chose; null for anyone free. */
  staff: PublicStaff | null;
  onChangeStaff?: () => void;
  onBooked: (b: PublicAppointment) => void;
}) {
  const today = todayKey();
  const lastBookable = addDays(today, link.maxAdvanceDays);
  const [month, setMonth] = useState<DayKey>(monthStart(today));
  const [day, setDay] = useState<DayKey | null>(null);
  const [slot, setSlot] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);

  const from = month > today ? month : today;
  const to = monthEnd(month) < lastBookable ? monthEnd(month) : lastBookable;
  const availability = useAsync(
    () => getAvailability(link.slug, service?.id, from, to, staff?.id),
    `${link.slug}:${service?.id ?? ''}:${staff?.id ?? ''}:${from}:${to}`,
  );

  const days = availability.data?.days;
  const freeDays = useMemo(() => new Set(Object.entries(days ?? {}).filter(([, times]) => times.length > 0).map(([d]) => d)), [days]);
  const times = day ? (days?.[day] ?? []) : [];
  const ends = useMemo(() => {
    const map = new Map<string, string>();
    for (const list of Object.values(availability.data?.slots ?? {})) for (const s of list) map.set(s.startAt, s.endAt);
    return map;
  }, [availability.data]);
  const showLocal = visitorZoneDiffers();
  const zone = visitorZone();

  const changeMonth = (next: DayKey) => {
    setMonth(next);
    setDay(null);
    setNotice(null);
  };

  const noTimesThisMonth = availability.data && freeDays.size === 0;

  return (
    <div>
      <LinkHeader link={link} />
      <div className="mb-5 flex items-center gap-3.5 rounded-2xl border border-hud-border bg-card-bg p-4">
        <div className="min-w-0 flex-1">
          <h2 className="font-display text-[18px] font-bold leading-tight">{service ? service.name : link.name}</h2>
          {service?.description && <p className="mt-0.5 text-[13px] text-text-dimmed">{service.description}</p>}
          {service ? (
            <ServiceFacts service={service} />
          ) : (
            link.timeOnlyDurationMinutes && (
              <p className="mt-1 text-[13px] font-semibold">{formatDuration(link.timeOnlyDurationMinutes)}</p>
            )
          )}
        </div>
        {onChangeService && (
          <button type="button" onClick={onChangeService} className="shrink-0 text-[13px] font-semibold text-brand">
            {t('common.change')}
          </button>
        )}
      </div>
      {onChangeStaff && (
        <div className="-mt-3 mb-5 flex items-center justify-between gap-3 px-1 text-[14px]">
          <span className="flex items-center gap-2">
            {staff && <span className="h-2.5 w-2.5 rounded-full" style={{ backgroundColor: staff.color }} />}
            <span>{staff ? t('public.link.withStaff', { name: staff.name }) : t('public.link.withAnyone')}</span>
          </span>
          <button type="button" onClick={onChangeStaff} className="text-[13px] font-semibold text-brand">
            {t('common.change')}
          </button>
        </div>
      )}

      {notice && (
        <p role="alert" className="mb-4 rounded-xl border border-warning/30 bg-warning/10 px-3.5 py-2.5 text-[14px] font-semibold text-warning">
          {notice}
        </p>
      )}

      <MonthCalendar
        month={month}
        freeDays={freeDays}
        selected={day}
        today={today}
        lastBookable={lastBookable}
        loading={availability.loading}
        onSelect={(d) => {
          setDay(d);
          setNotice(null);
        }}
        onMonthChange={changeMonth}
      />

      <p className="mt-2.5 px-1 text-[12px] text-text-dimmed">{t('public.picker.timesIn', { city: zoneCity(), zone: businessTimeZone() })}</p>

      {availability.error && <ErrorNotice message={availability.error} onRetry={availability.reload} />}
      {availability.loading && !availability.data && <Spinner />}
      {noTimesThisMonth && !day && (
        <p className="mt-4 rounded-xl bg-hover px-4 py-3 text-center text-[14px] text-text-dimmed">{t('public.picker.noTimesMonth')}</p>
      )}
      {!day && freeDays.size > 0 && <p className="mt-4 text-center text-[14px] text-text-dimmed">{t('public.picker.pickDay')}</p>}

      {day && (
        <section className="mt-5" aria-label={t('public.link.chooseTime')}>
          <h3 className="mb-3 font-display text-[15px] font-bold">{formatDay(day, 'EEEE, d MMMM')}</h3>
          <div className={`grid gap-2.5 ${ends.size > 0 ? 'grid-cols-2' : 'grid-cols-3'}`}>
            {times.map((iso) => (
              <button
                key={iso}
                type="button"
                onClick={() => setSlot(iso)}
                className="flex min-h-12 flex-col items-center justify-center rounded-xl border border-hud-border bg-card-bg px-2 py-2 text-[15px] font-bold transition-colors hover:border-brand hover:text-brand active:bg-hover"
              >
                <span>
                  {formatTime(iso)}
                  {ends.get(iso) && <span className="font-semibold text-text-dimmed"> – {formatTime(ends.get(iso)!)}</span>}
                </span>
                {showLocal && <span className="text-[11px] font-medium text-text-dimmed">{t('public.picker.yourTime', { time: formatIn(iso, 'HH:mm', zone) })}</span>}
              </button>
            ))}
          </div>
          {times.length === 0 && <p className="text-[14px] text-text-dimmed">{t('public.picker.noTimesDay')}</p>}
        </section>
      )}

      {slot && (
        <BookingForm
          link={link}
          service={service}
          answers={answers}
          onAnswers={onAnswers}
          startAt={slot}
          staffId={staff?.id}
          onClose={() => setSlot(null)}
          onBooked={onBooked}
          onTaken={(message) => {
            setSlot(null);
            setNotice(t('public.picker.upToDate', { message }));
            availability.reload();
          }}
        />
      )}
    </div>
  );
}

function Confirmation({ booking }: { booking: PublicAppointment }) {
  const business = usePublicBusiness();
  const link = `${window.location.origin}/cancel/${booking.cancelToken}`;
  return (
    <div className="text-center">
      <span className="mx-auto flex h-16 w-16 items-center justify-center rounded-full bg-success/15 text-success">
        <span className="material-symbols-outlined text-[36px]">check_circle</span>
      </span>
      <h2 className="mt-4 font-display text-[22px] font-extrabold">{t('public.done.title')}</h2>
      <p className="mt-1 text-[14px] text-text-dimmed">
        {t('public.done.seeYou', { date: formatIn(booking.startAt, 'EEEE d MMMM'), time: formatTime(booking.startAt), name: booking.fullName.split(' ')[0] })}
      </p>

      <div className="mt-5 text-left">
        <BookingSummary booking={booking} />
      </div>

      {booking.cancelToken === 'demo' ? (
        <div className="mt-5 rounded-2xl border border-brand/30 bg-brand/10 p-4 text-[14px]">
          <p>{t('demo.doneNote')}</p>
          <Link to="/#join" className="mt-3 inline-block rounded-xl bg-brand px-4 py-2.5 text-[14px] font-bold text-on-brand">
            {t('demo.doneCta')}
          </Link>
        </div>
      ) : (
      <div className="mt-5 rounded-2xl border border-hud-border bg-card-bg p-4 text-[14px]">
        <p className="font-semibold">{t('public.done.needCancel')}</p>
        <p className="mt-1 text-text-dimmed">{t('public.done.saveLink')}</p>
        <div className="mt-3 flex flex-wrap items-center justify-center gap-2">
          <Link to={`/cancel/${booking.cancelToken}`} className="rounded-xl border border-hud-border px-3 py-2 text-[13px] font-semibold hover:bg-hover">
            {t('public.done.openCancel')}
          </Link>
          <CopyButton text={link} />
        </div>
      </div>
      )}

      {(business.contactPhone || business.instagramHandle) && (
        <div className="mt-5 text-[13px] text-text-dimmed">
          <p className="mb-1.5">{t('public.questionsReach', { business: business.name })}</p>
          <ContactLine business={business} />
        </div>
      )}
      <Link to={businessHome(business)} className="mt-6 inline-block text-[14px] font-semibold text-brand">
        {t('public.backToStart')}
      </Link>
    </div>
  );
}
