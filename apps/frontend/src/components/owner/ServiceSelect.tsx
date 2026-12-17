import { useEffect, useRef, useState } from 'react';
import type { OwnerService } from '../../api/types';
import { formatMoney } from '../../lib/money';
import { formatDuration } from '../../lib/time';
import { inputClass } from '../ui/classes';

interface ServiceSelectProps {
  services: OwnerService[];
  value: string;
  onChange: (serviceId: string) => void;
}

function ServiceSummary({ service }: { service: OwnerService }) {
  return (
    <>
      <span className="h-8 w-1.5 shrink-0 rounded-full" style={{ backgroundColor: service.color }} aria-hidden />
      <span className="min-w-0 flex-1">
        <span className="block truncate text-[15px] font-semibold">{service.name}</span>
        <span className="block text-[12px] text-text-dimmed">
          {formatDuration(service.durationMinutes)} · {formatMoney(service.priceCents, service.currency)}
        </span>
      </span>
    </>
  );
}

/** A dropdown for picking one service. The list opens under the field, scrolls on its own, and closes on pick. */
export default function ServiceSelect({ services, value, onChange }: ServiceSelectProps) {
  const [open, setOpen] = useState(false);
  const [filter, setFilter] = useState('');
  const root = useRef<HTMLDivElement>(null);
  const selected = services.find((s) => s.id === value) ?? services[0];

  useEffect(() => {
    if (!open) return;
    const onPointerDown = (e: PointerEvent) => {
      if (root.current && !root.current.contains(e.target as Node)) setOpen(false);
    };
    document.addEventListener('pointerdown', onPointerDown);
    return () => document.removeEventListener('pointerdown', onPointerDown);
  }, [open]);

  const close = () => {
    setOpen(false);
    setFilter('');
  };

  const needle = filter.trim().toLowerCase();
  const visible = needle ? services.filter((s) => s.name.toLowerCase().includes(needle)) : services;

  return (
    <div
      ref={root}
      className="relative"
      onKeyDown={(e) => {
        if (e.key === 'Escape' && open) {
          // Only the dropdown closes, not the sheet around it.
          e.stopPropagation();
          close();
        }
      }}
    >
      <button
        type="button"
        aria-haspopup="listbox"
        aria-expanded={open}
        aria-label={`Service: ${selected.name}`}
        onClick={() => (open ? close() : setOpen(true))}
        className={`${inputClass} flex items-center gap-3 text-left`}
      >
        <ServiceSummary service={selected} />
        <span className="material-symbols-outlined shrink-0 text-text-dimmed" aria-hidden>
          {open ? 'expand_less' : 'expand_more'}
        </span>
      </button>

      {open && (
        <div className="absolute inset-x-0 top-full z-20 mt-1.5 overflow-hidden rounded-xl border border-hud-border bg-elevated shadow-[var(--shadow-sheet)]">
          {services.length > 8 && (
            <div className="border-b border-hud-border p-2">
              <input
                className={inputClass}
                placeholder="Search services"
                aria-label="Search services"
                value={filter}
                onChange={(e) => setFilter(e.target.value)}
                autoComplete="off"
              />
            </div>
          )}
          <ul role="listbox" aria-label="Service" className="max-h-60 overflow-y-auto overscroll-contain">
            {visible.map((s) => (
              <li key={s.id} role="option" aria-selected={s.id === selected.id}>
                <button
                  type="button"
                  onClick={() => {
                    onChange(s.id);
                    close();
                  }}
                  className={`flex w-full items-center gap-3 px-3.5 py-2.5 text-left transition-colors ${
                    s.id === selected.id ? 'bg-brand/10' : 'hover:bg-hover'
                  }`}
                >
                  <ServiceSummary service={s} />
                  {s.id === selected.id && <span className="material-symbols-outlined shrink-0 text-brand">check</span>}
                </button>
              </li>
            ))}
            {visible.length === 0 && <li className="px-3.5 py-3 text-[13px] text-text-dimmed">No services found.</li>}
          </ul>
        </div>
      )}
    </div>
  );
}
