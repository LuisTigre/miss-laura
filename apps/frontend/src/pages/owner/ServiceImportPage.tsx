import { useRef, useState, type ChangeEvent } from 'react';
import { Link } from 'react-router-dom';
import { downloadServiceImportTemplate, importServices, previewServiceImport } from '../../api/owner';
import type { ServiceImportPreview, ServiceImportResult, ServiceImportRow } from '../../api/types';
import Button from '../../components/ui/Button';
import ErrorNotice from '../../components/ui/ErrorNotice';
import Spinner from '../../components/ui/Spinner';
import { t } from '../../i18n';
import { serverText } from '../../i18n/server';
import { errorMessage } from '../../lib/errors';
import { formatMoney } from '../../lib/money';
import { formatDuration } from '../../lib/time';

const ACCEPT = '.csv,.xlsx';
const COLUMNS = [
  ['name', true, 'o.importColName'],
  ['categoria', false, 'o.importColCategory'],
  ['preco', false, 'o.importColPrice'],
  ['duracao_minutos', true, 'o.importColDuration'],
  ['descricao', false, 'o.importColDescription'],
  ['sinal', false, 'o.importColDeposit'],
  ['cor', false, 'o.importColColor'],
  ['ativo', false, 'o.importColActive'],
  ['ordem', false, 'o.importColOrder'],
] as const;

function saveBlob(blob: Blob, filename: string) {
  const url = URL.createObjectURL(blob);
  const link = document.createElement('a');
  link.href = url;
  link.download = filename;
  link.click();
  URL.revokeObjectURL(url);
}

export default function ServiceImportPage() {
  const input = useRef<HTMLInputElement>(null);
  const [file, setFile] = useState<File | null>(null);
  const [preview, setPreview] = useState<ServiceImportPreview | null>(null);
  const [result, setResult] = useState<ServiceImportResult | null>(null);
  const [busy, setBusy] = useState<'preview' | 'import' | null>(null);
  const [error, setError] = useState<string | null>(null);

  const reset = () => {
    setFile(null);
    setPreview(null);
    setResult(null);
    setError(null);
    if (input.current) input.current.value = '';
  };

  const choose = async (event: ChangeEvent<HTMLInputElement>) => {
    const chosen = event.target.files?.[0];
    if (!chosen) return;
    setFile(chosen);
    setPreview(null);
    setResult(null);
    setError(null);
    setBusy('preview');
    try {
      setPreview(await previewServiceImport(chosen));
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setBusy(null);
    }
  };

  const confirm = async () => {
    if (!file) return;
    setBusy('import');
    setError(null);
    try {
      setResult(await importServices(file));
      setPreview(null);
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setBusy(null);
    }
  };

  const downloadTemplate = async () => {
    setError(null);
    try {
      saveBlob(await downloadServiceImportTemplate(), 'modelo-servicos.csv');
    } catch (err) {
      setError(errorMessage(err));
    }
  };

  return (
    <div className="mx-auto w-full max-w-5xl pb-8">
      <div className="flex items-center gap-2 border-b border-hud-border px-4 py-3">
        <Link to="/services" aria-label={t('o.backToServices')} className="flex h-9 w-9 items-center justify-center rounded-full text-text-dimmed hover:bg-hover hover:text-text-main">
          <span className="material-symbols-outlined text-[20px]">arrow_back</span>
        </Link>
        <div className="min-w-0">
          <h1 className="font-display text-[16px] font-bold leading-tight">{t('o.importServices')}</h1>
          <p className="text-[12px] text-text-dimmed">{t('o.importSubtitle')}</p>
        </div>
      </div>

      {error && <ErrorNotice message={error} />}

      {!result && (
        <section className="space-y-4 px-4 pt-4">
          <div className="flex flex-wrap items-center gap-3">
            <input ref={input} type="file" accept={ACCEPT} onChange={choose} className="hidden" id="service-import-file" />
            <Button onClick={() => input.current?.click()} disabled={busy !== null}>
              <span className="material-symbols-outlined text-[18px]">upload_file</span>
              {file ? t('o.chooseAnotherFile') : t('o.chooseFile')}
            </Button>
            <Button variant="soft" onClick={downloadTemplate}>
              <span className="material-symbols-outlined text-[18px]">download</span>
              {t('o.downloadTemplate')}
            </Button>
            {file && <span className="min-w-0 truncate text-[13px] text-text-dimmed">{file.name}</span>}
          </div>

          {!file && (
            <details className="rounded-xl border border-hud-border bg-sunken px-3.5 py-3 text-[13px]" open>
              <summary className="cursor-pointer font-bold">{t('o.fileFormat')}</summary>
              <p className="mt-2 text-text-dimmed">{t('o.fileFormatHint')}</p>
              <ul className="mt-2 space-y-1">
                {COLUMNS.map(([name, required, hint]) => (
                  <li key={name}>
                    <code className="rounded bg-hover px-1.5 py-0.5 font-semibold">{name}</code>{' '}
                    <span className={required ? 'font-bold text-brand' : 'text-text-dimmed'}>({required ? t('o.required') : t('o.optional')})</span>{' '}
                    <span className="text-text-dimmed">{t(hint)}</span>
                  </li>
                ))}
              </ul>
            </details>
          )}
        </section>
      )}

      {busy === 'preview' && <Spinner />}

      {preview && (
        <section className="mt-4 space-y-3 px-4">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <p className="text-[14px]">
              {t('o.readyToImport', { count: preview.validRows })}
              {preview.invalidRows > 0 && <span className="text-danger"> {t('o.rowsSkipped', { count: preview.invalidRows })}</span>}
            </p>
            <div className="flex gap-2">
              <Button variant="ghost" onClick={reset} disabled={busy !== null}>
                {t('o.cancel')}
              </Button>
              <Button onClick={confirm} disabled={busy !== null || preview.validRows === 0}>
                {busy === 'import' ? t('o.importing') : t('o.importCount', { count: preview.validRows })}
              </Button>
            </div>
          </div>
          {preview.ignoredColumns.length > 0 && (
            <p className="rounded-xl border border-hud-border bg-sunken px-3.5 py-2.5 text-[13px] text-text-dimmed">
              {t('o.ignoredColumns', { columns: preview.ignoredColumns.join(', ') })}
            </p>
          )}
          {preview.rows.length === 0 ? (
            <p className="text-[14px] text-text-dimmed">{t('o.noDataRows')}</p>
          ) : (
            <PreviewTable rows={preview.rows} />
          )}
        </section>
      )}

      {result && (
        <section className="space-y-4 px-4 pt-4">
          <div className="rounded-xl border border-hud-border bg-sunken p-4">
            <p className="text-[15px] font-bold">
              {t('o.imported', { count: result.createdCount })}
              {result.skippedCount > 0 && `, ${t('o.skippedLines', { count: result.skippedCount })}`}.
            </p>
            {result.createdCount > 0 && <p className="mt-1 text-[13px] text-text-dimmed">{t('o.nowInTheList')}</p>}
          </div>
          {result.skipped.length > 0 && (
            <>
              <h2 className="text-[13px] font-extrabold uppercase tracking-[2px] text-text-dimmed">{t('o.skippedRows')}</h2>
              <PreviewTable rows={result.skipped} />
            </>
          )}
          <div className="flex flex-wrap gap-2">
            <Link
              to="/services"
              className="inline-flex h-11 items-center justify-center rounded-xl bg-brand px-4 text-[14px] font-bold text-on-brand hover:opacity-90"
            >
              {t('o.seeServices')}
            </Link>
            <Button variant="soft" onClick={reset}>
              {t('o.importAnother')}
            </Button>
          </div>
        </section>
      )}
    </div>
  );
}

