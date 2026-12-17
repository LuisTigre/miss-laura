import { useRef, useState, type ChangeEvent } from 'react';
import { Link } from 'react-router-dom';
import { downloadServiceImportTemplate, importServices, previewServiceImport } from '../../api/owner';
import type { ServiceImportPreview, ServiceImportResult, ServiceImportRow } from '../../api/types';
import Button from '../../components/ui/Button';
import ErrorNotice from '../../components/ui/ErrorNotice';
import Spinner from '../../components/ui/Spinner';
import { errorMessage } from '../../lib/errors';
import { formatMoney } from '../../lib/money';
import { formatDuration } from '../../lib/time';

const ACCEPT = '.csv,.xlsx';
const COLUMNS = [
  ['name', 'obrigatório', 'Nome do serviço. Ex.: Knotless - Medium, Small'],
  ['categoria', 'opcional', 'Estilo. Define a cor (Knotless, Boho, Twist, Cornrows) e fica na descrição se não estiver no nome'],
  ['preco', 'opcional', 'Preço em PLN. Ex.: 450 ou 450,50 (vazio = 0)'],
  ['duracao_minutos', 'obrigatório', 'Minutos (240) ou 4h, 1h30'],
  ['descricao', 'opcional', 'Texto mostrado aos clientes'],
  ['sinal', 'opcional', 'Sinal em PLN, até ao valor do preço (vazio = 0)'],
  ['cor', 'opcional', 'Formato #RRGGBB'],
  ['ativo', 'opcional', 'sim ou não (vazio = sim)'],
  ['ordem', 'opcional', 'Número inteiro; vazio = no fim da lista'],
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
        <Link to="/services" aria-label="Voltar aos serviços" className="flex h-9 w-9 items-center justify-center rounded-full text-text-dimmed hover:bg-hover hover:text-text-main">
          <span className="material-symbols-outlined text-[20px]">arrow_back</span>
        </Link>
        <div className="min-w-0">
          <h1 className="font-display text-[16px] font-bold leading-tight">Importar serviços</h1>
          <p className="text-[12px] text-text-dimmed">Envie um ficheiro CSV ou XLSX, confira a pré-visualização e confirme.</p>
        </div>
      </div>

      {error && <ErrorNotice message={error} />}

      {!result && (
        <section className="space-y-4 px-4 pt-4">
          <div className="flex flex-wrap items-center gap-3">
            <input ref={input} type="file" accept={ACCEPT} onChange={choose} className="hidden" id="service-import-file" />
            <Button onClick={() => input.current?.click()} disabled={busy !== null}>
              <span className="material-symbols-outlined text-[18px]">upload_file</span>
              {file ? 'Escolher outro ficheiro' : 'Escolher ficheiro'}
            </Button>
            <Button variant="soft" onClick={downloadTemplate}>
              <span className="material-symbols-outlined text-[18px]">download</span>
              Descarregar modelo CSV
            </Button>
            {file && <span className="min-w-0 truncate text-[13px] text-text-dimmed">{file.name}</span>}
          </div>

          {!file && (
            <details className="rounded-xl border border-hud-border bg-sunken px-3.5 py-3 text-[13px]" open>
              <summary className="cursor-pointer font-bold">Formato do ficheiro</summary>
              <p className="mt-2 text-text-dimmed">
                A primeira linha tem os nomes das colunas. Aceitamos CSV (separado por ; ou ,) e XLSX (primeira folha). Máximo de 1000 linhas e 5 MB.
              </p>
              <ul className="mt-2 space-y-1">
                {COLUMNS.map(([name, kind, hint]) => (
                  <li key={name}>
                    <code className="rounded bg-hover px-1.5 py-0.5 font-semibold">{name}</code>{' '}
                    <span className={kind === 'obrigatório' ? 'font-bold text-brand' : 'text-text-dimmed'}>({kind})</span>{' '}
                    <span className="text-text-dimmed">{hint}</span>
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
              <strong>{preview.validRows}</strong> {preview.validRows === 1 ? 'serviço pronto' : 'serviços prontos'} para importar
              {preview.invalidRows > 0 && (
                <>
                  , <strong className="text-danger">{preview.invalidRows}</strong> {preview.invalidRows === 1 ? 'linha será ignorada' : 'linhas serão ignoradas'}
                </>
              )}
              .
            </p>
            <div className="flex gap-2">
              <Button variant="ghost" onClick={reset} disabled={busy !== null}>
                Cancelar
              </Button>
              <Button onClick={confirm} disabled={busy !== null || preview.validRows === 0}>
                {busy === 'import' ? 'A importar…' : `Importar ${preview.validRows} ${preview.validRows === 1 ? 'serviço' : 'serviços'}`}
              </Button>
            </div>
          </div>
          {preview.ignoredColumns.length > 0 && (
            <p className="rounded-xl border border-hud-border bg-sunken px-3.5 py-2.5 text-[13px] text-text-dimmed">
              Colunas não reconhecidas (ignoradas): {preview.ignoredColumns.join(', ')}
            </p>
          )}
          {preview.rows.length === 0 ? (
            <p className="text-[14px] text-text-dimmed">O ficheiro não tem linhas de dados.</p>
          ) : (
            <PreviewTable rows={preview.rows} />
          )}
        </section>
      )}

      {result && (
        <section className="space-y-4 px-4 pt-4">
          <div className="rounded-xl border border-hud-border bg-sunken p-4">
            <p className="text-[15px] font-bold">
              {result.createdCount} {result.createdCount === 1 ? 'serviço importado' : 'serviços importados'}
              {result.skippedCount > 0 && `, ${result.skippedCount} ${result.skippedCount === 1 ? 'linha ignorada' : 'linhas ignoradas'}`}.
            </p>
            {result.createdCount > 0 && <p className="mt-1 text-[13px] text-text-dimmed">Já aparecem na lista de serviços.</p>}
          </div>
          {result.skipped.length > 0 && (
            <>
              <h2 className="text-[13px] font-extrabold uppercase tracking-[2px] text-text-dimmed">Linhas ignoradas</h2>
              <PreviewTable rows={result.skipped} />
            </>
          )}
          <div className="flex flex-wrap gap-2">
            <Link
              to="/services"
              className="inline-flex h-11 items-center justify-center rounded-xl bg-brand px-4 text-[14px] font-bold text-on-brand hover:opacity-90"
            >
              Ver serviços
            </Link>
            <Button variant="soft" onClick={reset}>
              Importar outro ficheiro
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
            <th className="px-3 py-2">Linha</th>
            <th className="px-3 py-2">Nome</th>
            <th className="px-3 py-2">Duração</th>
            <th className="px-3 py-2">Preço</th>
            <th className="px-3 py-2">Sinal</th>
            <th className="px-3 py-2">Ativo</th>
            <th className="px-3 py-2">Ordem</th>
            <th className="px-3 py-2">Estado</th>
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
              <td className="px-3 py-2">{row.active == null ? '—' : row.active ? 'Sim' : 'Não'}</td>
              <td className="px-3 py-2">{row.sortOrder ?? 'no fim'}</td>
              <td className="px-3 py-2">
                {row.valid ? (
                  <span className="rounded-full bg-success/15 px-2 py-0.5 text-[11px] font-bold text-success">OK</span>
                ) : (
                  <ul className="space-y-0.5 text-[12px] font-semibold text-danger">
                    {row.errors.map((e) => (
                      <li key={e}>{e}</li>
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
