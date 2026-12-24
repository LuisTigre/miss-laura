export type AppointmentStatus = 'AWAITING_PAYMENT' | 'CONFIRMED' | 'CANCELLED' | 'COMPLETED' | 'NO_SHOW';

export interface PublicBusiness {
  name: string;
  intro: string | null;
  contactPhone: string | null;
  instagramHandle: string | null;
  timeZone: string;
  maxAdvanceDays: number;
  cancellationNoticeHours: number;
  /** The business's own address (/slug); null only when it cannot be told. */
  slug: string | null;
  /** The first business, which also answers the old /book addresses. */
  legacy: boolean;
  logoUrl: string | null;
  coverUrl: string | null;
  /** "#rrggbb"; null keeps the app's own colour. */
  brandColor: string | null;
  whatsapp: string | null;
  address: string | null;
}

/** How a business presents itself: brand, contact and the currency of new services. */
export interface BusinessProfile {
  logoUrl: string | null;
  coverUrl: string | null;
  brandColor: string | null;
  whatsapp: string | null;
  address: string | null;
  defaultCurrency: string;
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
  /** Its photos, the card's picture first; empty for none. */
  photoUrls: string[];
}

/** How a group's booking page shows its services: a plain list, or cards with photos like an online shop. */
export type DisplayStyle = 'LIST' | 'CATALOG';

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
  displayStyle: DisplayStyle;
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
  /** Only on her own personal link while the program is on; never on a group link. */
  loyalty: PublicLoyalty | null;
  /** CLIENT_CHOOSES: show the "who" step. AUTOMATIC and FIXED: no such step. */
  staffChoice: StaffChoice;
  /** The staff members she may choose from; only with CLIENT_CHOOSES. */
  staff: PublicStaff[];
}

export type StaffChoice = 'CLIENT_CHOOSES' | 'AUTOMATIC' | 'FIXED';

export interface PublicStaff {
  id: string;
  name: string;
  color: string;
  /** Empty: they do every service. */
  serviceIds: string[];
}

export interface StaffHours {
  /** 1 = Monday … 7 = Sunday. */
  dayOfWeek: number;
  startTime: string;
  endTime: string;
}

export interface StaffMember {
  id: string;
  name: string;
  color: string;
  active: boolean;
  sortOrder: number;
  /** True: every service, including ones added later. */
  allServices: boolean;
  serviceIds: string[];
  /** Empty: the business's hours. */
  hours: StaffHours[];
}

export type StaffInput = Omit<StaffMember, 'id'>;

/** On a link, a null choice follows its group; on a group, null means automatic. */
export interface StaffRule {
  staffChoice: StaffChoice | null;
  staffId: string | null;
}

export interface PublicLoyalty {
  points: number;
  nextReward: { name: string; pointsCost: number; pointsToGo: number } | null;
}

export type PaymentMode = 'ONLINE' | 'MANUAL';
export type SurveyPosition = 'BEFORE_TIME' | 'AFTER_TIME';
export type QuestionType = 'SHORT_TEXT' | 'LONG_TEXT' | 'NUMBER' | 'DATE' | 'YES_NO' | 'SINGLE_CHOICE' | 'MULTIPLE_CHOICE';
/** What a Date question asks for. */
export type DateMode = 'DATE' | 'TIME' | 'DATE_TIME';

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
  /** Number questions: the allowed range, each end optional. */
  numberMin?: number | null;
  numberMax?: number | null;
  /** Date questions: a date, a time, or both. */
  dateMode?: DateMode | null;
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
  /** The same free times with their end: a fixed slot ends where its range ends. */
  slots?: Record<string, { startAt: string; endAt: string }[]>;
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
  /** Who she chose, when the link lets her choose. Leave out for anyone free. */
  staffId?: string;
  /** The language she is booking in; her emails are written in it. */
  language?: string;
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
  /** Who does it; null without staff members. */
  staffName: string | null;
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
  photoUrls: string[];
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
  /** Leave out to keep the current photos. */
  photoUrls?: string[];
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

