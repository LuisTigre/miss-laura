import axios from 'axios';
import { demoAdapter, isDemoPath } from '../lib/demo';
import { publicScope } from '../lib/publicScope';
import { supabase } from '../lib/supabase';

const apiBaseUrl = (import.meta.env.VITE_API_BASE_URL ?? '').trim();

const api = axios.create({
  // Same origin by default: the Vite proxy (dev) or the Vercel rewrite (production) forwards /api.
  baseURL: apiBaseUrl,
  headers: { 'Content-Type': 'application/json' },
});

// Every request carries the current Supabase access token. supabase-js refreshes it on its own.
api.interceptors.request.use(async (config) => {
  const { data } = await supabase.auth.getSession();
  const token = data.session?.access_token;
  if (token) {
    config.headers.set('Authorization', `Bearer ${token}`);
  }
  return config;
});

/** For the public booking pages: never sends a token, so a stale owner session cannot break booking. */
export const publicApi = axios.create({
  baseURL: apiBaseUrl,
  headers: { 'Content-Type': 'application/json' },
});

// Tells the backend which business the page is for, unless the call already names its link.
publicApi.interceptors.request.use((config) => {
  const params = { ...publicScope(), ...(config.params ?? {}) };
  config.params = params;
  // The demos on the public page answer in the browser: nothing reaches the server.
  if (isDemoPath()) config.adapter = demoAdapter;
  return config;
});

export default api;
