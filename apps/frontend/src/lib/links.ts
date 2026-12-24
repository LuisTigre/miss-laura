import type { LinkStatus } from '../api/types';
import { lazy } from '../i18n';

/** The public booking index (listed links only). */
export function bookingIndexLink(): string {
  return `${window.location.origin}/book`;
}

/** The address of one booking link. The slug already carries its random tail. */
export function linkUrl(slug: string): string {
  return `${window.location.origin}/book/${slug}`;
}

export const LINK_STATUS_LABEL: Record<LinkStatus, string> = lazy({
  ACTIVE: 'o.active',
  INACTIVE: 'o.switchedOff2',
  REVOKED: 'o.revoked',
  EXPIRED: 'o.expired',
  USED_UP: 'o.usedUp',
});

export const LINK_STATUS_CLASS: Record<LinkStatus, string> = {
  ACTIVE: 'bg-success/15 text-success',
  INACTIVE: 'bg-hover text-text-dimmed',
  REVOKED: 'bg-danger/10 text-danger',
  EXPIRED: 'bg-warning/15 text-warning',
  USED_UP: 'bg-warning/15 text-warning',
};
