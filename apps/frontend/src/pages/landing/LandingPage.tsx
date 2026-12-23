import { useEffect } from 'react';
import { Link, useLocation } from 'react-router-dom';
import Tour from '../../components/tour/Tour';
import LanguageSwitcher from '../../components/ui/LanguageSwitcher';
import { useTheme } from '../../hooks/useTheme';
import { DEMOS } from '../../lib/demo';
import { PRODUCT_NAME } from '../../lib/product';
import { currentLang, t } from '../../i18n';
import SignupForm from './SignupForm';

const FEATURES = [
  { key: 'link', icon: 'link' },
  { key: 'calendar', icon: 'calendar_month' },
  { key: 'reminders', icon: 'notifications_active' },
  { key: 'clients', icon: 'group' },
  { key: 'payments', icon: 'payments' },
  { key: 'languages', icon: 'translate' },
];

const NICHES = ['braids', 'hair', 'nails', 'barber', 'beauty', 'lashes', 'massage', 'tattoo', 'physio', 'lessons', 'coaching'];

/**
 * What a visitor who is not signed in sees at the root of the site: what the platform is, who it is for, demos to try
 * and the form to ask to join. Business owners sign in from the top right.
 */
export default function LandingPage() {
  const lang = currentLang();
  const { theme, toggleTheme } = useTheme();
  const { hash } = useLocation();
  // Coming back from a demo to /#demos or /#join: go to that part of the page.
  useEffect(() => {
    if (hash) document.getElementById(hash.slice(1))?.scrollIntoView();
  }, [hash]);

  return (
    <div className="min-h-dvh overflow-x-hidden bg-main-bg text-text-main">
      <header className="sticky top-0 z-20 border-b border-hud-border bg-main-bg/85 backdrop-blur">
        <div className="mx-auto flex h-16 max-w-[1160px] items-center justify-between gap-3 px-5">
          <a href="#top" className="font-display text-xl font-extrabold text-brand">
            {PRODUCT_NAME}
          </a>
          <nav className="hidden items-center gap-6 text-[14px] font-semibold text-text-dimmed md:flex">
            <a href="#features" className="hover:text-text-main">{t('landing.nav.features')}</a>
            <a href="#demos" className="hover:text-text-main">{t('landing.nav.demos')}</a>
            <a href="#how" className="hover:text-text-main">{t('landing.nav.how')}</a>
          </nav>
          <div className="flex items-center gap-1">
            <LanguageSwitcher />
            <button onClick={toggleTheme} aria-label={t('landing.theme')} className="hidden h-10 w-10 items-center justify-center rounded-full text-text-dimmed hover:bg-hover hover:text-text-main sm:flex">
              <span className="material-symbols-outlined text-[20px]">{theme === 'dark' ? 'light_mode' : 'dark_mode'}</span>
            </button>
            <Link to="/login" className="rounded-full px-3 py-2 text-[14px] font-bold text-text-main hover:bg-hover">
              {t('landing.signIn')}
            </Link>
            <a href="#join" className="hidden rounded-full bg-brand px-4 py-2 text-[14px] font-bold text-on-brand hover:opacity-90 sm:inline-block">
              {t('landing.cta')}
            </a>
          </div>
        </div>
      </header>

      <main id="top">
        {/* Hero */}
        <section className="relative">
          <div aria-hidden className="pointer-events-none absolute left-1/2 top-[-120px] h-[520px] w-[900px] -translate-x-1/2 rounded-full bg-brand/15 blur-3xl" />
          <div className="relative mx-auto grid max-w-[1160px] items-center gap-12 px-5 py-14 md:grid-cols-[1.05fr_1fr] md:py-24">
            <div>
              <span className="inline-flex items-center gap-1.5 rounded-full border border-brand/30 bg-brand/10 px-3 py-1 text-[12px] font-bold text-brand">
                <span className="material-symbols-outlined text-[16px]">bolt</span>
                {t('landing.badge')}
              </span>
              <h1 className="mt-5 font-display text-[40px] font-extrabold leading-[1.05] md:text-[60px]">{t('landing.title')}</h1>
              <p className="mt-5 max-w-[540px] text-[17px] leading-relaxed text-text-dimmed">{t('landing.subtitle')}</p>
              <div className="mt-8 flex flex-wrap gap-3">
                <a href="#join" className="rounded-2xl bg-brand px-6 py-3.5 text-[15px] font-bold text-on-brand shadow-lg shadow-brand/25 hover:opacity-90">
                  {t('landing.cta')}
                </a>
                <a href="#demos" className="rounded-2xl border border-hud-border bg-card-bg px-6 py-3.5 text-[15px] font-bold hover:bg-hover">
                  {t('landing.tryDemo')}
                </a>
              </div>
              <ul className="mt-7 flex flex-wrap gap-x-5 gap-y-2 text-[13px] font-semibold text-text-dimmed">
                {['noApp', 'languages', 'phone'].map((k) => (
                  <li key={k} className="flex items-center gap-1.5">
                    <span className="material-symbols-outlined text-[18px] text-success">check_circle</span>
                    {t(`landing.points.${k}`)}
                  </li>
                ))}
              </ul>
            </div>
            <div className="relative mx-auto w-full max-w-[560px]">
              <img src={`/tour/${lang}/calendar.jpg`} alt="" className="w-full rounded-2xl border border-hud-border shadow-2xl" />
              <div className="absolute -bottom-8 -left-4 w-[34%] overflow-hidden rounded-[22px] border-[5px] border-[#14111a] bg-[#14111a] shadow-2xl md:-left-10">
                <img src={`/tour/${lang}/booking.jpg`} alt="" className="w-full rounded-[16px]" />
              </div>
            </div>
          </div>
        </section>

        {/* Who it is for */}
        <section className="mx-auto max-w-[1160px] px-5 py-10 text-center">
          <h2 className="font-display text-3xl font-extrabold md:text-4xl">{t('landing.forWhoTitle')}</h2>
          <p className="mx-auto mt-3 max-w-[640px] text-[15px] leading-relaxed text-text-dimmed">{t('landing.forWhoText')}</p>
          <div className="mx-auto mt-6 flex max-w-[860px] flex-wrap justify-center gap-2">
            {NICHES.map((n) => (
              <span key={n} className="rounded-full border border-hud-border bg-card-bg px-4 py-2 text-[14px] font-semibold">
                {t(`landing.types.${n}`)}
              </span>
            ))}
            <span className="rounded-full border border-dashed border-brand/50 px-4 py-2 text-[14px] font-semibold text-brand">{t('landing.andMore')}</span>
          </div>
          <p className="mx-auto mt-6 max-w-[560px] text-[15px] leading-relaxed">
            {t('landing.forWhoOther')}{' '}
            <a href="#join" className="font-bold text-brand underline-offset-4 hover:underline">
              {t('landing.cta')} →
            </a>
          </p>
        </section>

        {/* Features */}
        <section id="features" className="mx-auto max-w-[1160px] scroll-mt-20 px-5 py-16">
          <h2 className="text-center font-display text-3xl font-extrabold md:text-4xl">{t('landing.featuresTitle')}</h2>
          <div className="mt-10 grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
            {FEATURES.map((f) => (
              <div key={f.key} className="rounded-3xl border border-hud-border bg-card-bg p-6">
                <span className="flex h-12 w-12 items-center justify-center rounded-2xl bg-brand/10 text-brand">
                  <span className="material-symbols-outlined text-[26px]">{f.icon}</span>
                </span>
                <h3 className="mt-4 text-[17px] font-extrabold">{t(`landing.features.${f.key}.title`)}</h3>
                <p className="mt-1.5 text-[14px] leading-relaxed text-text-dimmed">{t(`landing.features.${f.key}.text`)}</p>
              </div>
            ))}
          </div>
          <div className="mt-14">
            <Tour />
          </div>
        </section>

        {/* Demos */}
        <section id="demos" className="scroll-mt-20 bg-card-bg/60 py-16">
          <div className="mx-auto max-w-[1160px] px-5">
            <h2 className="text-center font-display text-3xl font-extrabold md:text-4xl">{t('landing.demosTitle')}</h2>
            <p className="mx-auto mt-3 max-w-[640px] text-center text-[15px] leading-relaxed text-text-dimmed">{t('landing.demosText')}</p>
            <div className="mt-10 grid gap-4 sm:grid-cols-2 lg:grid-cols-5">
              {DEMOS.map((d) => (
                <Link
                  key={d.key}
                  to={`/demo/${d.key}`}
                  className="group flex flex-col overflow-hidden rounded-3xl border border-hud-border bg-card-bg transition hover:-translate-y-1 hover:shadow-xl"
                >
                  <div className="flex h-28 items-center justify-center" style={{ background: `linear-gradient(135deg, ${d.color}, ${d.color}99)` }}>
                    <span className="material-symbols-outlined text-[44px] text-white">{d.icon}</span>
                  </div>
                  <div className="flex flex-1 flex-col p-4">
                    <span className="text-[11px] font-extrabold uppercase tracking-[2px]" style={{ color: d.color }}>
                      {t(`landing.demoNiche.${d.key}`)}
                    </span>
                    <span className="mt-1 font-display text-[17px] font-extrabold">{d.business}</span>
                    <span className="mt-1 flex-1 text-[13px] leading-relaxed text-text-dimmed">{t(`demo.${d.key}.s1`)} · {t(`demo.${d.key}.s2`)}</span>
                    <span className="mt-3 inline-flex items-center gap-1 text-[13px] font-bold" style={{ color: d.color }}>
                      {t('landing.tryIt')}
                      <span className="material-symbols-outlined text-[18px] transition group-hover:translate-x-0.5">arrow_forward</span>
                    </span>
                  </div>
                </Link>
              ))}
            </div>
          </div>
        </section>

        {/* How to start */}
        <section id="how" className="mx-auto max-w-[1160px] scroll-mt-20 px-5 py-16">
          <h2 className="text-center font-display text-3xl font-extrabold md:text-4xl">{t('landing.howTitle')}</h2>
          <ol className="mt-10 grid gap-4 md:grid-cols-3">
            {['ask', 'invite', 'share'].map((k, i) => (
              <li key={k} className="rounded-3xl border border-hud-border bg-card-bg p-6">
                <span className="flex h-10 w-10 items-center justify-center rounded-full bg-brand font-display text-lg font-extrabold text-on-brand">{i + 1}</span>
                <h3 className="mt-4 text-[17px] font-extrabold">{t(`landing.how.${k}.title`)}</h3>
                <p className="mt-1.5 text-[14px] leading-relaxed text-text-dimmed">{t(`landing.how.${k}.text`)}</p>
              </li>
            ))}
          </ol>
        </section>

        {/* Join */}
        <section id="join" className="scroll-mt-20 px-5 pb-20">
          <div className="mx-auto grid max-w-[1160px] gap-10 rounded-[36px] bg-gradient-to-br from-brand/20 via-brand/5 to-transparent p-6 md:grid-cols-[1fr_1.2fr] md:p-12">
            <div>
              <h2 className="font-display text-3xl font-extrabold md:text-4xl">{t('landing.joinTitle')}</h2>
              <p className="mt-4 text-[16px] leading-relaxed text-text-dimmed">{t('landing.joinText')}</p>
              <ul className="mt-6 space-y-3 text-[14px]">
                {['reply', 'setup', 'address'].map((k) => (
                  <li key={k} className="flex items-start gap-2">
                    <span className="material-symbols-outlined mt-px text-[20px] text-brand">check</span>
                    {t(`landing.join.${k}`)}
                  </li>
                ))}
              </ul>
            </div>
            <SignupForm />
          </div>
        </section>
      </main>

      <footer className="border-t border-hud-border">
        <div className="mx-auto flex max-w-[1160px] flex-wrap items-center justify-between gap-3 px-5 py-6 text-[13px] text-text-dimmed">
          <span>
            © {new Date().getFullYear()} {PRODUCT_NAME}
          </span>
          <Link to="/login" className="font-semibold hover:text-text-main">
            {t('landing.ownerSignIn')}
          </Link>
        </div>
      </footer>
    </div>
  );
}
