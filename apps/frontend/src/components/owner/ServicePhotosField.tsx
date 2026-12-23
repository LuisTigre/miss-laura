import { useRef, useState } from 'react';
import { uploadImage } from '../../api/owner';
import { prepareImage } from '../../lib/image';
import { errorMessage } from '../../lib/errors';
import Button from '../ui/Button';
import Field from '../ui/Field';
import { t } from '../../i18n';

export const MAX_SERVICE_PHOTOS = 6;

/** A small gallery for a service: add from the phone, remove, and choose the one shown on the card (the first). */
export default function ServicePhotosField({ photos, onChange }: { photos: string[]; onChange: (next: string[]) => void }) {
  const input = useRef<HTMLInputElement>(null);
  const [busy, setBusy] = useState(0);
  const [error, setError] = useState<string | null>(null);
  const room = MAX_SERVICE_PHOTOS - photos.length;

  const add = async (files: FileList | null) => {
    const picked = Array.from(files ?? []).slice(0, room);
    if (input.current) input.current.value = '';
    if (!picked.length) return;
    setError(null);
    setBusy(picked.length);
    let next = photos;
    for (const file of picked) {
      try {
        const image = await prepareImage(file, { maxWidth: 1200, maxHeight: 1200 });
        next = [...next, await uploadImage('service', image)];
        onChange(next);
      } catch (err) {
        setError(err instanceof Error && !('isAxiosError' in err) ? err.message : errorMessage(err));
      } finally {
        setBusy((n) => n - 1);
      }
    }
  };

  const remove = (url: string) => onChange(photos.filter((p) => p !== url));
  const makeFirst = (url: string) => onChange([url, ...photos.filter((p) => p !== url)]);

  return (
    <Field
      label={t('o.photosShownToClients')}
      hint={t('o.upToMaxServicePhotos', { MAX_SERVICE_PHOTOS })}
    >
      {photos.length > 0 && (
        <ul className="mb-3 grid grid-cols-3 gap-2">
          {photos.map((url, i) => (
            <li key={url} className="relative overflow-hidden rounded-xl border border-hud-border bg-sunken">
              <img src={url} alt="" className="aspect-square w-full object-cover" />
              {i === 0 ? (
                <span className="absolute left-1.5 top-1.5 rounded-full bg-brand px-2 py-0.5 text-[10px] font-bold text-on-brand">{t('o.card')}</span>
              ) : (
                <button
                  type="button"
                  onClick={() => makeFirst(url)}
                  className="absolute left-1.5 top-1.5 rounded-full bg-black/55 px-2 py-0.5 text-[10px] font-bold text-white"
                >
                  {t('o.useOnCard')}
                </button>
              )}
              <button
                type="button"
                aria-label={t('o.removePhoto')}
                onClick={() => remove(url)}
                className="absolute right-1.5 top-1.5 flex h-7 w-7 items-center justify-center rounded-full bg-black/55 text-white"
              >
                <span className="material-symbols-outlined text-[16px]">close</span>
              </button>
            </li>
          ))}
        </ul>
      )}
      <input ref={input} type="file" accept="image/*" multiple className="hidden" onChange={(e) => add(e.target.files)} />
      <Button variant="soft" disabled={busy > 0 || room <= 0} onClick={() => input.current?.click()}>
        <span className="material-symbols-outlined mr-1.5 align-[-4px] text-[18px]">add_photo_alternate</span>
        {busy > 0 ? t('o.uploadingBusy', { busy }) : room <= 0 ? t('o.galleryIsFull') : t('o.addPhotos')}
      </Button>
      {error && (
        <p role="alert" className="mt-2 text-[13px] font-semibold text-danger">
          {error}
        </p>
      )}
    </Field>
  );
}
