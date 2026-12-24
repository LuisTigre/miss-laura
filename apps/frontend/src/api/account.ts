import { publicApi } from './client';

/** Makes the invited person's account with the password she chose; answers with the email to sign in with. */
export const startWithPassword = (token: string, password: string) =>
  publicApi.post<{ email: string }>(`/api/public/invites/${encodeURIComponent(token)}/password`, { password }).then((r) => r.data);

/** Emails a link to choose a new password, in this language. The answer is the same whether or not the account exists. */
export const requestPasswordReset = (email: string, language: string) =>
  publicApi.post('/api/public/password-reset', { email, language }).then(() => undefined);
