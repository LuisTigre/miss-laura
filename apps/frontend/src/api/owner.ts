import api from './client';
import { downloadCsv } from '../lib/download';
import type {
  StaffInput,
  StaffMember,
  StaffRule,
  GoogleCalendarOption,
  GoogleConnection,
  Availability,
  BookingLink,
  Calendar,
  CalendarCheck,
  AppointmentStatus,
  Client,
  ClientDetail,
  ClientRow,
  ExportPurpose,
  AppointmentLoyalty,
  ClientLoyalty,
  LoyaltyConfig,
  LoyaltyGroupTerms,
  LoyaltyOverview,
  LoyaltyReward,
  LoyaltyRewardInput,
  LoyaltySettings,
  ClientPrice,
  ClientRules,
  DefaultSlot,
  Group,
  GroupInput,
  GroupServiceRow,
  LinkInput,
  MoveCheck,
  PersonalLinkInput,
  SlotOverride,
  SlotTime,
  Me,
  NewAppointment,
  NotificationLogEntry,
  NotificationSettings,
  OwnerAppointment,
  OwnerReview,
  OwnerReviewList,
  OwnerService,
  Segment,
  SegmentCounts,
  SegmentFilter,
  ServiceImportPreview,
  ServiceImportResult,
  ServiceInput,
  ServicesChange,
  Settings,
  BusinessProfile,
  Survey,
  SurveyInput,
  TimeBlock,
} from './types';

export const getMe = () => api.get<Me>('/api/me').then((r) => r.data);

export const listServices = () => api.get<OwnerService[]>('/api/owner/services').then((r) => r.data);
export const createService = (input: ServiceInput) => api.post<OwnerService>('/api/owner/services', input).then((r) => r.data);
export const updateService = (id: string, input: ServiceInput) =>
  api.put<OwnerService>(`/api/owner/services/${id}`, input).then((r) => r.data);

const uploadForm = (file: File) => {
  const form = new FormData();
  form.append('file', file);
  return form;
};
const multipart = { headers: { 'Content-Type': 'multipart/form-data' } };

export const previewServiceImport = (file: File) =>
  api.post<ServiceImportPreview>('/api/owner/services/import/preview', uploadForm(file), multipart).then((r) => r.data);
export const importServices = (file: File) =>
  api.post<ServiceImportResult>('/api/owner/services/import', uploadForm(file), multipart).then((r) => r.data);
export const downloadServiceImportTemplate = () =>
  api.get<Blob>('/api/owner/services/import/template', { responseType: 'blob' }).then((r) => r.data);

export const reorderServices = (ids: string[]) =>
  api.put<OwnerService[]>('/api/owner/services/order', { ids }).then((r) => r.data);

export const listCalendars = () => api.get<Calendar[]>('/api/owner/calendars').then((r) => r.data);
export const createCalendar = (name: string, color: string) =>
  api.post<Calendar>('/api/owner/calendars', { name, color }).then((r) => r.data);
export const updateCalendar = (id: string, name: string, color: string, active: boolean) =>
  api.put<Calendar>(`/api/owner/calendars/${id}`, { name, color, active }).then((r) => r.data);

export const listGroups = () => api.get<Group[]>('/api/owner/groups').then((r) => r.data);
export const createGroup = (input: GroupInput) => api.post<Group>('/api/owner/groups', input).then((r) => r.data);
export const updateGroup = (id: string, input: GroupInput) => api.put<Group>(`/api/owner/groups/${id}`, input).then((r) => r.data);
export const deleteGroup = (id: string) => api.delete(`/api/owner/groups/${id}`);
export const duplicateGroup = (id: string) => api.post<Group>(`/api/owner/groups/${id}/duplicate`).then((r) => r.data);
export const saveGroupServices = (id: string, services: GroupServiceRow[]) =>
  api.put<Group>(`/api/owner/groups/${id}/services`, { services }).then((r) => r.data);
export const checkCalendarMove = (groupId: string, calendarId: string) =>
  api.get<MoveCheck>(`/api/owner/groups/${groupId}/calendar-move-check`, { params: { calendarId } }).then((r) => r.data);

export const getGroupSlots = (groupId: string) =>
  api.get<{ slots: SlotTime[] }>(`/api/owner/groups/${groupId}/slots`).then((r) => r.data.slots);
export const getSlotRules = (groupId: string) =>
  api.get<{ slots: DefaultSlot[] }>(`/api/owner/groups/${groupId}/slot-rules`).then((r) => r.data.slots);
