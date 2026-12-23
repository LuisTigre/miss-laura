import api, { publicApi } from './client';
import type { SignupRequest, TenantSummary } from './types';

export interface SignupInput {
  name: string;
  businessName: string;
  businessType: string;
  email: string;
  phone: string;
  language: string;
  message: string;
  /** Left empty by people; bots fill it in. */
  website: string;
}

export const sendSignup = (input: SignupInput) => publicApi.post('/api/public/signups', input).then(() => undefined);

export const listSignups = () => api.get<SignupRequest[]>('/api/admin/signups').then((r) => r.data);

export const approveSignup = (id: string, slug: string) =>
  api.post<TenantSummary>(`/api/admin/signups/${id}/approve`, { slug }).then((r) => r.data);

export const dismissSignup = (id: string) => api.post(`/api/admin/signups/${id}/dismiss`).then(() => undefined);
