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

export type SchedulingMode = 'FIXED_SLOTS' | 'FLEXIBLE';
export type ServiceSelection = 'CLIENT_CHOOSES' | 'PRESET' | 'TIME_ONLY';

export interface PublicLinkSummary {
  slug: string;
  name: string;
  description: string | null;
}

export interface PublicService {
  id: string;
  name: string;
  description: string | null;
  durationMinutes: number;
  /** Null when prices are hidden for this link. */
  priceCents: number | null;
  depositCents: number | null;
  currency: string;
}

export interface Prefill {
  fullName: string | null;
  phone: string | null;
  email: string | null;
}

export interface PublicLinkPage {
  slug: string;
  name: string;
  description: string | null;
  businessName: string;
  bookingIntro: string | null;
  timeZone: string;
  serviceSelection: ServiceSelection;
  showPrices: boolean;
  maxAdvanceDays: number;
  cancellationNoticeHours: number;
  /** CLIENT_CHOOSES: the services to pick from. PRESET: the one that will be booked. TIME_ONLY: empty. */
  services: PublicService[];
  timeOnlyDurationMinutes: number | null;
  prefill: Prefill | null;
  personal: boolean;
  /** True when the form must ask for the agreed price. */
  askAgreedPrice: boolean;
  /** The survey to show, at its position in the flow. Null when none applies. */
  survey: PublicSurvey | null;
  /** The ways to pay on offer. With more than one the client chooses. */
  paymentModes: PaymentMode[];
  /** How to pay by cash or transfer. Only set when MANUAL is on offer. */
  manualPaymentInstructions: string | null;
}

export type PaymentMode = 'ONLINE' | 'MANUAL';
export type SurveyPosition = 'BEFORE_TIME' | 'AFTER_TIME';
export type QuestionType = 'SHORT_TEXT' | 'LONG_TEXT' | 'NUMBER' | 'DATE' | 'YES_NO' | 'SINGLE_CHOICE' | 'MULTIPLE_CHOICE';

export interface PublicQuestion {
  id: string;
  label: string;
  helpText: string | null;
  type: QuestionType;
  options: string[];
  required: boolean;
  /** Show this question only when the earlier question has this answer. */
  showIfQuestionId: string | null;
  showIfAnswer: string | null;
}

export interface PublicSurvey {
  id: string;
  intro: string | null;
  position: SurveyPosition;
  questions: PublicQuestion[];
}

/** Answers by question id: text, a number, a boolean or a list of strings (multiple choice). */
export type SurveyAnswers = Record<string, string | boolean | string[]>;

export interface Availability {
  linkSlug: string | null;
  timeZone: string;
  durationMinutes: number;
  /** "yyyy-MM-dd" -> free start times as ISO UTC strings. */
  days: Record<string, string[]>;
}

export interface BookingRequest {
  linkSlug: string;
  serviceId?: string;
  startAt: string;
  fullName: string;
  phone: string;
  email: string;
  notes: string;
  website: string;
  agreedPriceCents?: number;
  answers?: SurveyAnswers;
  paymentMode?: PaymentMode;
  /** The optional box on the form: the client agrees to hear about offers and news. */
  marketingConsent?: boolean;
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
  /** False when the link hides prices: the confirmation must not show them either. */
  showPrices: boolean;
  agreedPriceCents: number | null;
  paymentMode: PaymentMode | null;
  /** How to pay by cash or transfer, while it is not paid. */
  manualPaymentInstructions: string | null;
  /** The survey answers as "Label: answer" lines. */
  answers: string[];
  /** The cancellation rule in force for this booking. */
  cancellationNoticeHours: number;
  linkName: string | null;
}

export interface PaymentConfig {
  onlinePayments: boolean;
  holdMinutes: number;
}

export interface GroupUsage {
  groupId: string;
  groupName: string;
  priceCents: number;
  priceOverridden: boolean;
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
  schedulingMode: SchedulingMode;
  active: boolean;
  sortOrder: number;
  usedBy: GroupUsage[];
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
  schedulingMode: SchedulingMode;
}

export interface HoursRange {
  /** 1 = Monday ... 7 = Sunday */
  dayOfWeek: number;
  startTime: string;
  endTime: string;
}

export interface SlotTime {
  /** 1 = Monday ... 7 = Sunday */
  dayOfWeek: number;
  startTime: string;
}

export interface SlotOverride {
  id: string;
  date: string;
  /** Null: applies to every group. */
  groupId: string | null;
  closed: boolean;
  startTimes: string[];
}

export interface TimeBlock {
  id: string;
  startAt: string;
  endAt: string;
  reason: string | null;
  /** Null: the whole business is off. */
  calendarId: string | null;
}

