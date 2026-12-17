import api from '../api/client';

/** The file name the server chose, from Content-Disposition. */
function fileNameOf(header: string | undefined, fallback: string): string {
  const match = header?.match(/filename\*?=(?:UTF-8'')?"?([^";]+)"?/i);
  return match ? decodeURIComponent(match[1]) : fallback;
}

/** Fetches a file with the signed-in token and saves it, which a plain link cannot do. */
export async function downloadCsv(path: string, params: URLSearchParams): Promise<{ fileName: string }> {
  const response = await api.get<Blob>(path, { params, responseType: 'blob' });
  const fileName = fileNameOf(response.headers['content-disposition'] as string | undefined, 'clients.csv');
  const url = URL.createObjectURL(response.data);
  const link = document.createElement('a');
  link.href = url;
  link.download = fileName;
  document.body.appendChild(link);
  link.click();
  link.remove();
  window.setTimeout(() => URL.revokeObjectURL(url), 1000);
  return { fileName };
}
