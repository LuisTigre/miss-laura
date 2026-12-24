import { useRef, useState } from 'react';
import { uploadImage } from '../../api/owner';
import type { BusinessProfile } from '../../api/types';
import { brandPalette, isHexColor } from '../../lib/brand';
import { prepareImage } from '../../lib/image';
import { errorMessage } from '../../lib/errors';
import Button from '../ui/Button';
import Field from '../ui/Field';
import SectionLabel from '../ui/SectionLabel';
import { inputClass } from '../ui/classes';
import { t } from '../../i18n';

const APP_BRAND = '#a8578f';

const COMMON_CURRENCIES = ['PLN', 'EUR', 'GBP', 'USD', 'CHF', 'CZK', 'SEK', 'NOK', 'DKK', 'HUF', 'RON', 'UAH', 'AOA', 'BRL'];

function currencies(current: string): string[] {
  const all = (Intl as { supportedValuesOf?: (key: string) => string[] }).supportedValuesOf?.('currency') ?? [];
  return [...new Set([current, ...COMMON_CURRENCIES, ...all])];
}

/** Pick, upload and preview one image; the address is kept only once the settings are saved. */
function ImagePicker({
  label,
  hint,
  kind,
  value,
  onChange,
  shape,
}: {
  label: string;
  hint: string;
  kind: 'logo' | 'cover';
  value: string | null;
  onChange: (url: string | null) => void;
  shape: 'square' | 'wide';
}) {
  const input = useRef<HTMLInputElement>(null);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const pick = async (file: File | undefined) => {
    if (!file) return;
    setBusy(true);
    setError(null);
    try {
      const image = await prepareImage(file, shape === 'square' ? { maxWidth: 512, maxHeight: 512, crop: 1 } : { maxWidth: 1600, maxHeight: 600, crop: 3 });
      onChange(await uploadImage(kind, image));
    } catch (err) {
      setError(err instanceof Error && !('isAxiosError' in err) ? err.message : errorMessage(err));
    } finally {
      setBusy(false);
      if (input.current) input.current.value = '';
    }
  };

  const frame = shape === 'square' ? 'h-20 w-20' : 'aspect-[3/1] w-full';
  return (
    <Field label={label} hint={hint}>
      <div className={shape === 'square' ? 'flex items-center gap-4' : 'space-y-3'}>
        <div className={`${frame} flex shrink-0 items-center justify-center overflow-hidden rounded-xl border border-dashed border-hud-border bg-sunken`}>
          {value ? (
            <img src={value} alt="" className="h-full w-full object-cover" />
          ) : (
            <span className="material-symbols-outlined text-[28px] text-text-dimmed">{shape === 'square' ? 'storefront' : 'image'}</span>
          )}
        </div>
        <div className="flex flex-wrap gap-2">
          <input ref={input} type="file" accept="image/*" className="hidden" onChange={(e) => pick(e.target.files?.[0])} />
          <Button variant="soft" disabled={busy} onClick={() => input.current?.click()}>
            {busy ? t('o.uploading') : value ? t('o.replace') : t('o.upload')}
          </Button>
          {value && !busy && (
            <Button variant="soft" onClick={() => onChange(null)}>
              {t('o.remove')}
            </Button>
          )}
        </div>
      </div>
      {error && (
        <p role="alert" className="mt-2 text-[13px] font-semibold text-danger">
          {error}
        </p>
      )}
    </Field>
  );
}

