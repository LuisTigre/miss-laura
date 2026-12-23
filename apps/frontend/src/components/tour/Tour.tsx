import { useCallback, useEffect, useRef, useState } from 'react';
import { currentLang, t } from '../../i18n';
import { SLIDES } from './slides';


const AUTOPLAY_MS = 6000;

/** The carousel: swipe or the arrows to move, it turns by itself until someone touches it. */
export default function Tour() {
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
