import type { AppointmentStatus } from '../../api/types';
import { STATUS_CLASS, STATUS_LABEL } from '../../lib/status';

export default function StatusPill({ status }: { status: AppointmentStatus }) {
  return <span className={`rounded-full px-2 py-0.5 text-[11px] font-bold ${STATUS_CLASS[status]}`}>{STATUS_LABEL[status]}</span>;
}