export interface ServedGroup {
  id: string;
  name: string;
  color: string;
}

export interface Calendar {
  id: string;
  name: string;
  color: string;
  active: boolean;
  sortOrder: number;
  groups: ServedGroup[];
}

/** The booking rules of one level. A null field inherits from the level above. */
export interface RuleSet {
  showPrices: boolean | null;
  minNoticeMinutes: number | null;
  maxAdvanceDays: number | null;
  cancellationNoticeHours: number | null;
  bufferMinutes: number | null;
  serviceSelection: ServiceSelection | null;
  defaultServiceId: string | null;
  timeOnlyDurationMinutes: number | null;
  askAgreedPrice: boolean | null;
  /** A survey, or null. With noSurvey true: no survey here, whatever the level above says. */
  surveyId: string | null;
  noSurvey: boolean | null;
  paymentModes: PaymentMode[] | null;
  manualPaymentInstructions: string | null;
  confirmationMessage: string | null;
  welcomeMessage: string | null;
}

export interface EffectiveRules {
  showPrices: boolean;
  minNoticeMinutes: number;
  maxAdvanceDays: number;
  cancellationNoticeHours: number;
  bufferMinutes: number;
  serviceSelection: ServiceSelection;
  defaultServiceId: string | null;
  timeOnlyDurationMinutes: number;
  askAgreedPrice: boolean;
  /** Null: no survey. */
  surveyId: string | null;
  paymentModes: PaymentMode[];
  manualPaymentInstructions: string | null;
  confirmationMessage: string | null;
  welcomeMessage: string | null;
}

export const EMPTY_RULES: RuleSet = {
  showPrices: null,
  minNoticeMinutes: null,
  maxAdvanceDays: null,
  cancellationNoticeHours: null,
  bufferMinutes: null,
  serviceSelection: null,
  defaultServiceId: null,
  timeOnlyDurationMinutes: null,
  askAgreedPrice: null,
  surveyId: null,
  noSurvey: null,
  paymentModes: null,
  manualPaymentInstructions: null,
  confirmationMessage: null,
  welcomeMessage: null,
};

export interface GroupServiceRow {
  serviceId: string;
  /** Null: the catalog price. */
  priceCents: number | null;
  depositCents: number | null;
}

export interface Group {
  id: string;
  name: string;
  slug: string;
  color: string;
  description: string | null;
  priority: number;
  active: boolean;
  sortOrder: number;
  calendarId: string;
  rules: RuleSet;
  inherited: EffectiveRules;
  services: GroupServiceRow[];
  createdAt: string;
}

export interface GroupInput {
  name: string;
  slug?: string;
  color: string;
  description: string;
  priority: number;
  active: boolean;
  calendarId: string;
  rules: RuleSet;
}

export type LinkStatus = 'ACTIVE' | 'INACTIVE' | 'REVOKED' | 'EXPIRED' | 'USED_UP';

export interface BookingLink {
  id: string;
  groupId: string;
  name: string;
  slug: string;
  readableSlug: string;
  description: string | null;
  listed: boolean;
  active: boolean;
  sortOrder: number;
  rules: RuleSet;
  inherited: EffectiveRules;
  serviceIds: string[];
  expiresAt: string | null;
  maxBookings: number | null;
  bookingsCount: number;
  revokedAt: string | null;
  status: LinkStatus;
  clientId: string | null;
  replacedByLinkId: string | null;
  note: string | null;
  startTimes: Record<string, string[]>;
  createdAt: string;
}

export interface LinkInput {
  groupId: string;
  name: string;
  slug?: string;
  description: string;
  listed: boolean;
  active: boolean;
  rules: RuleSet;
  serviceIds: string[];
  note: string;
}

export interface PersonalLinkInput {
  groupId: string;
  clientId: string;
  name?: string;
  expiresInHours?: number;
  maxBookings?: number;
  serviceIds?: string[];
  note?: string;
  startTimes?: Record<string, string[]>;
}

export interface MoveOverlap {
  moving: OwnerAppointment;
  existing: OwnerAppointment;
}

export interface MoveCheck {
  upcomingCount: number;
  overlaps: MoveOverlap[];
}

export interface OwnerAppointment {
  id: string;
  /** Null for a time-only booking. */
  serviceId: string | null;
  serviceName: string | null;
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
  groupId: string | null;
  calendarId: string;
  bookingLinkId: string | null;
  agreedPriceCents: number | null;
  /** The agreed price when there is one, else the price. */
  totalCents: number;
  paymentMode: PaymentMode | null;
  answers: { questionId: string; label: string; type: QuestionType; answer: string | boolean | string[] }[];
  /** Services recorded as done; the total follows them unless a price was agreed. */
  servicesDone: ServiceDone[];
}

