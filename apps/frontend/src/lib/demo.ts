import type { AxiosAdapter, AxiosResponse, InternalAxiosRequestConfig } from 'axios';
import type { BookingRequest, PublicAppointment, PublicBusiness, PublicLinkPage, PublicReview, PublicService } from '../api/types';
import { t } from '../i18n';

/**
 * The demos on the public page: the real booking page, run on sample businesses in the browser. Calls to the server are
 * answered here, so a visitor can book from start to end and nothing is saved anywhere.
 */

export interface DemoNiche {
  key: string;
  business: string;
  color: string;
  icon: string;
  /** Length in minutes and price in grosz of each service; their names come from the dictionary. */
  services: { minutes: number; price: number }[];
  /** Start times offered each working day. */
  times: string[];
}

export const DEMOS: DemoNiche[] = [
  { key: 'massage', business: 'Studio Zen', color: '#0f766e', icon: 'spa', services: [{ minutes: 60, price: 20000 }, { minutes: 90, price: 28000 }, { minutes: 75, price: 25000 }], times: ['09:00', '10:30', '13:00', '15:00', '17:00'] },
  { key: 'lessons', business: 'English with Kate', color: '#2563eb', icon: 'school', services: [{ minutes: 30, price: 5000 }, { minutes: 60, price: 12000 }, { minutes: 90, price: 17000 }], times: ['08:00', '12:00', '16:00', '17:00', '18:00', '19:00'] },
  { key: 'nails', business: 'Nail Bar Lila', color: '#db2777', icon: 'brush', services: [{ minutes: 60, price: 12000 }, { minutes: 75, price: 15000 }, { minutes: 120, price: 22000 }], times: ['09:00', '11:00', '13:30', '16:00'] },
  { key: 'braids', business: 'Braids Studio', color: '#a8578f', icon: 'content_cut', services: [{ minutes: 240, price: 45000 }, { minutes: 120, price: 20000 }, { minutes: 300, price: 55000 }], times: ['09:00', '14:00'] },
  { key: 'trainer', business: 'Fit with Ricardo', color: '#ea580c', icon: 'fitness_center', services: [{ minutes: 60, price: 15000 }, { minutes: 45, price: 10000 }, { minutes: 30, price: 8000 }], times: ['07:00', '08:00', '12:00', '17:00', '18:00', '19:00'] },
];

const ZONE = 'Europe/Warsaw';

export function isDemoPath(pathname: string = window.location.pathname): boolean {
  return pathname.startsWith('/demo/');
}

export function demoOf(pathname: string = window.location.pathname): DemoNiche | undefined {
  const key = pathname.split('/')[2];
  return DEMOS.find((d) => d.key === key);
}

function services(d: DemoNiche): PublicService[] {
  return d.services.map((s, i) => ({
    id: `${d.key}-${i}`,
    name: t(`demo.${d.key}.s${i + 1}`),
    description: t(`demo.${d.key}.d${i + 1}`),
    durationMinutes: s.minutes,
    priceCents: s.price,
    depositCents: 0,
    currency: 'PLN',
    photoUrls: [],
  }));
}

function business(d: DemoNiche): PublicBusiness {
  return {
    name: d.business,
    intro: t(`demo.${d.key}.intro`),
    contactPhone: '+48 600 000 000',
    instagramHandle: null,
    timeZone: ZONE,
    maxAdvanceDays: 30,
    cancellationNoticeHours: 24,
    slug: `demo/${d.key}`,
    legacy: false,
    logoUrl: null,
    coverUrl: null,
    brandColor: d.color,
    whatsapp: null,
    address: null,
  };
}

function page(d: DemoNiche): PublicLinkPage {
  return {
    slug: d.key,
    name: d.business,
    description: null,
    businessName: d.business,
    bookingIntro: t(`demo.${d.key}.intro`),
    timeZone: ZONE,
    serviceSelection: 'CLIENT_CHOOSES',
    displayStyle: 'LIST',
    showPrices: true,
    maxAdvanceDays: 30,
    cancellationNoticeHours: 24,
    services: services(d),
    timeOnlyDurationMinutes: null,
    prefill: null,
    personal: false,
    askAgreedPrice: false,
    survey: null,
    paymentModes: ['MANUAL'],
    manualPaymentInstructions: t('demo.payOnSite'),
    loyalty: null,
    staffChoice: 'AUTOMATIC',
    staff: [],
  } as PublicLinkPage;
}