export const saveSlotRules = (groupId: string, slots: { slotId: string; enabled: boolean }[]) =>
  api.put<{ slots: DefaultSlot[] }>(`/api/owner/groups/${groupId}/slot-rules`, { slots }).then((r) => r.data.slots);
export const saveGroupSlots = (groupId: string, slots: SlotTime[]) =>
  api.put<{ slots: SlotTime[] }>(`/api/owner/groups/${groupId}/slots`, { slots }).then((r) => r.data.slots);
export const listSlotOverrides = (from: string, to: string, groupId?: string) =>
  api.get<SlotOverride[]>('/api/owner/slot-overrides', { params: { from, to, groupId } }).then((r) => r.data);
export const saveSlotOverride = (date: string, groupId: string | null, closed: boolean, startTimes: string[]) =>
  api.put<SlotOverride>('/api/owner/slot-overrides', { date, groupId, closed, startTimes }).then((r) => r.data);
export const deleteSlotOverride = (id: string) => api.delete(`/api/owner/slot-overrides/${id}`);

export const listLinks = (params: { groupId?: string; clientId?: string; includeInactive?: boolean }) =>
  api.get<BookingLink[]>('/api/owner/booking-links', { params }).then((r) => r.data);
export const createLink = (input: LinkInput) => api.post<BookingLink>('/api/owner/booking-links', input).then((r) => r.data);
export const updateLink = (id: string, input: LinkInput) =>
  api.put<BookingLink>(`/api/owner/booking-links/${id}`, input).then((r) => r.data);
export const revokeLink = (id: string) => api.post<BookingLink>(`/api/owner/booking-links/${id}/revoke`).then((r) => r.data);
export const regenerateLink = (id: string) => api.post<BookingLink>(`/api/owner/booking-links/${id}/regenerate`).then((r) => r.data);
export const updateLinkAccess = (id: string, expiresAt: string | null, maxBookings: number | null) =>
  api.put<BookingLink>(`/api/owner/booking-links/${id}/access`, { expiresAt, maxBookings }).then((r) => r.data);
export const createPersonalLink = (input: PersonalLinkInput) =>
  api.post<BookingLink>('/api/owner/booking-links/personal', input).then((r) => r.data);

export const listTimeBlocks = (from: string, to: string) =>
  api.get<TimeBlock[]>('/api/owner/time-blocks', { params: { from, to } }).then((r) => r.data);
export const createTimeBlock = (startAt: string, endAt: string, reason: string, calendarId: string | null) =>
  api.post<TimeBlock>('/api/owner/time-blocks', { startAt, endAt, reason, calendarId }).then((r) => r.data);
export const deleteTimeBlock = (id: string) => api.delete(`/api/owner/time-blocks/${id}`);

export const listAppointments = (from: string, to: string, status?: AppointmentStatus) =>
  api.get<OwnerAppointment[]>('/api/owner/appointments', { params: { from, to, status } }).then((r) => r.data);
export const createAppointment = (input: NewAppointment) =>
  api.post<OwnerAppointment>('/api/owner/appointments', input).then((r) => r.data);
export const rescheduleAppointment = (id: string, startAt: string) =>
  api.post<OwnerAppointment>(`/api/owner/appointments/${id}/reschedule`, { startAt }).then((r) => r.data);
export const cancelAppointment = (id: string) =>
  api.post<OwnerAppointment>(`/api/owner/appointments/${id}/cancel`).then((r) => r.data);
export const setAppointmentStatus = (id: string, status: AppointmentStatus) =>
  api.post<OwnerAppointment>(`/api/owner/appointments/${id}/status`, { status }).then((r) => r.data);
export const setAppointmentStaff = (id: string, staffId: string | null) =>
  api.put<OwnerAppointment>(`/api/owner/appointments/${id}/staff`, { staffId }).then((r) => r.data);

export const listStaff = () => api.get<StaffMember[]>('/api/owner/staff').then((r) => r.data);
export const createStaff = (input: StaffInput) => api.post<StaffMember>('/api/owner/staff', input).then((r) => r.data);
export const updateStaff = (id: string, input: StaffInput) => api.put<StaffMember>(`/api/owner/staff/${id}`, input).then((r) => r.data);
export const deleteStaff = (id: string) => api.delete(`/api/owner/staff/${id}`);
export const getGroupStaffRule = (groupId: string) =>
  api.get<StaffRule>(`/api/owner/groups/${groupId}/staff-rule`).then((r) => r.data);
export const saveGroupStaffRule = (groupId: string, rule: StaffRule) =>
  api.put<StaffRule>(`/api/owner/groups/${groupId}/staff-rule`, rule).then((r) => r.data);
