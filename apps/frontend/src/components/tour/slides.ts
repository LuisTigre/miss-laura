/** One feature of the app: its picture (taken from the app itself, in each language) and what it does. */
interface Slide {
  key: string;
  icon: string;
  /** A phone screenshot, shown in a phone frame. */
  phone?: boolean;
}

export const SLIDES: Slide[] = [
  { key: 'calendar', icon: 'calendar_month' },
  { key: 'booking', icon: 'touch_app', phone: true },
  { key: 'services', icon: 'content_cut' },
  { key: 'clients', icon: 'group' },
  { key: 'reminders', icon: 'notifications_active' },
  { key: 'hours', icon: 'schedule' },
];
