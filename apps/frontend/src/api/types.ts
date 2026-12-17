export type AppointmentStatus = 'AWAITING_PAYMENT' | 'CONFIRMED' | 'CANCELLED' | 'COMPLETED' | 'NO_SHOW';

export interface PublicBusiness {
  name: string;
  intro: string | null;
  contactPhone: string | null;
  instagramHandle: string | null;
  timeZone: string;
  maxAdvanceDays: number;
  cancellationNoticeHours: number;
}

export interface PublicService {
  slug: string;
  name: string;
  description: string | null;
  durationMinutes: number;
  priceCents: number;
  depositCents: number;
  currency: string;
  color: string;
}

export interface Availability {
  serviceSlug: string | null;
  timeZone: string;
  durationMinutes: number;
  /** "yyyy-MM-dd" -> free start times as ISO UTC strings. */
  days: Record<string, string[]>;
}

export interface BookingRequest {
  serviceSlug: string;
  startAt: string;
  fullName: string;
  phone: string;
  email: string;
  notes: string;
  website: string;
}

export interface PublicAppointment {
  cancelToken: string;
  serviceName: string;
  startAt: string;
  endAt: string;
  status: AppointmentStatus;
  priceCents: number;
  currency: string;
  fullName: string;
  cancellable: boolean;
  cancellationMessage: string | null;
  depositCents: number;
  paidCents: number;
  /** Where to pay the deposit, while the booking waits for it. */
  paymentUrl: string | null;
  paymentExpiresAt: string | null;
}

export interface PaymentConfig {
  onlinePayments: boolean;
  holdMinutes: number;
}

export interface OwnerService {
  id: string;
  name: string;
  slug: string;
  description: string | null;
  durationMinutes: number;
  priceCents: number;
  depositCents: number;
  currency: string;
  color: string;
  active: boolean;
  sortOrder: number;
}

export interface ServiceInput {
  name: string;
  slug: string;
  description: string;
  durationMinutes: number;
  priceCents: number;
  depositCents: number;
  currency: string;
  color: string;
  active: boolean;
}

export interface ServiceImportRow {
  /** Position in the file, counting the header as row 1. */
  rowNumber: number;
  valid: boolean;
  errors: string[];
  name: string | null;
  slug: string | null;
  description: string | null;
  durationMinutes: number | null;
  priceCents: number | null;
  depositCents: number | null;
  currency: string | null;
  color: string | null;
  active: boolean | null;
  sortOrder: number | null;
}

export interface ServiceImportPreview {
  totalRows: number;
  validRows: number;
  invalidRows: number;
  ignoredColumns: string[];
  rows: ServiceImportRow[];
}

export interface ServiceImportResult {
  createdCount: number;
  skippedCount: number;
  ignoredColumns: string[];
  created: { rowNumber: number; id: string; name: string; slug: string }[];
  skipped: ServiceImportRow[];
}

export interface HoursRange {
  /** 1 = Monday ... 7 = Sunday */
  dayOfWeek: number;
  startTime: string;
  endTime: string;
}

export interface TimeBlock {
  id: string;
  startAt: string;
  endAt: string;
  reason: string | null;
}

export interface OwnerAppointment {
  id: string;
  serviceId: string;
  serviceName: string;
  clientId: string;
  clientName: string;
  clientPhone: string | null;
  clientEmail: string | null;
  startAt: string;
  endAt: string;
  status: AppointmentStatus;
  priceCents: number;
  clientNotes: string | null;
  ownerNotes: string | null;
  cancelToken: string;
  source: 'PUBLIC' | 'OWNER';
  cancelledAt: string | null;
  createdAt: string;
  depositCents: number;
  paidCents: number;
  paymentExpiresAt: string | null;
}

export interface NewAppointment {
  serviceId: string;
  startAt: string;
  clientId?: string;
  fullName?: string;
  phone?: string;
  email?: string;
  notes?: string;
  ownerNotes?: string;
  priceCents?: number;
}

export interface Client {
  id: string;
  fullName: string;
  phone: string | null;
  email: string | null;
  instagram: string | null;
  notes: string | null;
  createdAt: string;
}

export interface ClientDetail {
  client: Client;
  appointments: OwnerAppointment[];
}

export interface Settings {
  businessName: string;
  timeZone: string;
  slotIntervalMinutes: number;
  minNoticeMinutes: number;
  maxAdvanceDays: number;
  bufferMinutes: number;
  cancellationNoticeHours: number;
  bookingIntro: string | null;
  contactPhone: string | null;
  instagramHandle: string | null;
}

export interface Me {
  id: string;
  email: string | null;
  owner: boolean;
}

export interface NotificationSettings {
  ownerEmail: string | null;
  effectiveOwnerEmail: string | null;
  emailEnabled: boolean;
  ownerCopyEnabled: boolean;
  reminderEmailEnabled: boolean;
  reminderHours: number;
  reminderSmsEnabled: boolean;
  calendarSyncEnabled: boolean;
  reviewRequestEnabled: boolean;
  emailProviderConfigured: boolean;
  smsProviderConfigured: boolean;
  calendarConfigured: boolean;
  calendarId: string | null;
  serviceAccountEmail: string | null;
}

export interface CalendarCheck {
  ok: boolean;
  message: string;
}

export type NotificationStatus = 'PENDING' | 'SENT' | 'FAILED' | 'SKIPPED' | 'CANCELLED';

export interface NotificationLogEntry {
  id: string;
  kind: string;
  channel: string;
  status: NotificationStatus;
  recipient: string | null;
  sendAt: string;
  sentAt: string | null;
  attempts: number;
  lastError: string | null;
  clientName: string;
  serviceName: string;
  appointmentStartAt: string;
}

export interface PublicReview {
  id: string;
  rating: number;
  comment: string | null;
  authorName: string;
  serviceName: string;
  createdAt: string;
  ownerReply: string | null;
  ownerRepliedAt: string | null;
}

export interface PublicReviewList {
  average: number;
  count: number;
  reviews: PublicReview[];
}

export interface ReviewInvitation {
  serviceName: string;
  startAt: string;
  clientFirstName: string;
  canReview: boolean;
  notReviewableReason: string | null;
  existing: PublicReview | null;
}

export interface OwnerReview extends PublicReview {
  appointmentId: string;
  clientName: string;
  appointmentStartAt: string;
  hidden: boolean;
}

export interface OwnerReviewList {
  average: number;
  visibleCount: number;
  hiddenCount: number;
  reviews: OwnerReview[];
}
