import { afterEach, expect, test, vi } from 'vitest';
import { api, ApiError, setTokens } from './api';
import { availableActions } from './Listings';
import type { Listing } from './api';

const json = (status: number, body: unknown) => new Response(JSON.stringify(body), { status });

afterEach(() => {
  setTokens(null);
  vi.unstubAllGlobals();
});

test('renews an expired token once and repeats the request', async () => {
  setTokens({ accessToken: 'old', refreshToken: 'r1' });
  const fetch = vi.fn(async (url: string, init: RequestInit) => {
    if (url.endsWith('/auth/refresh')) return json(200, { accessToken: 'new', refreshToken: 'r2' });
    const auth = (init.headers as Record<string, string>).Authorization;
    return auth === 'Bearer new' ? json(200, { ok: true }) : json(401, { code: 'UNAUTHENTICATED' });
  });
  vi.stubGlobal('fetch', fetch);

  await expect(api('/admin/reports')).resolves.toEqual({ ok: true });
  expect(fetch.mock.calls[0][0]).toBe('/api/v1/admin/reports');
  expect(fetch).toHaveBeenCalledTimes(3);
});

test('reports the server error code and message', async () => {
  vi.stubGlobal('fetch', async () => json(409, { code: 'INVALID_STATE', detail: 'Already decided.' }));

  await expect(api('/admin/reports')).rejects.toEqual(new ApiError(409, 'INVALID_STATE', 'Already decided.'));
});

test('offers only the decisions that fit the listing', () => {
  const listing = { status: 'PENDING_REVIEW', hasPendingChanges: true, identityVerified: false } as Listing;

  expect(availableActions(listing)).toEqual(['APPROVE', 'REJECT', 'VERIFY_IDENTITY']);
  expect(availableActions({ ...listing, status: 'PUBLISHED' })).toEqual([
    'APPROVE_CHANGES',
    'REJECT_CHANGES',
    'SUSPEND',
    'VERIFY_IDENTITY',
  ]);
});
