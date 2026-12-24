import Button from './Button';
import { t } from '../../i18n';

/** A friendly error with an optional retry. */
export default function ErrorNotice({ message, onRetry }: { message: string; onRetry?: () => void }) {
  return (
    <div role="alert" className="m-4 rounded-xl border border-danger/25 bg-danger/10 p-4 text-[14px]">
      <p className="font-semibold text-danger">{message}</p>
      {onRetry && (
        <Button variant="soft" small className="mt-3" onClick={onRetry}>
          {t('common.tryAgain')}
        </Button>
      )}
    </div>
  );
}
