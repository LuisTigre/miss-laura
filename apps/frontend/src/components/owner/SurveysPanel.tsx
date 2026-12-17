import { useState } from 'react';
import { listSurveys } from '../../api/owner';
import type { Survey } from '../../api/types';
import { useAsync } from '../../hooks/useAsync';
import Button from '../ui/Button';
import EmptyState from '../ui/EmptyState';
import ErrorNotice from '../ui/ErrorNotice';
import Spinner from '../ui/Spinner';
import SurveySheet from './SurveySheet';

function questionCount(s: Survey): string {
  const n = s.questions.filter((q) => q.active).length;
  return `${n} question${n === 1 ? '' : 's'}`;
}

function usageText(s: Survey): string {
  const parts = [...s.usedBy.groups.map((g) => `Group ${g}`), ...s.usedBy.links.map((l) => `Link ${l}`)];
  if (s.usedBy.clients > 0) parts.push(`${s.usedBy.clients} client${s.usedBy.clients === 1 ? '' : 's'}`);
  if (s.usedBy.business) parts.push('Business default');
  return parts.length === 0 ? 'Not used yet' : `Used by ${parts.join(', ')}`;
}

/** The list of surveys under Settings, with a builder in a sheet. */
export default function SurveysPanel() {
  const data = useAsync(listSurveys, 'owner-surveys');
  const [editing, setEditing] = useState<Survey | 'new' | null>(null);
  const surveys = data.data ?? [];

  return (
    <div className="mx-auto w-full max-w-2xl px-4 py-4 pb-8">
      <div className="mb-3 flex items-start justify-between gap-3">
        <p className="text-[13px] text-text-dimmed">
          Questions clients answer while booking, for example about hair length. Attach a survey to a group, link or client under Form.
        </p>
        <Button small className="shrink-0" onClick={() => setEditing('new')}>
          <span className="material-symbols-outlined text-[18px]">add</span>
          New survey
        </Button>
      </div>
      {data.error && <ErrorNotice message={data.error} onRetry={data.reload} />}
      {data.loading && !data.data && <Spinner />}
      {data.data && surveys.length === 0 && (
        <EmptyState icon="quiz" title="No surveys yet">
          Create one to ask clients a few questions when they book.
        </EmptyState>
      )}
      <ul className="space-y-2">
        {surveys.map((s) => (
          <li key={s.id}>
            <button type="button" onClick={() => setEditing(s)} className="w-full rounded-2xl border border-hud-border bg-card-bg p-3.5 text-left hover:border-brand/60">
              <span className="flex items-center justify-between gap-2">
                <span className="truncate text-[15px] font-semibold">{s.name}</span>
                {!s.active && <span className="shrink-0 rounded-full bg-hover px-2 py-0.5 text-[11px] font-bold text-text-dimmed">Turned off</span>}
              </span>
              <span className="mt-0.5 block text-[12px] text-text-dimmed">
                {questionCount(s)} · {s.position === 'BEFORE_TIME' ? 'before the time' : 'after the time'}
              </span>
              <span className="mt-0.5 block text-[12px] text-text-dimmed">{usageText(s)}</span>
            </button>
          </li>
        ))}
      </ul>
      {editing && (
        <SurveySheet
          key={editing === 'new' ? 'new' : editing.id}
          survey={editing === 'new' ? undefined : editing}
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
