import { useState } from 'react';
import { Link } from 'react-router-dom';
import { listServices, reorderServices } from '../../api/owner';
import type { OwnerService } from '../../api/types';
import ServiceSheet from '../../components/owner/ServiceSheet';
import { bookingLink } from '../../lib/links';
import CopyButton from '../../components/ui/CopyButton';
import EmptyState from '../../components/ui/EmptyState';
import ErrorNotice from '../../components/ui/ErrorNotice';
import Spinner from '../../components/ui/Spinner';
import { useHeaderAction } from '../../contexts/HeaderActionsContext';
import { useAsync } from '../../hooks/useAsync';
import { errorMessage } from '../../lib/errors';
import { formatMoney } from '../../lib/money';
import { formatDuration } from '../../lib/time';

export default function ServicesPage() {
  const data = useAsync(listServices, 'owner-services');
  const [editing, setEditing] = useState<OwnerService | 'new' | null>(null);
  const [order, setOrder] = useState<OwnerService[] | null>(null);
  const [error, setError] = useState<string | null>(null);

  useHeaderAction('New service', () => setEditing('new'));

  const services = order ?? data.data ?? [];

  const move = async (index: number, direction: -1 | 1) => {
    const next = [...services];
    const target = index + direction;
    if (target < 0 || target >= next.length) return;
    [next[index], next[target]] = [next[target], next[index]];
    setOrder(next);
    setError(null);
    try {
      await reorderServices(next.map((s) => s.id));
      data.reload();
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setOrder(null);
    }
  };

  return (
    <div className="mx-auto w-full max-w-3xl">
      <div className="flex items-center justify-between gap-3 border-b border-hud-border px-4 py-3">
        <div className="min-w-0">
          <div className="text-[14px] font-bold">Your booking link</div>
          <div className="truncate text-[12px] text-text-dimmed">{bookingLink()}</div>
        </div>
        <CopyButton text={bookingLink()} label="Copy" />
      </div>

      <div className="flex items-center justify-between gap-3 border-b border-hud-border px-4 py-3">
        <div className="min-w-0">
          <div className="text-[14px] font-bold">Importar serviços</div>
          <div className="text-[12px] text-text-dimmed">Adicione vários serviços de uma só vez a partir de um ficheiro CSV ou XLSX.</div>
        </div>
        <Link
          to="/services/import"
          className="inline-flex h-9 shrink-0 items-center justify-center gap-1.5 rounded-xl border border-hud-border bg-hover px-3 text-[13px] font-bold text-text-main hover:bg-hud-border"
        >
          <span className="material-symbols-outlined text-[18px]">upload_file</span>
          Importar
        </Link>
      </div>

      {data.error && <ErrorNotice message={data.error} onRetry={data.reload} />}
      {error && <ErrorNotice message={error} />}
      {data.loading && !data.data && <Spinner />}
      {data.data && services.length === 0 && (
        <EmptyState icon="content_cut" title="No services yet">
          Add what you offer, with its duration and price. Use the + at the top.
        </EmptyState>
      )}

      <ul>
        {services.map((service, index) => (
          <li key={service.id} className="flex items-center gap-1 border-b border-hud-border pl-4 pr-2">
            <button type="button" onClick={() => setEditing(service)} className="flex min-w-0 flex-1 items-center gap-3 py-3 text-left">
              <span className="h-10 w-1.5 shrink-0 rounded-full" style={{ backgroundColor: service.color }} aria-hidden />
              <span className={`min-w-0 flex-1 ${service.active ? '' : 'opacity-55'}`}>
                <span className="block truncate text-[15px] font-semibold">{service.name}</span>
                <span className="block text-[12px] text-text-dimmed">
                  {formatDuration(service.durationMinutes)} · {formatMoney(service.priceCents, service.currency)}
                  {service.depositCents > 0 && ` · ${formatMoney(service.depositCents, service.currency)} deposit`}
                  {!service.active && ' · Hidden'}
                </span>
              </span>
            </button>
            <div className="flex shrink-0 items-center">
              <button
                type="button"
                aria-label={`Move ${service.name} up`}
                disabled={index === 0}
                onClick={() => move(index, -1)}
                className="flex h-9 w-9 items-center justify-center rounded-full text-text-dimmed hover:bg-hover hover:text-text-main disabled:opacity-25"
              >
                <span className="material-symbols-outlined text-[20px]">arrow_upward</span>
              </button>
              <button
                type="button"
                aria-label={`Move ${service.name} down`}
                disabled={index === services.length - 1}
                onClick={() => move(index, 1)}
                className="flex h-9 w-9 items-center justify-center rounded-full text-text-dimmed hover:bg-hover hover:text-text-main disabled:opacity-25"
              >
                <span className="material-symbols-outlined text-[20px]">arrow_downward</span>
              </button>
            </div>
          </li>
        ))}
      </ul>

      {editing && (
        <ServiceSheet
          service={editing === 'new' ? undefined : editing}
          onClose={() => setEditing(null)}
          onSaved={() => {
            setEditing(null);
            data.reload();
          }}
        />
      )}
    </div>
  );
}
