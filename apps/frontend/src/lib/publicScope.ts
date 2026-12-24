/**
 * Which business a public page belongs to, read from its address. The backend needs it on calls that name no link or
 * booking themselves (business name, payments, reviews, the list of links):
 *   /book/<link>             the link's business
 *   /cancel|booking|review/<token>  the booking's business
 *   /<business>              that business's own booking page
 *   /book                    the first business (Miss Laura's old addresses)
 */

/** First path segments the app uses itself; no business can have them as its address (kept in step with the backend). */
export const RESERVED_PATHS = new Set([
  'admin', 'api', 'app', 'assets', 'auth', 'book', 'booking', 'c', 'cancel', 'dashboard', 'invite', 'login', 'logout',
  'owner', 'public', 'review', 'reviews', 'settings', 'signup', 'static', 'www', 'help', 'about', 'privacy', 'terms',
  'appointments', 'services', 'groups', 'availability', 'clients', 'calendar', 'welcome', 'reset-password', 'demo',
]);

export function publicScope(pathname: string = window.location.pathname): Record<string, string> {
  const [first, second] = pathname.split('/').filter(Boolean).map((p) => decodeURIComponent(p));
  if (!first) return {};
  if (first === 'book') return second ? { link: second } : {};
  if ((first === 'cancel' || first === 'booking' || first === 'review') && second) return { booking: second };
  if (!RESERVED_PATHS.has(first)) return { business: first };
  return {};
}

export function publicScopeKey(pathname?: string): string {
  return Object.entries(publicScope(pathname)).map(([k, v]) => `${k}=${v}`).join('&');
}

/** Where "back to the booking page" goes for this business. */
export function businessHome(business: { slug: string | null; legacy: boolean }): string {
  return business.legacy || !business.slug ? '/book' : `/${business.slug}`;
}