export const getLinkStaffRule = (linkId: string) =>
  api.get<StaffRule>(`/api/owner/booking-links/${linkId}/staff-rule`).then((r) => r.data);
export const saveLinkStaffRule = (linkId: string, rule: StaffRule) =>
  api.put<StaffRule>(`/api/owner/booking-links/${linkId}/staff-rule`, rule).then((r) => r.data);

export const saveOwnerNotes = (id: string, ownerNotes: string) =>
  api.patch<OwnerAppointment>(`/api/owner/appointments/${id}/notes`, { ownerNotes }).then((r) => r.data);

export interface OwnerSlotQuery {
  groupId: string;
  serviceId?: string;
  durationMinutes?: number;
  /** Only this staff member's free times. */
  staffId?: string;
}

export const getOwnerAvailability = (query: OwnerSlotQuery, from: string, to: string, excludeAppointmentId?: string) =>
  api.get<Availability>('/api/owner/availability', { params: { ...query, from, to, excludeAppointmentId } }).then((r) => r.data);

export const searchClients = (q: string) => api.get<Client[]>('/api/owner/clients', { params: { q } }).then((r) => r.data);
export const getClient = (id: string) => api.get<ClientDetail>(`/api/owner/clients/${id}`).then((r) => r.data);
export const updateClient = (id: string, input: Pick<Client, 'fullName' | 'phone' | 'email' | 'instagram' | 'notes'>) =>
  api.put<Client>(`/api/owner/clients/${id}`, input).then((r) => r.data);
export const setClientGroup = (id: string, groupId: string | null) =>
  api.put<Client>(`/api/owner/clients/${id}/group`, { groupId }).then((r) => r.data);
export const setClientBlocked = (id: string, blocked: boolean) =>
  api.put<Client>(`/api/owner/clients/${id}/booking-blocked`, { blocked }).then((r) => r.data);
export const saveClientRules = (id: string, rules: ClientRules) =>
  api.put<Client>(`/api/owner/clients/${id}/rules`, rules).then((r) => r.data);

export const getProfile = () => api.get<BusinessProfile>('/api/owner/settings/profile').then((r) => r.data);
export const saveProfile = (profile: BusinessProfile) =>
  api.put<BusinessProfile>('/api/owner/settings/profile', profile).then((r) => r.data);

/** Uploads an image and returns its public address; it is used once saved where it belongs (e.g. the profile). */
export const uploadImage = (kind: 'logo' | 'cover' | 'service', file: Blob) => {
  const body = new FormData();
  body.append('kind', kind);
  body.append('file', file, `${kind}.webp`);
  // Without this the instance's JSON content type would turn the form into JSON; the browser adds the boundary.
  return api.post<{ url: string }>('/api/owner/images', body, { headers: { 'Content-Type': 'multipart/form-data' } }).then((r) => r.data.url);
};

export const getSettings = () => api.get<Settings>('/api/owner/settings').then((r) => r.data);
export const saveSettings = (settings: Settings) => api.put<Settings>('/api/owner/settings', settings).then((r) => r.data);

export const getNotificationSettings = () =>
  api.get<NotificationSettings>('/api/owner/notifications/settings').then((r) => r.data);
export const saveNotificationSettings = (input: Pick<NotificationSettings, 'ownerEmail' | 'emailEnabled' | 'ownerCopyEnabled' | 'reminderEmailEnabled' | 'reminderHours' | 'reminderSmsEnabled' | 'calendarSyncEnabled' | 'reviewRequestEnabled'>) =>
  api.put<NotificationSettings>('/api/owner/notifications/settings', input).then((r) => r.data);
/** Remembers the language the owner uses here, so her own emails are written in it. */
export const saveOwnerLanguage = (language: string) =>
  api.put<{ language: string }>('/api/owner/notifications/language', { language }).then((r) => r.data);
export const listNotificationLog = () => api.get<NotificationLogEntry[]>('/api/owner/notifications/log').then((r) => r.data);
export const sendTestEmail = () => api.post<NotificationLogEntry>('/api/owner/notifications/test-email').then((r) => r.data);
export const sendTestSms = () => api.post<NotificationLogEntry>('/api/owner/notifications/test-sms').then((r) => r.data);
export const checkCalendar = () => api.post<CalendarCheck>('/api/owner/notifications/calendar/check').then((r) => r.data);
export const getGoogleConnection = () => api.get<GoogleConnection>('/api/owner/integrations/google').then((r) => r.data);
export const startGoogleConnection = () => api.post<{ url: string }>('/api/owner/integrations/google/start').then((r) => r.data.url);
export const listGoogleCalendars = () => api.get<GoogleCalendarOption[]>('/api/owner/integrations/google/calendars').then((r) => r.data);
export const chooseGoogleCalendar = (calendarId: string, calendarName: string) =>
  api.put<GoogleConnection>('/api/owner/integrations/google/calendar', { calendarId, calendarName }).then((r) => r.data);
