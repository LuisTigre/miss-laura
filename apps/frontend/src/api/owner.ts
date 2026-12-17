import api from './client';
import type {
  Availability,
  BookingLink,
  Calendar,
  CalendarCheck,
  AppointmentStatus,
  Client,
  ClientDetail,
  ClientPrice,
  ClientRules,
  Group,
  GroupInput,
  GroupServiceRow,
  HoursRange,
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
  ServiceInput,
  Settings,
  Survey,
  SurveyInput,
  TimeBlock,
} from './types';

export const getMe = () => api.get<Me>('/api/me').then((r) => r.data);

export const listServices = () => api.get<OwnerService[]>('/api/owner/services').then((r) => r.data);
export const createService = (input: ServiceInput) => api.post<OwnerService>('/api/owner/services', input).then((r) => r.data);
export const updateService = (id: string, input: ServiceInput) =>
  api.put<OwnerService>(`/api/owner/services/${id}`, input).then((r) => r.data);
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
export const duplicateGroup = (id: string) => api.post<Group>(`/api/owner/groups/${id}/duplicate`).then((r) => r.data);
export const saveGroupServices = (id: string, services: GroupServiceRow[]) =>
  api.put<Group>(`/api/owner/groups/${id}/services`, { services }).then((r) => r.data);
export const checkCalendarMove = (groupId: string, calendarId: string) =>
  api.get<MoveCheck>(`/api/owner/groups/${groupId}/calendar-move-check`, { params: { calendarId } }).then((r) => r.data);

export const getGroupSlots = (groupId: string) =>
  api.get<{ slots: SlotTime[] }>(`/api/owner/groups/${groupId}/slots`).then((r) => r.data.slots);
export const saveGroupSlots = (groupId: string, slots: SlotTime[]) =>
  api.put<{ slots: SlotTime[] }>(`/api/owner/groups/${groupId}/slots`, { slots }).then((r) => r.data.slots);
export const getGroupWindows = (groupId: string) =>
  api.get<{ windows: HoursRange[] }>(`/api/owner/groups/${groupId}/open-windows`).then((r) => r.data.windows);
export const saveGroupWindows = (groupId: string, windows: HoursRange[]) =>
  api.put<{ windows: HoursRange[] }>(`/api/owner/groups/${groupId}/open-windows`, { windows }).then((r) => r.data.windows);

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
export const saveOwnerNotes = (id: string, ownerNotes: string) =>
  api.patch<OwnerAppointment>(`/api/owner/appointments/${id}/notes`, { ownerNotes }).then((r) => r.data);

export interface OwnerSlotQuery {
  groupId: string;
  serviceId?: string;
  durationMinutes?: number;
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

export const getSettings = () => api.get<Settings>('/api/owner/settings').then((r) => r.data);
export const saveSettings = (settings: Settings) => api.put<Settings>('/api/owner/settings', settings).then((r) => r.data);

export const getNotificationSettings = () =>
  api.get<NotificationSettings>('/api/owner/notifications/settings').then((r) => r.data);
export const saveNotificationSettings = (input: Pick<NotificationSettings, 'ownerEmail' | 'emailEnabled' | 'ownerCopyEnabled' | 'reminderEmailEnabled' | 'reminderHours' | 'reminderSmsEnabled' | 'calendarSyncEnabled' | 'reviewRequestEnabled'>) =>
  api.put<NotificationSettings>('/api/owner/notifications/settings', input).then((r) => r.data);
export const listNotificationLog = () => api.get<NotificationLogEntry[]>('/api/owner/notifications/log').then((r) => r.data);
export const sendTestEmail = () => api.post<NotificationLogEntry>('/api/owner/notifications/test-email').then((r) => r.data);
export const sendTestSms = () => api.post<NotificationLogEntry>('/api/owner/notifications/test-sms').then((r) => r.data);
export const checkCalendar = () => api.post<CalendarCheck>('/api/owner/notifications/calendar/check').then((r) => r.data);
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
