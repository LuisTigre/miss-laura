import { lazy } from '../i18n';
export interface NavItem {
  to: string;
  label: string;
  /** Short label for the mobile bottom bar. */
  short: string;
  icon: string;
  end?: boolean;
}

/** Owner panel sections. Icons are Material Symbols names. */
export const NAV_ITEMS: NavItem[] = lazy([
  { to: '/', label: 'o.calendar', short: 'o.calendar', icon: 'calendar_month', end: true },
  { to: '/appointments', label: 'o.appointments', short: 'o.bookings', icon: 'event_available' },
  { to: '/services', label: 'o.services', short: 'o.services', icon: 'content_cut' },
  { to: '/groups', label: 'o.groups', short: 'o.groups', icon: 'diversity_3' },
  { to: '/availability', label: 'o.availability', short: 'o.hours', icon: 'schedule' },
  { to: '/clients', label: 'o.clients', short: 'o.clients', icon: 'group' },
  { to: '/reviews', label: 'o.reviews', short: 'o.reviews', icon: 'star' },
  { to: '/settings', label: 'o.settings', short: 'o.settings', icon: 'settings' },
]);

export function titleFor(pathname: string): string {
  const match = NAV_ITEMS.find((item) => (item.end ? pathname === item.to : pathname.startsWith(item.to)));
  return match?.label ?? 'Miss Laura';
}
