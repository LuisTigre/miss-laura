import axios from 'axios';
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

export default api;
