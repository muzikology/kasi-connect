import { createElement } from 'react';
import { renderToStaticMarkup } from 'react-dom/server';
import { expect, test } from 'vitest';
import { AuditEntry, AuditTable, auditPagePath } from './Audit';

const entry: AuditEntry = {
  actorId: 'admin-1',
  action: 'APPROVE_LISTING',
  targetType: 'BUSINESS',
  targetId: 'business-1',
  reason: 'Reviewed the listing',
  createdAt: '2026-02-01T10:00:00Z',
};

test('builds a bounded page request for the protected audit endpoint', () => {
  expect(auditPagePath(2)).toBe('/admin/audit?page=2&size=20');
});

test('renders audit entry fields and current pagination state', () => {
  const markup = renderToStaticMarkup(
    createElement(AuditTable, {
      data: { items: [entry], page: 1, totalPages: 3, totalElements: 41 },
      onPageChange: () => {},
    }),
  );

  expect(markup).toContain('APPROVE LISTING');
  expect(markup).toContain('admin-1');
  expect(markup).toContain('BUSINESS');
  expect(markup).toContain('business-1');
  expect(markup).toContain('Reviewed the listing');
  expect(markup).toContain('Page 2 of 3 · 41 entries');
  expect(markup).not.toContain('disabled');
});

test('shows an empty state and disables pagination when there are no entries', () => {
  const markup = renderToStaticMarkup(
    createElement(AuditTable, {
      data: { items: [], page: 0, totalPages: 0, totalElements: 0 },
      onPageChange: () => {},
    }),
  );

  expect(markup).toContain('No audit entries.');
  expect(markup).toContain('disabled=""');
  expect(markup).toContain('Page 0 of 0 · 0 entries');
});
