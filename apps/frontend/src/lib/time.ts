import { TZDate, tz } from '@date-fns/tz';
import { format } from 'date-fns';
import { currentLang, dateLocale } from '../i18n';

/** Until the business is known: Miss Laura's zone, the first business. */
export const DEFAULT_TZ = 'Europe/Warsaw';

/**
 * The business's time zone: every time on screen is shown in it, whatever the visitor's device says.
 * Set from the business once it is loaded (public pages and the owner's panel).
 */
let businessZone = DEFAULT_TZ;

export function businessTimeZone(): string {
  return businessZone;
}

export function setBusinessTimeZone(zone: string | null | undefined): void {
  if (zone && zone !== businessZone && isTimeZone(zone)) businessZone = zone;
}

export function isTimeZone(zone: string): boolean {
  try {
    new Intl.DateTimeFormat('en', { timeZone: zone });
    return true;
  } catch {
    return false;
  }
}

/** The zones the browser knows, for the settings picker. */
export function timeZones(): string[] {
  const all = (Intl as { supportedValuesOf?: (key: string) => string[] }).supportedValuesOf?.('timeZone') ?? [];
  return all.length ? all : [DEFAULT_TZ, 'Europe/London', 'Europe/Lisbon', 'Europe/Berlin', 'Africa/Luanda', 'America/Sao_Paulo'];
}

/** "Europe/Warsaw" -> "Warsaw", for short notes such as "Times are Warsaw time". */
export function zoneCity(zone: string = businessZone): string {
  return (zone.split('/').pop() ?? zone).replace(/_/g, ' ');
}

/** A calendar day in the business time zone, "yyyy-MM-dd". */
export type DayKey = string;

/**
 * Patterns are written the English way ("d MMMM yyyy"); Portuguese puts "de" between day, month and year
 * ("5 de janeiro de 2027"). Polish needs nothing: the locale already uses the right case of the month.
 */
function localized(pattern: string): string {
  if (currentLang() !== 'pt') return pattern;
  return pattern
    .replace(/d MMMM/g, "d 'de' MMMM")
    .replace(/MMMM yyyy/g, "MMMM 'de' yyyy")
    .replace(/LLLL yyyy/g, "LLLL 'de' yyyy");
}

export function formatIn(value: Date | string | number, pattern: string, zone: string = businessZone): string {
  return format(new Date(value), localized(pattern), { in: tz(zone), locale: dateLocale() });
}

export function dayKeyOf(value: Date | string | number, zone: string = businessZone): DayKey {
  return formatIn(value, 'yyyy-MM-dd', zone);
}

export function todayKey(now: Date = new Date()): DayKey {
  return dayKeyOf(now);
}

function parts(day: DayKey): [number, number, number] {
  const [y, m, d] = day.split('-').map(Number);
  return [y, m, d];
}

/** The UTC instant (ISO string) of a wall-clock time on a business day, e.g. ("2027-01-05", "09:30"). */
export function instantAt(day: DayKey, time: string): string {
  const [y, m, d] = parts(day);
  const [h, min] = time.split(':').map(Number);
  return new Date(new TZDate(y, m - 1, d, h, min, 0, businessZone).getTime()).toISOString();
}

export function dayStart(day: DayKey): string {
  return instantAt(day, '00:00');
}

/** Start of the day after {@code day}; the exclusive end of that day. */
export function dayEnd(day: DayKey): string {
  return dayStart(addDays(day, 1));
}

/** Pure calendar arithmetic on day keys (no time zone involved). */
export function addDays(day: DayKey, n: number): DayKey {
  const [y, m, d] = parts(day);
  return new Date(Date.UTC(y, m - 1, d + n)).toISOString().slice(0, 10);
}

export function addMonths(day: DayKey, n: number): DayKey {
  const [y, m] = parts(day);
  return new Date(Date.UTC(y, m - 1 + n, 1)).toISOString().slice(0, 10);
}

export function monthStart(day: DayKey): DayKey {
  return `${day.slice(0, 7)}-01`;
}

export function monthEnd(day: DayKey): DayKey {
  return addDays(addMonths(monthStart(day), 1), -1);
}

/** 1 = Monday ... 7 = Sunday. */
export function isoWeekday(day: DayKey): number {
  const [y, m, d] = parts(day);
  const js = new Date(Date.UTC(y, m - 1, d)).getUTCDay();
  return js === 0 ? 7 : js;
}

export function weekStart(day: DayKey): DayKey {
  return addDays(day, 1 - isoWeekday(day));
}

export function daysBetween(from: DayKey, to: DayKey): number {
  const [fy, fm, fd] = parts(from);
  const [ty, tm, td] = parts(to);
  return Math.round((Date.UTC(ty, tm - 1, td) - Date.UTC(fy, fm - 1, fd)) / 86_400_000);
}

/** All days of the weeks that cover the month, Monday first. */
export function monthGrid(day: DayKey): DayKey[] {
  const first = weekStart(monthStart(day));
  const last = addDays(weekStart(monthEnd(day)), 6);
  const days: DayKey[] = [];
  for (let d = first; daysBetween(d, last) >= 0; d = addDays(d, 1)) days.push(d);
  return days;
}

export function minutesOfDay(value: string | number | Date): number {
  const d = new TZDate(new Date(value).getTime(), businessZone);
  return d.getHours() * 60 + d.getMinutes();
}

/** A day key as a Date at noon UTC, safe to format with any zone. */
function dayAsDate(day: DayKey): Date {
  const [y, m, d] = parts(day);
  return new Date(Date.UTC(y, m - 1, d, 12));
}

export function formatDay(day: DayKey, pattern: string): string {
  return format(dayAsDate(day), localized(pattern), { in: tz('UTC'), locale: dateLocale() });
}

export function formatTime(value: string | number | Date): string {
  return formatIn(value, 'HH:mm');
}

export function formatDateLong(value: string | number | Date): string {
  return formatIn(value, 'EEEE, d MMMM yyyy');
}

export function formatDateShort(value: string | number | Date): string {
  return formatIn(value, 'EEE d MMM');
}

export function visitorZone(): string {
  return Intl.DateTimeFormat().resolvedOptions().timeZone || businessZone;
}

/** True when the visitor's device is on a different clock than the business. */
export function visitorZoneDiffers(at: Date = new Date()): boolean {
  const zone = visitorZone();
  return zone !== businessZone && formatIn(at, 'xxx', zone) !== formatIn(at, 'xxx');
}

/** "09:30" -> minutes since midnight. */
export function timeToMinutes(time: string): number {
  const [h, m] = time.split(':').map(Number);
  return h * 60 + m;
}

export function minutesToTime(minutes: number): string {
  const h = Math.floor(minutes / 60);
  const m = minutes % 60;
  return `${String(h).padStart(2, '0')}:${String(m).padStart(2, '0')}`;
}

export function formatDuration(minutes: number): string {
  const h = Math.floor(minutes / 60);
  const m = minutes % 60;
  if (h && m) return `${h} h ${m} min`;
  if (h) return `${h} h`;
  return `${m} min`;
}

/** The last day a range touches, for an end instant that is exclusive (midnight ends the day before). */
export function lastDayOf(endAt: string | Date): DayKey {
  return dayKeyOf(new Date(new Date(endAt).getTime() - 1));
}

/** True when two ISO strings name the same instant, whatever their formatting ("...:00Z" vs "...:00.000Z"). */
export function sameInstant(a: string, b: string): boolean {
  return new Date(a).getTime() === new Date(b).getTime();
}

