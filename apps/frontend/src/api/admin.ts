import api, { publicApi } from './client';
import type { Invitation, TenantSummary } from './types';

export const listTenants = () => api.get<TenantSummary[]>('/api/admin/tenants').then((r) => r.data);

export const createTenant = (input: { name: string; slug: string; ownerEmail: string; language: string }) =>
  api.post<TenantSummary>('/api/admin/tenants', input).then((r) => r.data);

export const inviteOwner = (id: string, email: string, language: string) =>
  api.post<TenantSummary>(`/api/admin/tenants/${id}/invites`, { email, language }).then((r) => r.data);

export const setTenantActive = (id: string, active: boolean) =>
  api.put<TenantSummary>(`/api/admin/tenants/${id}/active`, { active }).then((r) => r.data);

export const getInvitation = (token: string) =>
  publicApi.get<Invitation>(`/api/public/invites/${encodeURIComponent(token)}`).then((r) => r.data);

export const acceptInvitation = (token: string) =>
  api.post<Invitation>(`/api/invites/${encodeURIComponent(token)}/accept`).then((r) => r.data);