export const disconnectGoogle = () => api.delete('/api/owner/integrations/google').then(() => undefined);
export const syncCalendar = () => api.post<{ queued: number }>('/api/owner/notifications/calendar/sync').then((r) => r.data);
export const retryNotification = (id: string) =>
  api.post<NotificationLogEntry>(`/api/owner/notifications/${id}/retry`).then((r) => r.data);

export const markDepositPaid = (id: string) =>
  api.post<OwnerAppointment>(`/api/owner/appointments/${id}/deposit-paid`).then((r) => r.data);

export const listReviews = () => api.get<OwnerReviewList>('/api/owner/reviews').then((r) => r.data);
export const setReviewHidden = (id: string, hidden: boolean) =>
  api.put<OwnerReview>(`/api/owner/reviews/${id}/visibility`, { hidden }).then((r) => r.data);
export const replyToReview = (id: string, reply: string) => api.put<OwnerReview>(`/api/owner/reviews/${id}/reply`, { reply }).then((r) => r.data);

export const markManualPaid = (id: string) =>
  api.post<OwnerAppointment>(`/api/owner/appointments/${id}/mark-paid`).then((r) => r.data);
export const saveAgreedPrice = (id: string, agreedPriceCents: number | null) =>
  api.put<OwnerAppointment>(`/api/owner/appointments/${id}/agreed-price`, { agreedPriceCents }).then((r) => r.data);

export const listSurveys = () => api.get<Survey[]>('/api/owner/surveys').then((r) => r.data);
export const getSurvey = (id: string) => api.get<Survey>(`/api/owner/surveys/${id}`).then((r) => r.data);
export const createSurvey = (input: SurveyInput) => api.post<Survey>('/api/owner/surveys', input).then((r) => r.data);
export const updateSurvey = (id: string, input: SurveyInput) => api.put<Survey>(`/api/owner/surveys/${id}`, input).then((r) => r.data);
export const duplicateSurvey = (id: string) => api.post<Survey>(`/api/owner/surveys/${id}/duplicate`).then((r) => r.data);
export const deleteSurvey = (id: string) => api.delete(`/api/owner/surveys/${id}`);

export const getClientPrices = (id: string) =>
  api.get<{ prices: ClientPrice[] }>(`/api/owner/clients/${id}/prices`).then((r) => r.data.prices);
export const saveClientPrices = (id: string, prices: ClientPrice[]) =>
  api.put<{ prices: ClientPrice[] }>(`/api/owner/clients/${id}/prices`, { prices }).then((r) => r.data.prices);

// ---- Clients area: directory, segments, CSV, consent, services done ----------------------------------------

/** Filters as query parameters; a list is sent as repeated parameters, which is what the server reads. */
export function filterParams(filter: SegmentFilter, extra: Record<string, string | undefined> = {}): URLSearchParams {
  const params = new URLSearchParams();
  filter.serviceIds.forEach((id) => params.append('services', id));
  if (filter.serviceIds.length > 0) params.set('serviceMatch', filter.serviceMatch);
  if (filter.groupId) params.set('group', filter.groupId);
  if (filter.lastVisitBefore) params.set('lastVisitBefore', filter.lastVisitBefore);
  if (filter.lastVisitAfter) params.set('lastVisitAfter', filter.lastVisitAfter);
  if (filter.notSeenForMonths !== null) params.set('notSeenForMonths', String(filter.notSeenForMonths));
  if (filter.minVisits !== null) params.set('minVisits', String(filter.minVisits));
  if (filter.maxVisits !== null) params.set('maxVisits', String(filter.maxVisits));
  if (filter.marketingConsent !== null) params.set('marketingConsent', String(filter.marketingConsent));
  if (filter.minPoints !== null) params.set('minPoints', String(filter.minPoints));
  if (filter.maxPoints !== null) params.set('maxPoints', String(filter.maxPoints));
  Object.entries(extra).forEach(([key, value]) => value && params.set(key, value));
  return params;
}

