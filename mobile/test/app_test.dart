import 'package:flutter_test/flutter_test.dart';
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
