/** The public booking link, for the whole page or for one service. */
export function bookingLink(slug?: string): string {
  return `${window.location.origin}/book${slug ? `/${slug}` : ''}`;
}