/** A fixed time slot: a booking on it holds the whole range, from startTime to endTime. */
export interface SlotTime {
  /** The slot's id, sent back to change a Default slot in place; absent on a new slot. */
  id?: string;
  /** 1 = Monday ... 7 = Sunday */
  dayOfWeek: number;
  startTime: string;
  endTime: string;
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

/** One Default slot as a group sees it: whether the group offers it. */
export interface DefaultSlot {
  slotId: string;
  dayOfWeek: number;
  startTime: string;
  endTime: string;
  enabled: boolean;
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
  /** The group that holds the owner's time slots; every other group follows them. */
  defaultGroup: boolean;
  displayStyle: DisplayStyle;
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
  displayStyle?: DisplayStyle;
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
  /** The reward used on this appointment; totalCents is already after its discount. */
  loyalty: AppointmentReward | null;
  /** Who does it; null without staff members. The name stays after the staff member is removed. */
  staffId: string | null;
  staffName: string | null;
}

export interface AppointmentReward {
  rewardId: string | null;
  rewardName: string;
  pointsSpent: number;
  discountCents: number;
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
  /** The staff member, even outside their hours. Leave out for the first one free. */
  staffId?: string;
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
  /** Day and month only, both set or both null. */
  birthdayMonth: number | null;
  birthdayDay: number | null;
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
  minPoints: number | null;
  maxPoints: number | null;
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
  /** Loyalty balance; 0 while the program is off. */
  points: number;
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
  /** Number questions only: the smallest and largest answer allowed, each optional. */
  numberMin?: number | null;
  numberMax?: number | null;
  /** Date questions only: a date, a time, or both (DATE when not set). */
  dateMode?: DateMode | null;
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

export interface TenantView {
  id: string;
  slug: string;
  name: string;
  active: boolean;
  legacy: boolean;
  logoUrl: string | null;
}

export interface Me {
  id: string;
  email: string | null;
  /** Runs a business (then {@link business} is it). */
  owner: boolean;
  /** Runs the platform: adds businesses and invites their owners. */
  admin: boolean;
  business: TenantView | null;
}

export interface TenantSummary {
  id: string;
  slug: string;
  name: string;
  active: boolean;
  legacy: boolean;
  logoUrl: string | null;
  createdAt: string;
  owners: string[];
  invites: { id: string; email: string; expiresAt: string }[];
}

/** A business asking to join, from the public page. */
export interface SignupRequest {
  id: string;
  name: string;
  businessName: string;
  businessType: string;
  email: string;
  phone: string | null;
  language: string;
  message: string | null;
  status: 'NEW' | 'APPROVED' | 'DISMISSED';
  createdAt: string;
}

export interface Invitation {
  businessName: string;
  businessSlug: string;
  /** The invited address; only on the public look-up. */
  email?: string | null;
  /** en, pt or pl: the language the admin chose for this owner. */
  language?: string | null;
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

/** The business's own Google account, connected by its owner. */
export interface GoogleConnection {
  /** False until the server has a Google OAuth client. */
  available: boolean;
  connected: boolean;
  /** Google stopped accepting the permission; the owner has to connect again. */
  needsReconnect: boolean;
  email: string | null;
  calendarId: string | null;
  calendarName: string | null;
  lastError: string | null;
}

export interface GoogleCalendarOption {
  id: string;
  name: string;
  primary: boolean;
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

// ---- Loyalty -----------------------------------------------------------------------------------------

export type EarnMode = 'PER_VISIT' | 'PER_AMOUNT';
export type RewardType = 'DISCOUNT_AMOUNT' | 'DISCOUNT_PERCENT' | 'FREE_SERVICE';
export type LoyaltyReason = 'EARNED' | 'WELCOME' | 'BIRTHDAY' | 'REDEEMED' | 'EXPIRED' | 'MANUAL_ADJUSTMENT' | 'REVERSED';

export interface LoyaltySettings {
  enabled: boolean;
  earnMode: EarnMode;
  earnRate: number;
  /** Points older than this many months expire; null: never. */
  expireAfterMonths: number | null;
  welcomePoints: number;
  birthdayPoints: number | null;
}

export interface LoyaltyGroupTerms {
  groupId: string;
  groupName: string;
  optedOut: boolean;
  multiplier: number;
  /** Null inherits the business mode and rate. */
  earnMode: EarnMode | null;
  earnRate: number | null;
}

export interface LoyaltyReward {
  id: string;
  name: string;
  pointsCost: number;
  type: RewardType;
  serviceId: string | null;
  /** Cents for DISCOUNT_AMOUNT, percent for DISCOUNT_PERCENT. */
  value: number | null;
  active: boolean;
  sortOrder: number;
}

export interface LoyaltyRewardInput {
  name: string;
  pointsCost: number;
  type: RewardType;
  serviceId: string | null;
  value: number | null;
  active: boolean;
}

export interface LoyaltyConfig {
  settings: LoyaltySettings;
  groups: LoyaltyGroupTerms[];
  rewards: LoyaltyReward[];
}

export interface RewardGoal {
  rewardId: string;
  name: string;
  pointsCost: number;
  pointsToGo: number;
}

export interface LoyaltyEntry {
  id: number;
  points: number;
  reason: LoyaltyReason;
  appointmentId: string | null;
  rewardId: string | null;
  note: string | null;
  createdAt: string;
  createdBy: string;
  reversesId: number | null;
}

export interface ClientLoyalty {
  enabled: boolean;
  balance: number;
  nextReward: RewardGoal | null;
  history: LoyaltyEntry[];
  affordable: LoyaltyReward[];
}

export interface AppointmentLoyalty {
  enabled: boolean;
  canRedeem: boolean;
  /** Why rewards cannot be used now; null when they can. */
  reason: string | null;
  balance: number;
  used: AppointmentReward | null;
  affordable: LoyaltyReward[];
  nextReward: RewardGoal | null;
}

export interface LoyaltyOverview {
  enabled: boolean;
  clientsWithPoints: number;
  pointsOutstanding: number;
  top: { clientId: string; clientName: string; balance: number }[];
  recent: {
    id: number;
    clientId: string;
    clientName: string;
    points: number;
    reason: LoyaltyReason;
    note: string | null;
    rewardName: string | null;
    createdAt: string;
    createdBy: string;
  }[];
}
