import type { Group, OwnerService, SegmentFilter } from '../api/types';
import { formatDay } from './time';

/** The filter as the form edits it: numbers and dates stay text until they are sent. */
export interface FilterDraft {
  serviceIds: string[];
  serviceMatch: 'ANY' | 'ALL';
  groupId: string;
  lastVisitBefore: string;
  lastVisitAfter: string;
  notSeenForMonths: string;
  minVisits: string;
  maxVisits: string;
  minPoints: string;
  maxPoints: string;
  consent: 'any' | 'yes' | 'no';
}

export const EMPTY_DRAFT: FilterDraft = {
  serviceIds: [],
  serviceMatch: 'ANY',
  groupId: '',
  lastVisitBefore: '',
  lastVisitAfter: '',
  notSeenForMonths: '',
  minVisits: '',
  maxVisits: '',
  minPoints: '',
  maxPoints: '',
  consent: 'any',
};

const wholeNumber = (value: string): number | null => {
  const text = value.trim();
  if (text === '') return null;
  const n = Math.floor(Number(text));
  return Number.isFinite(n) && n >= 0 ? n : null;
};

export function filterFromDraft(draft: FilterDraft): SegmentFilter {
  return {
    serviceIds: draft.serviceIds,
    serviceMatch: draft.serviceMatch,
    groupId: draft.groupId || null,
    lastVisitBefore: draft.lastVisitBefore || null,
    lastVisitAfter: draft.lastVisitAfter || null,
    notSeenForMonths: (() => {
      const n = wholeNumber(draft.notSeenForMonths);
      return n === null || n === 0 ? null : n;
    })(),
    minVisits: wholeNumber(draft.minVisits),
    maxVisits: wholeNumber(draft.maxVisits),
    minPoints: wholeNumber(draft.minPoints),
    maxPoints: wholeNumber(draft.maxPoints),
    marketingConsent: draft.consent === 'any' ? null : draft.consent === 'yes',
  };
}

export function draftFromFilter(filter: SegmentFilter): FilterDraft {
  return {
    serviceIds: filter.serviceIds,
    serviceMatch: filter.serviceMatch,
    groupId: filter.groupId ?? '',
    lastVisitBefore: filter.lastVisitBefore ?? '',
    lastVisitAfter: filter.lastVisitAfter ?? '',
    notSeenForMonths: filter.notSeenForMonths === null ? '' : String(filter.notSeenForMonths),
    minVisits: filter.minVisits === null ? '' : String(filter.minVisits),
    maxVisits: filter.maxVisits === null ? '' : String(filter.maxVisits),
    minPoints: filter.minPoints === null ? '' : String(filter.minPoints),
    maxPoints: filter.maxPoints === null ? '' : String(filter.maxPoints),
    consent: filter.marketingConsent === null ? 'any' : filter.marketingConsent ? 'yes' : 'no',
  };
}

/** How many separate filters are switched on. */
export function activeFilters(filter: SegmentFilter): number {
  return [
    filter.serviceIds.length > 0,
    filter.groupId !== null,
    filter.lastVisitBefore !== null,
    filter.lastVisitAfter !== null,
    filter.notSeenForMonths !== null,
    filter.minVisits !== null,
    filter.maxVisits !== null,
    filter.minPoints !== null,
    filter.maxPoints !== null,
    filter.marketingConsent !== null,
  ].filter(Boolean).length;
}

/** One line that says what a segment looks for, e.g. "Knotless or Takedown, not seen for 3 months, agreed to marketing". */
export function describeFilter(filter: SegmentFilter, services: OwnerService[], groups: Group[]): string {
  const parts: string[] = [];
  if (filter.serviceIds.length > 0) {
    const names = filter.serviceIds.map((id) => services.find((s) => s.id === id)?.name ?? 'a service');
    parts.push(names.join(filter.serviceMatch === 'ALL' ? ' and ' : ' or '));
  }
  if (filter.groupId) parts.push(`group ${groups.find((g) => g.id === filter.groupId)?.name ?? ''}`.trim());
  if (filter.notSeenForMonths !== null) parts.push(`not seen for ${filter.notSeenForMonths} ${filter.notSeenForMonths === 1 ? 'month' : 'months'}`);
  if (filter.lastVisitBefore) parts.push(`last visit before ${formatDay(filter.lastVisitBefore, 'd MMM yyyy')}`);
  if (filter.lastVisitAfter) parts.push(`last visit after ${formatDay(filter.lastVisitAfter, 'd MMM yyyy')}`);
  if (filter.minVisits !== null && filter.maxVisits !== null) parts.push(`${filter.minVisits} to ${filter.maxVisits} visits`);
  else if (filter.minVisits !== null) parts.push(`${filter.minVisits}+ visits`);
  else if (filter.maxVisits !== null) parts.push(`at most ${filter.maxVisits} ${filter.maxVisits === 1 ? 'visit' : 'visits'}`);
  if (filter.minPoints !== null && filter.maxPoints !== null) parts.push(`${filter.minPoints} to ${filter.maxPoints} points`);
  else if (filter.minPoints !== null) parts.push(`${filter.minPoints}+ points`);
  else if (filter.maxPoints !== null) parts.push(`at most ${filter.maxPoints} points`);
  if (filter.marketingConsent !== null) parts.push(filter.marketingConsent ? 'agreed to marketing' : 'no marketing consent');
  return parts.length === 0 ? 'Every client' : parts.join(', ');
}
