export interface NavItem {
  to: string;
  label: string;
  /** Short label for the mobile bottom bar. */
  short: string;
  icon: string;
  end?: boolean;
}

/** Owner panel sections. Icons are Material Symbols names. */
export const NAV_ITEMS: NavItem[] = [
  { to: '/', label: 'Calendar', short: 'Calendar', icon: 'calendar_month', end: true },
  { to: '/appointments', label: 'Appointments', short: 'Bookings', icon: 'event_available' },
  { to: '/services', label: 'Services', short: 'Services', icon: 'content_cut' },
  { to: '/groups', label: 'Groups', short: 'Groups', icon: 'diversity_3' },
  { to: '/availability', label: 'Availability', short: 'Hours', icon: 'schedule' },
  { to: '/clients', label: 'Clients', short: 'Clients', icon: 'group' },
  { to: '/reviews', label: 'Reviews', short: 'Reviews', icon: 'star' },
  { to: '/settings', label: 'Settings', short: 'Settings', icon: 'settings' },
];

export function titleFor(pathname: string): string {
  const match = NAV_ITEMS.find((item) => (item.end ? pathname === item.to : pathname.startsWith(item.to)));
  return match?.label ?? 'Miss Laura';
}
