import { useState } from 'react';
import { inputClass } from '../ui/classes';
import Field from '../ui/Field';
import { t } from '../../i18n';
import { MAX_PASSWORD, MIN_PASSWORD } from '../../lib/password';

/** A new password, typed twice, with a button to show what was typed. */
export default function PasswordFields({
  password,
  repeat,
  onPassword,
  onRepeat,
  label = t('account.newPassword'),
}: {
  password: string;
  repeat: string;
  onPassword: (value: string) => void;
  onRepeat: (value: string) => void;
  label?: string;
}) {
  const [shown, setShown] = useState(false);
  const type = shown ? 'text' : 'password';
  return (
    <div className="space-y-4">
      <Field label={label} hint={t('account.atLeast', { count: MIN_PASSWORD })}>
        <div className="relative">
          <input
            className={`${inputClass} pr-12`}
            type={type}
            required
            autoComplete="new-password"
            minLength={MIN_PASSWORD}
            maxLength={MAX_PASSWORD}
            value={password}
            onChange={(e) => onPassword(e.target.value)}
          />
          <button
            type="button"
            onClick={() => setShown((s) => !s)}
            aria-label={shown ? t('account.hide') : t('account.show')}
            className="absolute right-2 top-1/2 flex h-9 w-9 -translate-y-1/2 items-center justify-center rounded-lg text-text-dimmed hover:bg-hover hover:text-text-main"
          >
            <span className="material-symbols-outlined text-[20px]">{shown ? 'visibility_off' : 'visibility'}</span>
          </button>
        </div>
      </Field>
      <Field label={t('account.repeatPassword')}>
        <input
          className={inputClass}
          type={type}
          required
          autoComplete="new-password"
          maxLength={MAX_PASSWORD}
          value={repeat}
          onChange={(e) => onRepeat(e.target.value)}
        />
      </Field>
    </div>
  );
}
