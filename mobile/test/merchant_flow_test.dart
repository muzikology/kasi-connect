import 'package:flutter_test/flutter_test.dart';
import 'package:kasiconnect/core/storage/token_store.dart';
import 'package:material_ui/material_ui.dart';

import 'support.dart';

/// A listing as the API returns it to its owner.
Map<String, dynamic> managedJson({
  required List<Map<String, dynamic>> items,
  String status = 'DRAFT',
}) => {
  'id': 'l1',
  'name': 'Thandi Salon',
  'description': null,
  'phone': '+27821234567',
  'whatsapp': null,
  'ownerPhone': '+27821234567',
  'status': status,
  'statusReason': null,
  'offersDelivery': false,
  'offersCollection': true,
  'homeBased': false,
  'categoryIds': ['c2'],
  'pendingName': null,
  'pendingCategoryIds': <String>[],
  'hasPendingChanges': false,
  'location': {'suburb': 'Soweto'},
  'hours': <Object>[],
  'items': items,
  'photos': <Object>[],
  'confirmationDue': false,
  'missingToSubmit': items.isEmpty ? ['item'] : <String>[],
};

void main() {
  testWidgets('a merchant can view analytics and change the reporting period', (
    tester,
  ) async {
    final item = {
      'id': 'i1',
      'type': 'PRODUCT',
      'name': 'Braids',
      'description': null,
      'price': 250.0,
      'available': true,
    };
    final business = managedJson(items: [item], status: 'PUBLISHED');
    final server = FakeServer({
      ...browsingRoutes(),
      'GET /me': (_) => (
        200,
        {
          'phone': '+27821234567',
          'displayName': null,
          'roles': ['CUSTOMER', 'OWNER'],
          'marketingOptIn': false,
          'consentRequired': false,
        },
      ),
      'GET /my/businesses': (_) => (200, [business]),
      'GET /my/businesses/l1': (_) => (200, business),
      'GET /my/businesses/l1/promotions': (_) => (200, <Object>[]),
      'GET /my/businesses/l1/analytics': (request) {
        final days = int.parse(
          request.queryParameters['periodDays'].toString(),
        );
        return (
          200,
          {
            'periodDays': days,
            'fromInclusive': '2026-12-01T00:00:00Z',
            'toExclusive': '2026-12-30T00:00:00Z',
            'enquiryTotal': days == 7 ? 1 : 3,
            'enquiryOpen': 1,
            'enquiryHandled': days == 7 ? 0 : 2,
            'orders': {
              'submitted': 1,
              'accepted': 0,
              'rejected': 0,
              'cancelled': 0,
              'expired': 0,
              'ready': 0,
              'completed': days == 7 ? 0 : 1,
            },
            'totalSavedFavourites': 4,
            'allTimeApprovedReviewAverage': 4.5,
            'allTimeApprovedReviewCount': 2,
          },
        );
      },
    });
    final tokens = MemoryTokens()..tokens = const Tokens('access', 'refresh');
    await pumpApp(tester, server, tokens: tokens);

    await tester.tap(
      find.descendant(
        of: find.byType(NavigationBar),
        matching: find.text('Profile'),
      ),
    );
    await tester.pumpAndSettle();
    await tester.tap(find.text('My businesses'));
    await tester.pumpAndSettle();
    await tester.tap(find.text('Thandi Salon'));
    await tester.pumpAndSettle();
    await tester.ensureVisible(find.text('Business activity'));
    await tester.pumpAndSettle();

    expect(find.text('Last 30 days'), findsOneWidget);
    expect(find.text('Order requests (2)'), findsOneWidget);
    expect(find.text('Currently saved by customers'), findsOneWidget);
    expect(find.text('Average rating: 4.5 / 5 · 2 reviews'), findsOneWidget);
    await tester.tap(find.byType(DropdownButton<int>));
    await tester.pumpAndSettle();
    await tester.tap(find.text('Last 7 days').last);
    await tester.pumpAndSettle();

    expect(find.text('Last 7 days'), findsOneWidget);
    expect(find.text('Order requests (1)'), findsOneWidget);
    expect(
      server.calls.any(
        (call) =>
            call.path.endsWith('/analytics') &&
            call.queryParameters['periodDays'] == 7,
      ),
      isTrue,
    );
    expect(tester.takeException(), isNull);
  });

  testWidgets('an owner creates a draft, adds an item and submits it', (
    tester,
  ) async {
    final items = <Map<String, dynamic>>[];
    var status = 'DRAFT';
    Map<String, dynamic>? created;
    Reply managed() => (200, managedJson(items: items, status: status));
    final server = FakeServer({
      ...browsingRoutes(),
      'GET /categories': (_) => (
        200,
        [
          {
            'id': 'c1',
            'parentId': null,
            'name': 'Beauty and hair',
            'slug': 'beauty',
          },
          {'id': 'c2', 'parentId': 'c1', 'name': 'Hair salon', 'slug': 'salon'},
        ],
      ),
      'GET /me': (_) => (
        200,
        {
          'phone': '+27821234567',
          'displayName': null,
          'roles': ['CUSTOMER'],
          'marketingOptIn': false,
          'consentRequired': false,
        },
      ),
      'GET /my/businesses': (_) => (200, <Object>[]),
      'POST /my/businesses': (request) {
        created = request.data as Map<String, dynamic>;
        return (201, managedJson(items: items));
      },
      'GET /my/businesses/l1': (_) => managed(),
      'POST /my/businesses/l1/items': (request) {
        items.add({...request.data as Map<String, dynamic>});
        return managed();
      },
      'POST /my/businesses/l1/submit': (_) {
        status = 'PENDING_REVIEW';
        return managed();
      },
    });
    tester.view.physicalSize = const Size(400, 900);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.reset);
    await pumpApp(
      tester,
      server,
      tokens: MemoryTokens()..tokens = const Tokens('a', 'r'),
    );

    await tester.tap(
      find.descendant(
        of: find.byType(NavigationBar),
        matching: find.text('Profile'),
      ),
    );
    await tester.pumpAndSettle();
    await tester.tap(find.text('My businesses'));
    await tester.pumpAndSettle();
    expect(find.text('No business listed yet'), findsOneWidget);
    await tester.tap(find.text('Add business'));
    await tester.pumpAndSettle();
    await tester.tap(find.text('Register my business'));
    await tester.pumpAndSettle();

    Future<void> press(Finder finder) async {
      await tester.ensureVisible(finder);
      await tester.pumpAndSettle();
      await tester.tap(finder);
      await tester.pumpAndSettle();
    }

    await press(find.widgetWithText(FilledButton, 'Next'));
    expect(find.text('Required'), findsOneWidget);
    await tester.enterText(find.byKey(const Key('name')), 'Thandi Salon');
    expect(find.text('Beauty and hair'), findsOneWidget);
    await press(find.widgetWithText(FilterChip, 'Hair salon'));
    await press(find.widgetWithText(FilledButton, 'Next'));
    await tester.enterText(
      find.byKey(const Key('streetAddress-0')),
      '12 Main Road, Soweto',
    );
    await press(find.text('Find address and place pin'));
    await press(find.text('12 Main Road, Soweto, Johannesburg'));
    expect(find.text('Pin placed'), findsOneWidget);
    await press(find.widgetWithText(FilledButton, 'Save draft'));

    expect(created?['name'], 'Thandi Salon');
    expect(created?['categoryIds'], ['c2']);
    expect(created?['location']['latitude'], -26.25);
    expect(created?['location']['longitude'], 27.85);
    expect(created?['id'], isNotEmpty);
    expect(find.textContaining('At least one product or service'), findsOne);
    expect(tester.takeException(), isNull);

    await press(find.text('Add product or service'));
    await tester.enterText(find.byKey(const Key('itemName')), 'Cornrows');
    await press(find.widgetWithText(FilledButton, 'Save'));
    expect(find.text('Cornrows'), findsOneWidget);

    await press(find.widgetWithText(FilledButton, 'Submit for review'));
    expect(find.textContaining('Waiting for review'), findsOneWidget);
    expect(tester.takeException(), isNull);
  });
}