/** The UTC instant of a wall-clock time in Warsaw on that day. */
function warsaw(day: string, time: string): string {
  const guess = new Date(`${day}T${time}:00Z`);
  const shown = new Intl.DateTimeFormat('en-GB', { timeZone: ZONE, hour: '2-digit', minute: '2-digit', hourCycle: 'h23' }).format(guess);
  const [h, m] = shown.split(':').map(Number);
  const [wantH, wantM] = time.split(':').map(Number);
  return new Date(guess.getTime() - ((h - wantH) * 60 + (m - wantM)) * 60000).toISOString();
}

function availability(d: DemoNiche, from: string, to: string) {
  const days: Record<string, string[]> = {};
  const start = new Date(`${from}T12:00:00Z`);
  const end = new Date(`${to}T12:00:00Z`);
  const now = Date.now();
  for (let day = start; day <= end; day = new Date(day.getTime() + 86400000)) {
    const key = day.toISOString().slice(0, 10);
    const weekday = day.getUTCDay();
    if (weekday === 0) continue;
    // A few times are already taken, so the calendar looks like a real one.
    const free = d.times.filter((_, i) => (day.getUTCDate() + i) % 4 !== 0).map((time) => warsaw(key, time)).filter((iso) => Date.parse(iso) > now + 3600000);
    if (free.length) days[key] = free;
  }
  return { linkSlug: d.key, timeZone: ZONE, durationMinutes: d.services[0].minutes, days };
}

function reviews(d: DemoNiche): { average: number; count: number; reviews: PublicReview[] } {
  const names = ['Ana K.', 'Maria S.', 'Julia N.'];
  const list = [5, 5, 4].map((rating, i) => ({
    id: `${d.key}-r${i}`,
    rating,
    comment: t(`demo.review${i + 1}`),
    authorName: names[i],
    serviceName: t(`demo.${d.key}.s${i + 1}`),
    createdAt: new Date(Date.now() - (i + 1) * 9 * 86400000).toISOString(),
    ownerReply: null,
    ownerRepliedAt: null,
  }));
  return { average: 4.7, count: list.length, reviews: list };
}

function booked(d: DemoNiche, request: BookingRequest): PublicAppointment {
  const service = services(d).find((s) => s.id === request.serviceId) ?? services(d)[0];
  return {
    cancelToken: 'demo',
    serviceName: service.name,
    startAt: request.startAt,
    endAt: new Date(Date.parse(request.startAt) + service.durationMinutes * 60000).toISOString(),
    status: 'CONFIRMED',
    priceCents: service.priceCents ?? 0,
    currency: 'PLN',
    fullName: request.fullName || 'Demo',
    cancellable: true,
    cancellationMessage: null,
    depositCents: 0,
    paidCents: 0,
    paymentUrl: null,
    paymentExpiresAt: null,
    showPrices: true,
    agreedPriceCents: null,
    paymentMode: 'MANUAL',
    manualPaymentInstructions: t('demo.payOnSite'),
    answers: [],
    cancellationNoticeHours: 24,
    linkName: null,
    staffName: null,
  };
}

/** Answers the booking page's calls for a demo, a moment later as a server would. */
export const demoAdapter: AxiosAdapter = async (config: InternalAxiosRequestConfig) => {
  const d = demoOf() ?? DEMOS[0];
  const url = config.url ?? '';
  const params = (config.params ?? {}) as Record<string, string>;
  let data: unknown = [];
  if (url.endsWith('/api/public/business')) data = business(d);
  else if (url.startsWith('/api/public/links/')) data = page(d);
  else if (url.endsWith('/api/public/links')) data = [];
  else if (url.endsWith('/api/public/availability')) data = availability(d, params.from, params.to);
  else if (url.endsWith('/api/public/reviews')) data = reviews(d);
  else if (url.endsWith('/api/public/payments/config')) data = { onlinePayments: false, holdMinutes: 15 };
  else if (url.endsWith('/api/public/appointments') && config.method === 'post') {
    data = booked(d, JSON.parse(String(config.data ?? '{}')) as BookingRequest);
  }
  await new Promise((resolve) => setTimeout(resolve, 250));
  return { data, status: 200, statusText: 'OK', headers: {}, config } as AxiosResponse;
};