export const listClientRows = (filter: SegmentFilter, q: string) =>
  api.get<ClientRow[]>('/api/owner/clients/directory', { params: filterParams(filter, { q }) }).then((r) => r.data);

export const exportClients = (filter: SegmentFilter, q: string, purpose: ExportPurpose) =>
  downloadCsv('/api/owner/clients/export.csv', filterParams(filter, { q, purpose }));

export const setClientConsent = (id: string, consent: boolean) =>
  api.put<Client>(`/api/owner/clients/${id}/marketing-consent`, { consent }).then((r) => r.data);

export const listSegments = () => api.get<Segment[]>('/api/owner/segments').then((r) => r.data);
export const createSegment = (name: string, filter: SegmentFilter) =>
  api.post<Segment>('/api/owner/segments', { name, filter }).then((r) => r.data);
export const updateSegment = (id: string, name: string, filter: SegmentFilter) =>
  api.put<Segment>(`/api/owner/segments/${id}`, { name, filter }).then((r) => r.data);
export const deleteSegment = (id: string) => api.delete(`/api/owner/segments/${id}`);
export const previewSegment = (filter: SegmentFilter) =>
  api.post<SegmentCounts>('/api/owner/segments/preview', filter).then((r) => r.data);
export const exportSegment = (id: string, purpose: ExportPurpose) =>
  downloadCsv(`/api/owner/segments/${id}/export.csv`, new URLSearchParams({ purpose }));

export const attachService = (appointmentId: string, serviceId: string, priceCents?: number) =>
  api.post<ServicesChange>(`/api/owner/appointments/${appointmentId}/services`, { serviceId, priceCents }).then((r) => r.data);
export const editServicePrice = (appointmentId: string, rowId: string, priceCents: number) =>
  api.put<ServicesChange>(`/api/owner/appointments/${appointmentId}/services/${rowId}`, { priceCents }).then((r) => r.data);
export const removeService = (appointmentId: string, rowId: string) =>
  api.delete<ServicesChange>(`/api/owner/appointments/${appointmentId}/services/${rowId}`).then((r) => r.data);
export const applyServiceLength = (appointmentId: string) =>
  api.post<OwnerAppointment>(`/api/owner/appointments/${appointmentId}/services/apply-length`).then((r) => r.data);

// ---- Loyalty ------------------------------------------------------------------------------------------

export const getLoyaltyConfig = () => api.get<LoyaltyConfig>('/api/owner/loyalty').then((r) => r.data);
export const saveLoyaltySettings = (settings: LoyaltySettings) =>
  api.put<LoyaltySettings>('/api/owner/loyalty/settings', settings).then((r) => r.data);
export const saveLoyaltyGroupTerms = (terms: Omit<LoyaltyGroupTerms, 'groupName'>) =>
  api.put<LoyaltyGroupTerms>(`/api/owner/loyalty/groups/${terms.groupId}`, terms).then((r) => r.data);
export const createLoyaltyReward = (input: LoyaltyRewardInput) =>
  api.post<LoyaltyReward>('/api/owner/loyalty/rewards', input).then((r) => r.data);
export const updateLoyaltyReward = (id: string, input: LoyaltyRewardInput) =>
  api.put<LoyaltyReward>(`/api/owner/loyalty/rewards/${id}`, input).then((r) => r.data);
export const getLoyaltyOverview = () => api.get<LoyaltyOverview>('/api/owner/loyalty/overview').then((r) => r.data);

export const getClientLoyalty = (clientId: string) =>
  api.get<ClientLoyalty>(`/api/owner/clients/${clientId}/loyalty`).then((r) => r.data);
export const adjustClientPoints = (clientId: string, points: number, note: string) =>
  api.post<ClientLoyalty>(`/api/owner/clients/${clientId}/loyalty/adjust`, { points, note }).then((r) => r.data);
export const saveClientBirthday = (clientId: string, month: number | null, day: number | null) =>
  api.put<Client>(`/api/owner/clients/${clientId}/birthday`, { month, day }).then((r) => r.data);

export const getAppointmentLoyalty = (appointmentId: string) =>
  api.get<AppointmentLoyalty>(`/api/owner/appointments/${appointmentId}/loyalty`).then((r) => r.data);
export const redeemReward = (appointmentId: string, rewardId: string) =>
  api.post<ServicesChange>(`/api/owner/appointments/${appointmentId}/loyalty/redeem`, { rewardId }).then((r) => r.data);
export const undoReward = (appointmentId: string) =>
  api.delete<ServicesChange>(`/api/owner/appointments/${appointmentId}/loyalty/redeem`).then((r) => r.data);
