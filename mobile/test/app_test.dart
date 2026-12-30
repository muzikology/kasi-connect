import 'package:flutter_test/flutter_test.dart';
import 'package:kasiconnect/core/storage/token_store.dart';
import 'package:kasiconnect/features/merchant/presentation/item_editor.dart';
import 'package:material_ui/material_ui.dart';

import 'support.dart';

void main() {
  Finder tab(String label) => find.descendant(
    of: find.byType(NavigationBar),
    matching: find.text(label),
  );

  testWidgets('Home shows listings without signing in and tabs work', (
    tester,
  ) async {
    await pumpApp(tester, FakeServer(browsingRoutes()));

    expect(find.text('Find it in your kasi'), findsOneWidget);
    await tester.scrollUntilVisible(
      find.text('Mama Joy Kitchen'),
      200,
      scrollable: find.byType(Scrollable).first,
    );
    expect(find.text('Open now'), findsWidgets);

    await tester.tap(tab('Explore'));
    await tester.pumpAndSettle();
    expect(find.widgetWithText(AppBar, 'Explore'), findsOneWidget);

    await tester.tap(tab('Profile'));
    await tester.pumpAndSettle();
    expect(find.text('Sign in'), findsOneWidget);
  });

  testWidgets('a failed load can be retried', (tester) async {
    final server = FakeServer(browsingRoutes())..offline = true;
    await pumpApp(tester, server);
    await tester.tap(tab('Explore'));
    await tester.pumpAndSettle();

    expect(find.text('You appear to be offline.'), findsOneWidget);

    server.offline = false;
    await tester.tap(find.text('Try again'));
    await tester.pumpAndSettle();
    expect(find.text('Mama Joy Kitchen'), findsOneWidget);
  });

  testWidgets('category loading errors are visible and retryable', (
    tester,
  ) async {
    final server = FakeServer({
      ...browsingRoutes(),
      'GET /categories': (_) => (
        503,
        {'code': 'SERVICE_UNAVAILABLE', 'detail': 'Categories unavailable'},
      ),
    });
    await pumpApp(tester, server);

    expect(find.text('Categories unavailable'), findsOneWidget);
    expect(find.text('Try again'), findsOneWidget);
    final initialCategoryRequests = server.calls
        .where((call) => call.path == '/categories')
        .length;
    await tester.drag(find.byType(ListView).first, const Offset(0, -300));
    await tester.pumpAndSettle();
    await tester.tap(find.text('Try again'));
    await tester.pumpAndSettle();

    expect(
      server.calls.where((call) => call.path == '/categories').length,
      greaterThan(initialCategoryRequests),
    );
    expect(tester.takeException(), isNull);
  });

  testWidgets('home search opens Explore with the submitted query', (
    tester,
  ) async {
    final server = FakeServer(browsingRoutes());
    await pumpApp(tester, server);

    await tester.enterText(find.byKey(const Key('home-search')), '  kota  ');
    await tester.testTextInput.receiveAction(TextInputAction.search);
    await tester.pumpAndSettle();

    expect(find.widgetWithText(AppBar, 'Explore'), findsOneWidget);
    expect(
      server.calls.any(
        (call) =>
            call.path == '/search/businesses' &&
            call.queryParameters['q'] == 'kota',
      ),
      isTrue,
    );
    expect(tester.takeException(), isNull);
  });

  testWidgets('a signed-in customer submits an order request from a listing', (
    tester,
  ) async {
    tester.view.physicalSize = const Size(800, 1000);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.resetPhysicalSize);
    addTearDown(tester.view.resetDevicePixelRatio);
    final tokens = MemoryTokens()..tokens = const Tokens('access', 'refresh');
    Map<String, dynamic>? submitted;
    Map<String, dynamic> orderResponse(Map<String, dynamic> request) => {
      'id': request['id'],
      'businessId': 'b1',
      'businessName': 'Mama Joy Kitchen',
      'status': 'SUBMITTED',
      'fulfillment': request['fulfillment'],
      'expiresAt': '2026-12-30T12:15:00Z',
      'createdAt': '2026-12-30T12:00:00Z',
      'items': [
        {
          'id': 'snapshot-1',
          'name': 'Quarter kota',
          'quantity': (request['items'] as List).first['quantity'],
          'unitPrice': 35.5,
          'currency': 'ZAR',
        },
      ],
      'history': [
        {
          'fromStatus': null,
          'toStatus': 'SUBMITTED',
          'actorType': 'CUSTOMER',
          'reason': null,
          'createdAt': '2026-12-30T12:00:00Z',
        },
      ],
      'customerName': null,
      'customerPhone': null,
    };
    final server = FakeServer({
      ...browsingRoutes(),
      'GET /businesses/b1': (_) => (
        200,
        {
          'summary': cardJson('b1', 'Mama Joy Kitchen'),
          'description': 'Fresh kota',
          'phone': '0825550100',
          'whatsapp': null,
          'landmark': 'Near the taxi rank',
          'homeBased': false,
          'items': [
            {
              'id': 'item-1',
              'type': 'PRODUCT',
              'name': 'Quarter kota',
              'description': null,
              'price': 35.5,
              'available': true,
            },
          ],
          'hours': [],
          'photoIds': [],
        },
      ),
      'POST /my/orders': (request) {
        submitted = Map<String, dynamic>.from(request.data as Map);
        return (201, orderResponse(submitted!));
      },
      'GET /my/orders': (_) =>
          (200, submitted == null ? [] : [orderResponse(submitted!)]),
    });
    await pumpApp(tester, server, tokens: tokens);

    await tester.ensureVisible(find.text('Mama Joy Kitchen').first);
    await tester.tap(find.text('Mama Joy Kitchen').first);
    await tester.pumpAndSettle();
    await tester.tap(find.text('Request an order'));
    await tester.pumpAndSettle();

    expect(find.text('Choose available items and quantities'), findsOneWidget);
    await tester.ensureVisible(find.byTooltip('Increase quantity'));
    await tester.tap(find.byTooltip('Increase quantity'));
    await tester.pumpAndSettle();
    expect(find.text('1'), findsOneWidget);
    await tester.tap(find.text('Send order request'));
    await tester.pumpAndSettle();

    expect(find.widgetWithText(AppBar, 'My orders'), findsOneWidget);
    expect(submitted?['businessId'], 'b1');
    expect(submitted?['fulfillment'], 'DELIVERY');
    expect((submitted?['items'] as List).first['quantity'], 1);
    expect(tester.takeException(), isNull);
  });

  testWidgets('a customer opens and reads an order notification', (
    tester,
  ) async {
    final tokens = MemoryTokens()..tokens = const Tokens('access', 'refresh');
    final server = FakeServer({
      ...browsingRoutes(),
      'GET /me': (_) => (
        200,
        {
          'phone': '+27821234567',
          'displayName': 'Customer',
          'roles': ['CUSTOMER'],
          'marketingOptIn': false,
          'consentRequired': false,
        },
      ),
      'GET /my/notifications': (_) => (
        200,
        {
          'notifications': [
            {
              'id': 'notification-1',
              'type': 'ORDER_ACCEPTED',
              'orderId': 'order-1',
              'recipientRole': 'CUSTOMER',
              'createdAt': '2026-12-30T12:00:00Z',
              'readAt': null,
            },
          ],
          'unreadCount': 1,
        },
      ),
      'POST /my/notifications/notification-1/read': (_) => (
        200,
        {
          'id': 'notification-1',
          'type': 'ORDER_ACCEPTED',
          'orderId': 'order-1',
          'recipientRole': 'CUSTOMER',
          'createdAt': '2026-12-30T12:00:00Z',
          'readAt': '2026-12-30T12:01:00Z',
        },
      ),
      'GET /my/orders/order-1': (_) => (
        200,
        {
          'id': 'order-1',
          'businessId': 'business-1',
          'businessName': 'Mama Joy Kitchen',
          'status': 'ACCEPTED',
          'fulfillment': 'COLLECTION',
          'expiresAt': '2026-12-30T12:15:00Z',
          'createdAt': '2026-12-30T12:00:00Z',
          'items': [],
          'history': [],
          'customerName': null,
          'customerPhone': null,
        },
      ),
    });
    await pumpApp(tester, server, tokens: tokens);
    await tester.tap(tab('Profile'));
    await tester.pumpAndSettle();
    await tester.tap(find.text('Notifications'));
    await tester.pumpAndSettle();

    expect(find.text('Your order was accepted'), findsOneWidget);
    expect(find.text('1 unread'), findsOneWidget);
    await tester.tap(find.text('Your order was accepted'));
    await tester.pumpAndSettle();

    expect(find.widgetWithText(AppBar, 'Order details'), findsOneWidget);
    expect(
      server.calls.any(
        (call) =>
            call.path == '/my/notifications/notification-1/read' &&
            call.method == 'POST',
      ),
      isTrue,
    );
    expect(
      server.calls.any((call) => call.path == '/my/orders/order-1'),
      isTrue,
    );
    expect(tester.takeException(), isNull);
  });

  testWidgets('a merchant notification opens the business order', (
    tester,
  ) async {
    final tokens = MemoryTokens()..tokens = const Tokens('access', 'refresh');
    final server = FakeServer({
      ...browsingRoutes(),
      'GET /me': (_) => (
        200,
        {
          'phone': '+27821234567',
          'displayName': 'Owner',
          'roles': ['OWNER'],
          'marketingOptIn': false,
          'consentRequired': false,
        },
      ),
      'GET /my/notifications': (_) => (
        200,
        {
          'notifications': [
            {
              'id': 'notification-2',
              'type': 'ORDER_SUBMITTED',
              'orderId': 'order-2',
              'recipientRole': 'MERCHANT',
              'createdAt': '2026-12-30T12:00:00Z',
              'readAt': null,
            },
          ],
          'unreadCount': 1,
        },
      ),
      'POST /my/notifications/notification-2/read': (_) => (
        200,
        {
          'id': 'notification-2',
          'type': 'ORDER_SUBMITTED',
          'orderId': 'order-2',
          'recipientRole': 'MERCHANT',
          'createdAt': '2026-12-30T12:00:00Z',
          'readAt': '2026-12-30T12:01:00Z',
        },
      ),
      'GET /my/business-orders/order-2': (_) => (
        200,
        {
          'id': 'order-2',
          'businessId': 'business-2',
          'businessName': 'Mama Joy Kitchen',
          'status': 'SUBMITTED',
          'fulfillment': 'COLLECTION',
          'expiresAt': '2026-12-30T12:15:00Z',
          'createdAt': '2026-12-30T12:00:00Z',
          'items': [],
          'history': [],
          'customerName': 'Customer',
          'customerPhone': '+27820000000',
        },
      ),
    });
    await pumpApp(tester, server, tokens: tokens);
    await tester.tap(tab('Profile'));
    await tester.pumpAndSettle();
    await tester.tap(find.text('Notifications'));
    await tester.pumpAndSettle();
    await tester.tap(find.text('New order request'));
    await tester.pumpAndSettle();

    expect(find.widgetWithText(AppBar, 'Order details'), findsOneWidget);
    expect(
      server.calls.any((call) => call.path == '/my/business-orders/order-2'),
      isTrue,
    );
    expect(tester.takeException(), isNull);
  });

  testWidgets('a customer saves and removes a business from favourites', (
    tester,
  ) async {
    tester.view.physicalSize = const Size(800, 1000);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.resetPhysicalSize);
    addTearDown(tester.view.resetDevicePixelRatio);
    final tokens = MemoryTokens()..tokens = const Tokens('access', 'refresh');
    var saved = false;
    final server = FakeServer({
      ...browsingRoutes(),
      'GET /me': (_) => (
        200,
        {
          'phone': '+27821234567',
          'displayName': 'Customer',
          'roles': ['CUSTOMER'],
          'marketingOptIn': false,
          'consentRequired': false,
        },
      ),
      'GET /businesses/b1': (_) => (
        200,
        {
          'summary': cardJson('b1', 'Mama Joy Kitchen'),
          'description': 'Fresh kota',
          'phone': '0825550100',
          'whatsapp': null,
          'landmark': 'Near the taxi rank',
          'homeBased': false,
          'items': [],
          'hours': [],
          'photoIds': [],
        },
      ),
      'GET /my/favourites/b1': (_) => (200, saved),
      'PUT /my/favourites/b1': (_) {
        saved = true;
        return (204, null);
      },
      'DELETE /my/favourites/b1': (_) {
        saved = false;
        return (204, null);
      },
      'GET /my/favourites': (_) =>
          (200, saved ? [cardJson('b1', 'Mama Joy Kitchen')] : []),
    });
    await pumpApp(tester, server, tokens: tokens);
    await tester.ensureVisible(find.text('Mama Joy Kitchen').first);
    await tester.tap(find.text('Mama Joy Kitchen').first);
    await tester.pumpAndSettle();
    await tester.tap(find.byTooltip('Save business'));
    await tester.pumpAndSettle();
    expect(saved, isTrue);

    await tester.pageBack();
    await tester.pumpAndSettle();
    await tester.tap(tab('Profile'));
    await tester.pumpAndSettle();
    await tester.tap(find.text('Favourites'));
    await tester.pumpAndSettle();
    expect(find.text('Mama Joy Kitchen'), findsOneWidget);
    await tester.ensureVisible(find.byTooltip('Remove favourite'));
    await tester.tap(find.byTooltip('Remove favourite'));
    await tester.pumpAndSettle();
    expect(find.text('You have not saved any businesses yet.'), findsOneWidget);
    expect(saved, isFalse);
    expect(
      server.calls.any(
        (call) => call.path == '/my/favourites/b1' && call.method == 'PUT',
      ),
      isTrue,
    );
    expect(
      server.calls.any(
        (call) => call.path == '/my/favourites/b1' && call.method == 'DELETE',
      ),
      isTrue,
    );
    expect(tester.takeException(), isNull);
  });

  testWidgets('a customer submits an enquiry with contact disclosure', (
    tester,
  ) async {
    tester.view.physicalSize = const Size(800, 1000);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.resetPhysicalSize);
    addTearDown(tester.view.resetDevicePixelRatio);
    final tokens = MemoryTokens()..tokens = const Tokens('access', 'refresh');
    Map<String, dynamic>? submitted;
    Map<String, dynamic> enquiryResponse() => {
      'id': 'enquiry-1',
      'businessId': 'b1',
      'businessName': 'Mama Joy Kitchen',
      'message': submitted?['message'] ?? 'Do you have vegetarian options?',
      'status': 'OPEN',
      'createdAt': '2026-12-30T12:00:00Z',
      'handledAt': null,
      'customerName': null,
      'customerPhone': null,
    };
    final server = FakeServer({
      ...browsingRoutes(),
      'GET /me': (_) => (
        200,
        {
          'phone': '+27821234567',
          'displayName': 'Customer',
          'roles': ['CUSTOMER'],
          'marketingOptIn': false,
          'consentRequired': false,
        },
      ),
      'GET /businesses/b1': (_) => (
        200,
        {
          'summary': cardJson('b1', 'Mama Joy Kitchen'),
          'description': 'Fresh kota',
          'phone': '0825550100',
          'whatsapp': null,
          'landmark': 'Near the taxi rank',
          'homeBased': false,
          'items': [],
          'hours': [],
          'photoIds': [],
        },
      ),
      'POST /my/enquiries': (request) {
        submitted = Map<String, dynamic>.from(request.data as Map);
        return (201, enquiryResponse());
      },
      'GET /my/enquiries': (_) => (200, [enquiryResponse()]),
    });
    await pumpApp(tester, server, tokens: tokens);
    await tester.ensureVisible(find.text('Mama Joy Kitchen').first);
    await tester.tap(find.text('Mama Joy Kitchen').first);
    await tester.pumpAndSettle();
    await tester.tap(find.widgetWithText(OutlinedButton, 'Ask this business'));
    await tester.pumpAndSettle();

    expect(
      find.textContaining('Your account phone number will be shared'),
      findsOneWidget,
    );
    await tester.enterText(
      find.byKey(const Key('enquiry-message')),
      'Do you have vegetarian options?',
    );
    await tester.pumpAndSettle();
    final sendEnquiry = find.widgetWithText(FilledButton, 'Ask this business');
    await tester.ensureVisible(sendEnquiry);
    expect(tester.widget<FilledButton>(sendEnquiry).onPressed, isNotNull);
    await tester.tap(sendEnquiry);
    await tester.pumpAndSettle();

    expect(submitted, isNotNull);
    expect(find.widgetWithText(AppBar, 'My enquiries'), findsOneWidget);
    expect(submitted?['businessId'], 'b1');
    expect(submitted?['message'], 'Do you have vegetarian options?');
    expect(
      find.textContaining('Do you have vegetarian options?'),
      findsOneWidget,
    );
    expect(tester.takeException(), isNull);
  });

  testWidgets('an enquiry notification opens the merchant inbox item', (
    tester,
  ) async {
    tester.view.physicalSize = const Size(800, 1000);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.resetPhysicalSize);
    addTearDown(tester.view.resetDevicePixelRatio);
    final tokens = MemoryTokens()..tokens = const Tokens('access', 'refresh');
    final enquiry = {
      'id': 'enquiry-2',
      'businessId': 'business-2',
      'businessName': 'Mama Joy Kitchen',
      'message': 'Can I collect at 6?',
      'status': 'OPEN',
      'createdAt': '2026-12-30T12:00:00Z',
      'handledAt': null,
      'customerName': 'Customer',
      'customerPhone': '+27820000000',
    };
    var handled = false;
    final server = FakeServer({
      ...browsingRoutes(),
      'GET /me': (_) => (
        200,
        {
          'phone': '+27821234567',
          'displayName': 'Owner',
          'roles': ['OWNER'],
          'marketingOptIn': false,
          'consentRequired': false,
        },
      ),
      'GET /my/notifications': (_) => (
        200,
        {
          'notifications': [
            {
              'id': 'notification-2',
              'type': 'ENQUIRY_SUBMITTED',
              'orderId': null,
              'enquiryId': 'enquiry-2',
              'recipientRole': 'MERCHANT',
              'createdAt': '2026-12-30T12:00:00Z',
              'readAt': null,
            },
          ],
          'unreadCount': 1,
        },
      ),
      'POST /my/notifications/notification-2/read': (_) => (
        200,
        {
          'id': 'notification-2',
          'type': 'ENQUIRY_SUBMITTED',
          'orderId': null,
          'enquiryId': 'enquiry-2',
          'recipientRole': 'MERCHANT',
          'createdAt': '2026-12-30T12:00:00Z',
          'readAt': '2026-12-30T12:01:00Z',
        },
      ),
      'GET /my/business-enquiries/enquiry-2': (_) => (
        200,
        {
          ...enquiry,
          'status': handled ? 'HANDLED' : 'OPEN',
          'handledAt': handled ? '2026-12-30T12:02:00Z' : null,
        },
      ),
      'POST /my/business-enquiries/enquiry-2/handled': (_) {
        handled = true;
        return (
          200,
          {
            ...enquiry,
            'status': 'HANDLED',
            'handledAt': '2026-12-30T12:02:00Z',
          },
        );
      },
    });
    await pumpApp(tester, server, tokens: tokens);
    await tester.tap(tab('Profile'));
    await tester.pumpAndSettle();
    await tester.tap(find.text('Notifications'));
    await tester.pumpAndSettle();
    await tester.tap(find.text('New customer enquiry'));
    await tester.pumpAndSettle();

    expect(find.text('Can I collect at 6?'), findsOneWidget);
    expect(find.textContaining('+27820000000'), findsOneWidget);
    await tester.tap(find.text('Mark handled'));
    await tester.pumpAndSettle();
    expect(find.textContaining('Handled'), findsOneWidget);
    expect(
      server.calls.any(
        (call) => call.path == '/my/business-enquiries/enquiry-2/handled',
      ),
      isTrue,
    );
    expect(tester.takeException(), isNull);
  });

  testWidgets('a new number accepts the terms before an account is made', (
    tester,
  ) async {
    var accepted = false;
    final tokens = MemoryTokens();
    final server = FakeServer({
      ...browsingRoutes(),
      'POST /auth/otp/request': (_) => (202, {'expiresInSeconds': 300}),
      'POST /auth/otp/verify': (request) {
        accepted = (request.data as Map).containsKey('acceptance');
        return accepted
            ? (200, {'accessToken': 'a', 'refreshToken': 'r'})
            : (409, {'code': 'CONSENT_REQUIRED', 'detail': ''});
      },
      'GET /legal': (_) => (
        200,
        {
          'termsVersion': 't',
          'terms': 'Terms',
          'privacyVersion': 'p',
          'privacy': 'Privacy',
        },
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
    });
    await pumpApp(tester, server, tokens: tokens);
    await tester.tap(tab('Profile'));
    await tester.pumpAndSettle();
    await tester.tap(find.text('Sign in'));
    await tester.pumpAndSettle();

    await tester.tap(find.text('Send code'));
    await tester.pumpAndSettle();
    expect(find.text('Enter a valid South African number'), findsOneWidget);

    await tester.enterText(find.byKey(const Key('phone')), '082 123 4567');
    await tester.tap(find.text('Send code'));
    await tester.pumpAndSettle();
    await tester.enterText(find.byKey(const Key('code')), '123456');
    await tester.tap(find.text('Verify'));
    await tester.pumpAndSettle();

    final agree = find.widgetWithText(FilledButton, 'Agree and continue');
    await tester.scrollUntilVisible(agree, 200);
    expect(tester.widget<FilledButton>(agree).onPressed, isNull);

    await tester.ensureVisible(find.text('I accept the terms of use'));
    await tester.tap(find.text('I accept the terms of use'));
    await tester.ensureVisible(find.text('I have read the privacy notice'));
    await tester.tap(find.text('I have read the privacy notice'));
    await tester.pumpAndSettle();
    await tester.ensureVisible(agree);
    await tester.tap(agree);
    await tester.pumpAndSettle();

    expect(accepted, isTrue);
    expect(tokens.tokens?.refresh, 'r');
    expect(find.text('My businesses'), findsOneWidget);
  });

  testWidgets('item form checks the price', (tester) async {
    Map<String, dynamic>? saved;
    await pumpApp(tester, FakeServer(browsingRoutes()));
    final context = tester.element(find.byType(NavigationBar));
    showItemEditor(context, null).then((value) => saved = value);
    await tester.pumpAndSettle();

    await tester.enterText(find.byKey(const Key('itemName')), 'Kota');
    await tester.enterText(find.byKey(const Key('price')), 'abc');
    final save = find.widgetWithText(FilledButton, 'Save');
    await tester.ensureVisible(save);
    await tester.tap(save);
    await tester.pumpAndSettle();
    expect(find.text('Enter a price such as 35.50'), findsOneWidget);

    await tester.enterText(find.byKey(const Key('price')), '35,50');
    await tester.tap(save);
    await tester.pumpAndSettle();
    expect(saved?['price'], 35.5);
    expect(saved?['id'], isNotEmpty);
  });

  testWidgets('fits a small screen with large text', (tester) async {
    tester.view.physicalSize = const Size(320, 480);
    tester.view.devicePixelRatio = 1;
    tester.platformDispatcher.textScaleFactorTestValue = 2;
    addTearDown(tester.view.reset);
    addTearDown(tester.platformDispatcher.clearAllTestValues);

    await pumpApp(tester, FakeServer(browsingRoutes()));
    for (final label in ['Explore', 'Profile', 'Home']) {
      await tester.tap(tab(label));
      await tester.pumpAndSettle();
      expect(tester.takeException(), isNull, reason: label);
    }
  });
}
