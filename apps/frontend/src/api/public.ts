import { currentLang } from '../i18n';
import { publicApi } from './client';
import type {
  Availability,
  BookingRequest,
  PaymentConfig,
  PublicAppointment,
  PublicBusiness,
  PublicReview,
  PublicReviewList,
  PublicLinkPage,
  PublicLinkSummary,
  ReviewInvitation,
} from './types';

export const getBusiness = () => publicApi.get<PublicBusiness>('/api/public/business').then((r) => r.data);

export const getLinks = () => publicApi.get<PublicLinkSummary[]>('/api/public/links').then((r) => r.data);

export const getLinkPage = (slug: string) =>
  publicApi.get<PublicLinkPage>(`/api/public/links/${encodeURIComponent(slug)}`).then((r) => r.data);

export const getAvailability = (link: string, service: string | undefined, from: string, to: string, staff?: string) =>
  publicApi.get<Availability>('/api/public/availability', { params: { link, service, staff, from, to } }).then((r) => r.data);

export const bookAppointment = (request: BookingRequest) =>
  publicApi.post<PublicAppointment>('/api/public/appointments', { language: currentLang(), ...request }).then((r) => r.data);

export const getBooking = (token: string) =>
  publicApi.get<PublicAppointment>(`/api/public/appointments/${encodeURIComponent(token)}`).then((r) => r.data);

export const cancelBooking = (token: string) =>
  publicApi.post<PublicAppointment>(`/api/public/appointments/${encodeURIComponent(token)}/cancel`).then((r) => r.data);

export const getPaymentConfig = () => publicApi.get<PaymentConfig>('/api/public/payments/config').then((r) => r.data);

export const getReviews = (limit = 20) => publicApi.get<PublicReviewList>('/api/public/reviews', { params: { limit } }).then((r) => r.data);

export const getReviewInvitation = (token: string) =>
  publicApi.get<ReviewInvitation>(`/api/public/reviews/${encodeURIComponent(token)}`).then((r) => r.data);

export const submitReview = (token: string, rating: number, comment: string) =>
  publicApi.post<PublicReview>(`/api/public/reviews/${encodeURIComponent(token)}`, { rating, comment: comment.trim() || null }).then((r) => r.data);