export interface ServiceDone {
  id: string;
  serviceId: string;
  name: string;
  priceCents: number;
  durationMinutes: number;
  createdAt: string;
}

/** The new length of an appointment that has not happened yet; applied only after the owner confirms. */
export interface LengthOffer {
  durationMinutes: number;
  endAt: string;
  /** False when it would run into another booking or time off. */
  fits: boolean;
  overlaps: OwnerAppointment[];
}

export interface ServicesChange {
  appointment: OwnerAppointment;
  lengthOffer: LengthOffer | null;
}

export interface NewAppointment {
  groupId?: string;
  calendarId?: string;
  serviceId?: string;
  durationMinutes?: number;
  startAt: string;
  clientId?: string;
  fullName?: string;
  phone?: string;
  email?: string;
  notes?: string;
  ownerNotes?: string;
  priceCents?: number;
  agreedPriceCents?: number;
  paymentMode?: PaymentMode;
}

export interface Client {
  id: string;
  fullName: string;
  phone: string | null;
  email: string | null;
  instagram: string | null;
  notes: string | null;
  createdAt: string;
  groupId: string | null;
  bookingBlocked: boolean;
  rules: ClientRules;
  marketingConsent: boolean;
  marketingConsentAt: string | null;
  marketingConsentSource: ConsentSource | null;
}

export type ConsentSource = 'BOOKING_FORM' | 'IN_PERSON';

export type ServiceMatch = 'ANY' | 'ALL';

/** The filters of the Clients page; a null or empty field does not filter. */
export interface SegmentFilter {
  serviceIds: string[];
  serviceMatch: ServiceMatch;
  groupId: string | null;
  lastVisitBefore: string | null;
  lastVisitAfter: string | null;
  notSeenForMonths: number | null;
  minVisits: number | null;
  maxVisits: number | null;
  marketingConsent: boolean | null;
}

export interface ClientRow {
  id: string;
  fullName: string;
  phone: string | null;
  email: string | null;
  instagram: string | null;
  groupId: string | null;
  groupName: string | null;
  bookingBlocked: boolean;
  marketingConsent: boolean;
  marketingConsentAt: string | null;
  marketingConsentSource: ConsentSource | null;
  servicesDone: { serviceId: string; name: string; times: number }[];
  visits: number;
  lastVisit: string | null;
}

export interface Segment {
  id: string;
  name: string;
  filter: SegmentFilter;
  /** Everyone who matches today. */
  count: number;
  /** Those who agreed to hear from her: what a campaign export contains. */
  campaignCount: number;
}

export interface SegmentCounts {
  count: number;
  campaignCount: number;
}

export type ExportPurpose = 'RECORDS' | 'CAMPAIGN';

export interface ClientRules {
  showPrices: boolean | null;
  minNoticeMinutes: number | null;
  maxAdvanceDays: number | null;
  cancellationNoticeHours: number | null;
  serviceSelection: ServiceSelection | null;
  defaultServiceId: string | null;
  /** Her own deposit in cents; 0 means none. */
  depositCents: number | null;
  askAgreedPrice: boolean | null;
  surveyId: string | null;
  noSurvey: boolean | null;
  paymentModes: PaymentMode[] | null;
}

export interface ClientPrice {
  serviceId: string;
  priceCents: number;
  depositCents: number | null;
}

export interface ClientDetail {
  client: Client;
  appointments: OwnerAppointment[];
  inheritedRules: ClientRules;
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
  showPrices: boolean;
  serviceSelection: ServiceSelection;
  defaultServiceId: string | null;
  timeOnlyDurationMinutes: number;
  askAgreedPrice: boolean;
  surveyId: string | null;
  paymentModes: PaymentMode[];
  manualPaymentInstructions: string | null;
  confirmationMessage: string | null;
  welcomeMessage: string | null;
}

export interface SurveyQuestion {
  /** A real id for an existing question, or a temporary one for a new question. */
  id: string;
  label: string;
  helpText: string | null;
  type: QuestionType;
  options: string[];
  required: boolean;
  active: boolean;
  showIfQuestionId: string | null;
  showIfAnswer: string | null;
}

export interface SurveyUsage {
  groups: string[];
  links: string[];
  clients: number;
  business: boolean;
}

export interface Survey {
  id: string;
  name: string;
  intro: string | null;
  position: SurveyPosition;
  active: boolean;
  questions: SurveyQuestion[];
  usedBy: SurveyUsage;
}

export interface SurveyInput {
  name: string;
  intro: string;
  position: SurveyPosition;
  active: boolean;
  questions: SurveyQuestion[];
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
