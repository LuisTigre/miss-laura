import api from './client';
import type {
  Availability,
  AvailabilityException,
  CalendarCheck,
  AppointmentStatus,
  Client,
  ClientDetail,
  HoursRange,
  Me,
  NewAppointment,
  NewAvailabilityException,
  NotificationLogEntry,
  NotificationSettings,
  OwnerAppointment,
  OwnerReview,
  OwnerReviewList,
  OwnerService,
  ServiceInput,
  Settings,
  TimeBlock,
} from './types';

export const getMe = () => api.get<Me>('/api/me').then((r) => r.data);

export const listServices = () => api.get<OwnerService[]>('/api/owner/services').then((r) => r.data);
export const createService = (input: ServiceInput) => api.post<OwnerService>('/api/owner/services', input).then((r) => r.data);
export const updateService = (id: string, input: ServiceInput) =>
  api.put<OwnerService>(`/api/owner/services/${id}`, input).then((r) => r.data);
export const reorderServices = (ids: string[]) =>
  api.put<OwnerService[]>('/api/owner/services/order', { ids }).then((r) => r.data);

export const getWeeklyHours = () => api.get<{ ranges: HoursRange[] }>('/api/owner/weekly-hours').then((r) => r.data.ranges);
export const saveWeeklyHours = (ranges: HoursRange[]) =>
  api.put<{ ranges: HoursRange[] }>('/api/owner/weekly-hours', { ranges }).then((r) => r.data.ranges);

export const listAvailabilityExceptions = (from: string, to: string) =>
  api.get<AvailabilityException[]>('/api/owner/availability-exceptions', { params: { from, to } }).then((r) => r.data);
export const createAvailabilityException = (input: NewAvailabilityException) =>
  api.post<AvailabilityException>('/api/owner/availability-exceptions', input).then((r) => r.data);
export const deleteAvailabilityException = (id: string) => api.delete(`/api/owner/availability-exceptions/${id}`);

export const listTimeBlocks = (from: string, to: string) =>
  api.get<TimeBlock[]>('/api/owner/time-blocks', { params: { from, to } }).then((r) => r.data);
export const createTimeBlock = (startAt: string, endAt: string, reason: string) =>
  api.post<TimeBlock>('/api/owner/time-blocks', { startAt, endAt, reason }).then((r) => r.data);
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

export const getOwnerAvailability = (durationMinutes: number, from: string, to: string, excludeAppointmentId?: string) =>
  api.get<Availability>('/api/owner/availability', { params: { durationMinutes, from, to, excludeAppointmentId } }).then((r) => r.data);

export const searchClients = (q: string) => api.get<Client[]>('/api/owner/clients', { params: { q } }).then((r) => r.data);
export const getClient = (id: string) => api.get<ClientDetail>(`/api/owner/clients/${id}`).then((r) => r.data);
export const updateClient = (id: string, input: Omit<Client, 'id' | 'createdAt'>) =>
  api.put<Client>(`/api/owner/clients/${id}`, input).then((r) => r.data);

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