function PreviewTable({ rows }: { rows: ServiceImportRow[] }) {
  return (
    <div className="overflow-x-auto rounded-xl border border-hud-border">
      <table className="w-full min-w-[720px] text-left text-[13px]">
        <thead className="bg-sunken text-[11px] font-extrabold uppercase tracking-[1.5px] text-text-dimmed">
          <tr>
            <th className="px-3 py-2">{t('o.row')}</th>
            <th className="px-3 py-2">{t('o.name')}</th>
            <th className="px-3 py-2">{t('o.importDuration')}</th>
            <th className="px-3 py-2">{t('o.price')}</th>
            <th className="px-3 py-2">{t('o.importDeposit')}</th>
            <th className="px-3 py-2">{t('o.active')}</th>
            <th className="px-3 py-2">{t('o.importOrder')}</th>
            <th className="px-3 py-2">{t('o.status')}</th>
          </tr>
        </thead>
        <tbody>
          {rows.map((row) => (
            <tr key={row.rowNumber} className={`border-t border-hud-border align-top ${row.valid ? '' : 'bg-danger/5'}`}>
              <td className="px-3 py-2 text-text-dimmed">{row.rowNumber}</td>
              <td className="px-3 py-2">
                <div className="flex items-center gap-2">
                  {row.color && <span className="h-3 w-3 shrink-0 rounded-full" style={{ backgroundColor: row.color }} aria-hidden />}
                  <span className="font-semibold">{row.name ?? '—'}</span>
                </div>
                {row.slug && <div className="text-[11px] text-text-dimmed">{row.slug}</div>}
                {row.description && <div className="max-w-xs truncate text-[11px] text-text-dimmed" title={row.description}>{row.description}</div>}
              </td>
              <td className="px-3 py-2">{row.durationMinutes != null ? formatDuration(row.durationMinutes) : '—'}</td>
              <td className="px-3 py-2">{row.priceCents != null ? formatMoney(row.priceCents, row.currency ?? 'PLN') : '—'}</td>
              <td className="px-3 py-2">
                {row.depositCents != null && row.depositCents > 0 ? formatMoney(row.depositCents, row.currency ?? 'PLN') : '—'}
              </td>
              <td className="px-3 py-2">{row.active == null ? '—' : row.active ? t('o.yes') : t('o.no')}</td>
              <td className="px-3 py-2">{row.sortOrder ?? t('o.atTheEnd')}</td>
              <td className="px-3 py-2">
                {row.valid ? (
                  <span className="rounded-full bg-success/15 px-2 py-0.5 text-[11px] font-bold text-success">{t('o.importOk')}</span>
                ) : (
                  <ul className="space-y-0.5 text-[12px] font-semibold text-danger">
                    {row.errors.map((e) => (
                      <li key={e}>{serverText(e)}</li>
                    ))}
                  </ul>
                )}
              </td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}
