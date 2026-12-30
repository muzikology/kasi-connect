// Tokens are held in memory only, so reloading the page signs the administrator out.
let accessToken: string | null = null;
let refreshToken: string | null = null;

declare global {
  interface Window {
    __KASICONNECT_CONFIG__?: { apiBaseUrl?: string };
  }
}

const apiBaseUrl = (
  (typeof window !== 'undefined' && window.__KASICONNECT_CONFIG__?.apiBaseUrl) ||
  import.meta.env.VITE_API_BASE_URL ||
  '/api/v1'
).replace(/\/+$/, '');

export interface Tokens {
  accessToken: string;
  refreshToken: string;
}

export interface Page<T> {
  items: T[];
  page: number;
  totalPages: number;
  totalElements: number;
}

export interface Listing {
  id: string;
  name: string;
  description: string | null;
  phone: string | null;
  whatsapp: string | null;
  ownerPhone: string;
  status: 'DRAFT' | 'PENDING_REVIEW' | 'PUBLISHED' | 'REJECTED' | 'SUSPENDED';
  statusReason: string | null;
  homeBased: boolean;
  categoryIds: string[];
  pendingName: string | null;
  pendingCategoryIds: string[];
  hasPendingChanges: boolean;
  location: { suburb: string | null; landmark: string | null; streetAddress: string | null } | null;
  items: { id: string; name: string; description: string | null; price: number | null }[];
  photos: { id: string; pending: boolean }[];
  phoneVerified: boolean;
  identityVerified: boolean;
  agentAssisted: boolean;
  version: number;
}

export interface Report {
  id: string;
  businessId: string;
  businessName: string;
  reason: string;
  details: string | null;
  createdAt: string;
}

export interface AdminReview {
  id: string;
  orderId: string;
  businessId: string;
  businessName: string;
  rating: number;
  comment: string | null;
  status: 'PENDING';
  createdAt: string;
}

export class ApiError extends Error {
  constructor(
    readonly status: number,
    readonly code: string,
    message: string,
  ) {
    super(message);
  }
}

export function setTokens(tokens: Tokens | null) {
  accessToken = tokens?.accessToken ?? null;
  refreshToken = tokens?.refreshToken ?? null;
}

async function send(path: string, method: string, body?: unknown): Promise<Response> {
  const headers: Record<string, string> = {};
  if (accessToken && !path.startsWith('/auth/')) headers.Authorization = `Bearer ${accessToken}`;
  if (body !== undefined) headers['Content-Type'] = 'application/json';
  return fetch(`${apiBaseUrl}${path}`, {
    method,
    headers,
    body: body === undefined ? undefined : JSON.stringify(body),
  });
}

let refreshing: Promise<boolean> | null = null;

async function refresh(): Promise<boolean> {
  if (!refreshToken) return false;
  const response = await send('/auth/refresh', 'POST', { refreshToken });
  if (!response.ok) {
    setTokens(null);
    return false;
  }
  setTokens(await response.json());
  return true;
}

async function request(path: string, method: string, body?: unknown): Promise<Response> {
  let response = await send(path, method, body);
  if (response.status === 401 && !path.startsWith('/auth/')) {
    refreshing ??= refresh().finally(() => (refreshing = null));
    if (await refreshing) response = await send(path, method, body);
  }
  if (!response.ok) {
    const problem = await response.json().catch(() => ({}));
    throw new ApiError(response.status, problem.code ?? 'ERROR', problem.detail ?? 'Request failed.');
  }
  return response;
}

export async function api<T>(path: string, method = 'GET', body?: unknown): Promise<T> {
  const response = await request(path, method, body);
  const text = await response.text();
  return (text ? JSON.parse(text) : undefined) as T;
}

/** Unpublished photos need the token, so they cannot be loaded by a plain image tag. */
export async function photoUrl(id: string): Promise<string> {
  return protectedPhoto(`/photos/${encodeURIComponent(id)}?thumb=true`);
}

export async function recommendationPhotoUrl(id: string): Promise<string> {
  return protectedPhoto(`/admin/recommendations/${encodeURIComponent(id)}/photo`);
}

async function protectedPhoto(path: string): Promise<string> {
  const response = await request(path, 'GET');
  return URL.createObjectURL(await response.blob());
}
