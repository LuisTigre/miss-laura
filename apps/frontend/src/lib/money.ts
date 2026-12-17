const formatters = new Map<string, Intl.NumberFormat>();

/** Prices in the business currency, e.g. 45000 PLN cents -> "450 zł". */
export function formatMoney(cents: number, currency = 'PLN'): string {
  const whole = cents % 100 === 0;
  const key = `${currency}-${whole}`;
  let formatter = formatters.get(key);
  if (!formatter) {
    formatter = new Intl.NumberFormat('pl-PL', {
      style: 'currency',
      currency,
      minimumFractionDigits: whole ? 0 : 2,
      maximumFractionDigits: 2,
    });
    formatters.set(key, formatter);
  }
  return formatter.format(cents / 100);
}

export function centsFromInput(value: string): number {
  const normalized = value.replace(',', '.').trim();
  const number = Number(normalized);
  return Number.isFinite(number) ? Math.round(number * 100) : 0;
}

export function inputFromCents(cents: number): string {
  return cents % 100 === 0 ? String(cents / 100) : (cents / 100).toFixed(2);
}
