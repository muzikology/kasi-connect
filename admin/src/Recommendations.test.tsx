import { createElement } from 'react';
import { renderToStaticMarkup } from 'react-dom/server';
import { expect, test } from 'vitest';
import {
  CommunityRecommendation,
  RecommendationCard,
  recommendationActions,
} from './Recommendations';

const item: CommunityRecommendation = {
  id: 'recommendation-1',
  submitterId: 'user-1',
  name: 'Soweto Kitchen',
  description: 'A neighbourhood favourite.',
  categoryId: 'category-1',
  categoryName: 'Food',
  suburb: 'Soweto',
  contactPhone: '+27820000000',
  contactPermissionGranted: true,
  possibleDuplicate: true,
  hasPhoto: false,
  businessId: null,
  status: 'UNDER_REVIEW',
  createdAt: '2026-03-01T10:00:00Z',
  updatedAt: '2026-03-01T10:00:00Z',
};

test('only offers owner invitations when permission and a phone are present', () => {
  expect(recommendationActions(item)).toEqual(['invite', 'reject']);
  expect(
    recommendationActions({
      ...item,
      contactPhone: null,
      contactPermissionGranted: false,
    }),
  ).toEqual(['reject']);
});

test('does not offer actions after the owner has claimed the business', () => {
  expect(recommendationActions({ ...item, businessId: 'business-1' })).toEqual([]);
});

test('renders private contact only in the admin review card and flags duplicate candidates', () => {
  const markup = renderToStaticMarkup(
    createElement(RecommendationCard, { item, onChanged: () => {} }),
  );

  expect(markup).toContain('Soweto Kitchen');
  expect(markup).toContain('+27820000000');
  expect(markup).toContain('Possible duplicate');
  expect(markup).toContain('Invite owner by SMS');
});
