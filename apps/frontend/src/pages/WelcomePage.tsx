import { useCallback, useEffect, useRef, useState } from 'react';
import { Link } from 'react-router-dom';
import { getMe } from '../api/owner';
import LanguageSwitcher from '../components/ui/LanguageSwitcher';
import { useAsync } from '../hooks/useAsync';
import { currentLang, t } from '../i18n';

/** One feature of the app: its picture (taken from the app itself, in each language) and what it does. */
interface Slide {
  key: string;
  icon: string;
  /** A phone screenshot, shown in a phone frame. */
  phone?: boolean;
}

const SLIDES: Slide[] = [
  { key: 'calendar', icon: 'calendar_month' },
  { key: 'booking', icon: 'touch_app', phone: true },
  { key: 'services', icon: 'content_cut' },
  { key: 'clients', icon: 'group' },
  { key: 'reminders', icon: 'notifications_active' },
  { key: 'hours', icon: 'schedule' },
];

const BUSINESSES = ['braids', 'hair', 'nails', 'barber', 'beauty', 'lashes', 'massage', 'tattoo', 'physio', 'lessons'];

const STEPS = [
  { key: 'business', icon: 'storefront', to: '/settings' },
  { key: 'services', icon: 'content_cut', to: '/services' },
  { key: 'hours', icon: 'schedule', to: '/availability' },
  { key: 'share', icon: 'share', to: '/settings' },
];

const AUTOPLAY_MS = 6000;

/** The carousel: swipe or the arrows to move, it turns by itself until someone touches it. */
function Tour() {
  const lang = currentLang();
  const track = useRef<HTMLDivElement>(null);
  const [index, setIndex] = useState(0);
  const [paused, setPaused] = useState(false);

  const go = useCallback((next: number) => {
    const el = track.current;
    if (!el) return;
    const i = (next + SLIDES.length) % SLIDES.length;
    el.scrollTo({ left: i * el.clientWidth, behavior: 'smooth' });
  }, []);

  useEffect(() => {
    if (paused) return;
    const id = window.setInterval(() => go(index + 1), AUTOPLAY_MS);
    return () => window.clearInterval(id);
  }, [go, index, paused]);

  const onScroll = () => {
    const el = track.current;
    if (el) setIndex(Math.round(el.scrollLeft / el.clientWidth));
  };

  return (
    <div
      className="relative"
      onMouseEnter={() => setPaused(true)}
      onMouseLeave={() => setPaused(false)}
      onTouchStart={() => setPaused(true)}
      onKeyDown={(e) => {
        if (e.key === 'ArrowRight') go(index + 1);
        if (e.key === 'ArrowLeft') go(index - 1);
      }}
    >
      <div
        ref={track}
        onScroll={onScroll}
        tabIndex={0}
        aria-roledescription="carousel"
        aria-label={t('welcome.tourLabel')}
        className="flex snap-x snap-mandatory overflow-x-auto rounded-[28px] outline-none [scrollbar-width:none] [&::-webkit-scrollbar]:hidden"
      >
        {SLIDES.map((s, i) => (
          <section
            key={s.key}
            aria-roledescription="slide"
            aria-label={t('welcome.slideOf', { current: i + 1, total: SLIDES.length })}
            className="grid w-full shrink-0 snap-center gap-6 rounded-[28px] border border-hud-border bg-card-bg p-5 md:grid-cols-[1fr_1.6fr] md:items-center md:p-8"
          >
            <div className="order-2 md:order-1">
              <div className="mb-4 flex h-12 w-12 items-center justify-center rounded-2xl bg-brand/10 text-brand">
                <span className="material-symbols-outlined text-[26px]">{s.icon}</span>
              </div>
              <div className="text-[11px] font-extrabold uppercase tracking-[2px] text-brand">
                {i + 1} / {SLIDES.length}
              </div>
              <h3 className="mt-1 font-display text-2xl font-extrabold leading-tight md:text-[28px]">{t(`welcome.slides.${s.key}.title`)}</h3>
              <p className="mt-3 text-[15px] leading-relaxed text-text-dimmed">{t(`welcome.slides.${s.key}.text`)}</p>
            </div>
            <div className="order-1 flex items-center justify-center overflow-hidden rounded-2xl bg-gradient-to-br from-brand/25 via-brand/10 to-transparent p-3 md:order-2 md:p-5">
              {s.phone ? (
                <div className="h-[300px] overflow-hidden rounded-[26px] border-[6px] border-[#14111a] bg-[#14111a] shadow-xl md:h-[380px]">
                  <img src={`/tour/${lang}/${s.key}.jpg`} alt="" loading={i < 2 ? 'eager' : 'lazy'} className="h-full w-auto rounded-[20px]" />
                </div>
              ) : (
                <img
                  src={`/tour/${lang}/${s.key}.jpg`}
                  alt=""
                  loading={i < 2 ? 'eager' : 'lazy'}
                  className="aspect-[16/10] w-full rounded-xl border border-hud-border object-cover object-left-top shadow-xl"
                />
              )}
            </div>
          </section>
        ))}
      </div>

      <div className="mt-5 flex items-center justify-center gap-4">
        <button onClick={() => go(index - 1)} aria-label={t('welcome.previous')} className="flex h-10 w-10 items-center justify-center rounded-full border border-hud-border bg-card-bg hover:bg-hover">
          <span className="material-symbols-outlined">chevron_left</span>
        </button>
        <div className="flex gap-2">
          {SLIDES.map((s, i) => (
            <button
              key={s.key}
              onClick={() => go(i)}
              aria-label={t(`welcome.slides.${s.key}.title`)}
              aria-current={i === index}
              className={`h-2.5 rounded-full transition-all ${i === index ? 'w-8 bg-brand' : 'w-2.5 bg-hud-border hover:bg-text-dimmed'}`}
            />
          ))}
        </div>
        <button onClick={() => go(index + 1)} aria-label={t('welcome.next')} className="flex h-10 w-10 items-center justify-center rounded-full border border-hud-border bg-card-bg hover:bg-hover">
          <span className="material-symbols-outlined">chevron_right</span>
        </button>
      </div>
    </div>
  );
}

