import { useState } from 'react';
import { copyText } from '../../lib/clipboard';
import Button from './Button';
import { t } from '../../i18n';

export default function CopyButton({ text, label = t('common.copyLink'), small = true }: { text: string; label?: string; small?: boolean }) {
  const [copied, setCopied] = useState(false);
  return (
    <Button
      variant="soft"
      small={small}
      onClick={async () => {
        if (await copyText(text)) {
          setCopied(true);
          window.setTimeout(() => setCopied(false), 1800);
        }
      }}
    >
      <span className="material-symbols-outlined text-[16px] leading-none">{copied ? 'check' : 'content_copy'}</span>
      {copied ? t('o.copied') : label}
    </Button>
  );
}