/** Colour picker, hex field and a live preview of a heading and a button in light and dark mode. */
function BrandColorField({ value, onChange }: { value: string | null; onChange: (hex: string | null) => void }) {
  const [text, setText] = useState(value ?? '');
  const shown = isHexColor(value) ? value : APP_BRAND;
  const palette = brandPalette(shown)!;

  const typed = (raw: string) => {
    const next = raw.trim().startsWith('#') ? raw.trim() : `#${raw.trim()}`;
    setText(raw);
    if (raw.trim() === '') onChange(null);
    else if (isHexColor(next)) onChange(next.toLowerCase());
  };

  return (
    <Field label={t('o.brandColour')} hint={t('o.usedForTheButtonsAnd')}>
      <div className="flex items-center gap-3">
        <input
          type="color"
          aria-label={t('o.pickTheBrandColour')}
          value={shown}
          onChange={(e) => {
            setText(e.target.value);
            onChange(e.target.value.toLowerCase());
          }}
          className="h-11 w-14 shrink-0 cursor-pointer rounded-xl border border-hud-border bg-sunken p-1"
        />
        <input className={`${inputClass} font-mono`} value={text} placeholder="#a8558c" maxLength={7} onChange={(e) => typed(e.target.value)} />
        {value && (
          <Button
            variant="soft"
            onClick={() => {
              setText('');
              onChange(null);
            }}
          >
            {t('o.reset')}
          </Button>
        )}
      </div>
      {text.trim() !== '' && !isHexColor(text.trim().startsWith('#') ? text.trim() : `#${text.trim()}`) && (
        <p className="mt-2 text-[13px] font-semibold text-danger">{t('o.useSixHexDigitsSuch')}</p>
      )}
      <div className="mt-3 grid grid-cols-2 gap-2">
        {[
          { bg: '#ffffff', fg: '#14111a', color: palette.light, on: palette.onLight, name: 'Light' },
          { bg: '#0a101d', fg: '#ffffff', color: palette.dark, on: palette.onDark, name: 'Dark' },
        ].map((mode) => (
          <div key={mode.name} className="rounded-xl border border-hud-border p-3" style={{ background: mode.bg, color: mode.fg }}>
            <div className="text-[11px] opacity-60">{mode.name} mode</div>
            <div className="font-display text-[16px] font-extrabold" style={{ color: mode.color }}>
              {t('o.yourBusiness')}
            </div>
            <span className="mt-2 inline-block rounded-lg px-3 py-1.5 text-[13px] font-bold" style={{ background: mode.color, color: mode.on }}>
              {t('o.bookNow')}
            </span>
          </div>
        ))}
      </div>
      {isHexColor(value) && (palette.light !== value || palette.dark !== value) && (
        <p className="mt-2 text-[12px] text-text-dimmed">{t('o.theColourIsAdjustedA')}</p>
      )}
    </Field>
  );
}

type Props = { profile: BusinessProfile; onChange: (next: BusinessProfile) => void };

/** Logo, cover and colour: how the booking page and the emails look. */
export function BrandFields({ profile, onChange }: Props) {
  const set = <K extends keyof BusinessProfile>(key: K, value: BusinessProfile[K]) => onChange({ ...profile, [key]: value });
  return (
    <section className="space-y-4">
      <SectionLabel>{t('o.brand')}</SectionLabel>
      <ImagePicker
        label="Logo"
        hint={t('o.squareWorksBestItIs')}
        kind="logo"
        shape="square"
        value={profile.logoUrl}
        onChange={(url) => set('logoUrl', url)}
      />
      <ImagePicker
        label={t('o.coverImage')}
        hint={t('o.aWidePictureAtThe')}
        kind="cover"
        shape="wide"
        value={profile.coverUrl}
        onChange={(url) => set('coverUrl', url)}
      />
      <BrandColorField value={profile.brandColor} onChange={(hex) => set('brandColor', hex)} />
    </section>
  );
}

/** WhatsApp and the address, shown at the bottom of the booking page. */
export function PlaceFields({ profile, onChange }: Props) {
  const set = <K extends keyof BusinessProfile>(key: K, value: BusinessProfile[K]) => onChange({ ...profile, [key]: value });
  return (
    <>
      <Field label="WhatsApp" hint={t('o.shownAsAMessageOn')}>
        <input
          className={inputClass}
          type="tel"
          inputMode="tel"
          value={profile.whatsapp ?? ''}
          placeholder="+48 600 000 000"
          onChange={(e) => set('whatsapp', e.target.value)}
        />
      </Field>
      <Field label={t('o.address')} hint={t('o.forASalonOrStudio')}>
        <input className={inputClass} value={profile.address ?? ''} maxLength={300} placeholder="ul. Półwiejska 2, 61-888 Poznań" onChange={(e) => set('address', e.target.value)} />
      </Field>
    </>
  );
}

export function CurrencyField({ profile, onChange }: Props) {
  return (
    <Field label={t('o.currencyOfNewServices')} hint={t('o.eachServiceKeepsItsOwn')}>
      <select className={inputClass} value={profile.defaultCurrency} onChange={(e) => onChange({ ...profile, defaultCurrency: e.target.value })}>
        {currencies(profile.defaultCurrency).map((code) => (
          <option key={code} value={code}>
            {code}
          </option>
        ))}
      </select>
    </Field>
  );
}