/**
 * The first page a new owner sees: what the app is, what it does (a tour with pictures of the app itself) and the
 * first four things to set up. She can come back to it from Settings → Account.
 */
export default function WelcomePage() {
  const me = useAsync(getMe, 'me');
  const business = me.data?.business?.name;

  return (
    <div className="min-h-dvh overflow-x-hidden bg-main-bg text-text-main">
      <header className="sticky top-0 z-10 border-b border-hud-border bg-main-bg/85 backdrop-blur">
        <div className="mx-auto flex h-16 max-w-[1100px] items-center justify-between px-5">
          <span className="font-display text-xl font-extrabold text-brand">Miss Laura</span>
          <div className="flex items-center gap-2">
            <LanguageSwitcher />
            <Link to="/" className="rounded-full bg-brand px-4 py-2 text-[14px] font-bold text-on-brand hover:opacity-90">
              {t('welcome.openPanel')}
            </Link>
          </div>
        </div>
      </header>

      <main className="mx-auto max-w-[1100px] px-5 pb-20">
        <section className="relative py-14 text-center md:py-20">
          <div aria-hidden className="pointer-events-none absolute left-1/2 top-0 -z-0 h-[420px] w-[720px] -translate-x-1/2 rounded-full bg-brand/15 blur-3xl" />
          <div className="relative">
            <span className="inline-flex items-center gap-1.5 rounded-full border border-brand/30 bg-brand/10 px-3 py-1 text-[12px] font-bold text-brand">
              <span className="material-symbols-outlined text-[16px]">waving_hand</span>
              {t('welcome.badge')}
            </span>
            <h1 className="mx-auto mt-5 max-w-[760px] font-display text-4xl font-extrabold leading-[1.1] md:text-[56px]">
              {business ? t('welcome.titleNamed', { business }) : t('welcome.title')}
            </h1>
            <p className="mx-auto mt-5 max-w-[620px] text-[17px] leading-relaxed text-text-dimmed">{t('welcome.subtitle')}</p>
            <div className="mt-8 flex flex-wrap justify-center gap-3">
              <a href="#tour" className="rounded-2xl bg-brand px-6 py-3.5 text-[15px] font-bold text-on-brand shadow-lg shadow-brand/25 hover:opacity-90">
                {t('welcome.seeHow')}
              </a>
              <a href="#start" className="rounded-2xl border border-hud-border bg-card-bg px-6 py-3.5 text-[15px] font-bold hover:bg-hover">
                {t('welcome.firstSteps')}
              </a>
            </div>
          </div>
        </section>

        <section id="tour" className="scroll-mt-24">
          <h2 className="mb-6 text-center font-display text-3xl font-extrabold">{t('welcome.tourTitle')}</h2>
          <Tour />
        </section>

        <section className="mt-20 text-center">
          <h2 className="font-display text-3xl font-extrabold">{t('welcome.forWhoTitle')}</h2>
          <p className="mx-auto mt-3 max-w-[620px] text-[15px] leading-relaxed text-text-dimmed">{t('welcome.forWhoText')}</p>
          <div className="mx-auto mt-6 flex max-w-[820px] flex-wrap justify-center gap-2">
            {BUSINESSES.map((b) => (
              <span key={b} className="rounded-full border border-hud-border bg-card-bg px-4 py-2 text-[14px] font-semibold">
                {t(`welcome.businesses.${b}`)}
              </span>
            ))}
          </div>
        </section>

        <section id="start" className="mt-20 scroll-mt-24">
          <h2 className="text-center font-display text-3xl font-extrabold">{t('welcome.stepsTitle')}</h2>
          <p className="mx-auto mt-3 max-w-[620px] text-center text-[15px] leading-relaxed text-text-dimmed">{t('welcome.stepsText')}</p>
          <ol className="mt-8 grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
            {STEPS.map((s, i) => (
              <li key={s.key}>
                <Link to={s.to} className="group flex h-full flex-col rounded-3xl border border-hud-border bg-card-bg p-5 transition hover:-translate-y-0.5 hover:border-brand/40 hover:shadow-lg">
                  <div className="flex items-center justify-between">
                    <span className="flex h-11 w-11 items-center justify-center rounded-2xl bg-brand/10 text-brand">
                      <span className="material-symbols-outlined">{s.icon}</span>
                    </span>
                    <span className="font-display text-3xl font-extrabold text-hud-border">{i + 1}</span>
                  </div>
                  <h3 className="mt-4 text-[16px] font-extrabold">{t(`welcome.steps.${s.key}.title`)}</h3>
                  <p className="mt-1.5 flex-1 text-[13px] leading-relaxed text-text-dimmed">{t(`welcome.steps.${s.key}.text`)}</p>
                  <span className="mt-4 inline-flex items-center gap-1 text-[13px] font-bold text-brand">
                    {t('welcome.open')}
                    <span className="material-symbols-outlined text-[18px] transition group-hover:translate-x-0.5">arrow_forward</span>
                  </span>
                </Link>
              </li>
            ))}
          </ol>
        </section>

        <section className="mt-20 rounded-[32px] bg-brand px-6 py-12 text-center text-on-brand">
          <h2 className="font-display text-3xl font-extrabold">{t('welcome.readyTitle')}</h2>
          <p className="mx-auto mt-3 max-w-[560px] text-[15px] leading-relaxed opacity-90">{t('welcome.readyText')}</p>
          <Link to="/" className="mt-7 inline-block rounded-2xl bg-on-brand px-7 py-3.5 text-[15px] font-bold text-brand hover:opacity-90">
            {t('welcome.openPanel')}
          </Link>
        </section>
      </main>
    </div>
  );
}
