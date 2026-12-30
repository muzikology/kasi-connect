import 'package:flutter_test/flutter_test.dart';
import 'package:kasiconnect/core/storage/token_store.dart';
import 'package:material_ui/material_ui.dart';

import 'support.dart';

Future<void> openListingChooser(WidgetTester tester) async {
  final action = find.text('List your business');
  await tester.ensureVisible(action);
  await tester.pumpAndSettle();
  await tester.tap(action);
  await tester.pumpAndSettle();
}

Future<void> tapRecommendationSubmit(WidgetTester tester) async {
  final action = find.text('Send recommendation');
  for (var attempt = 0; attempt < 5 && action.evaluate().isEmpty; attempt++) {
    await tester.drag(find.byType(ListView).last, const Offset(0, -400));
    await tester.pumpAndSettle();
  }
  expect(action, findsOneWidget);
  await tester.ensureVisible(action);
  await tester.pumpAndSettle();
  await tester.tap(action);
  await tester.pumpAndSettle();
}

void main() {
  testWidgets('listing choice preserves the existing owner registration flow', (
    tester,
  ) async {
    final tokens = MemoryTokens()..tokens = const Tokens('access', 'refresh');
    final server = FakeServer(browsingRoutes());
    await pumpApp(tester, server, tokens: tokens);

    await openListingChooser(tester);
    expect(find.text('Add a local business'), findsOneWidget);
    expect(find.text('I own or manage a business'), findsOneWidget);
    expect(find.text('I want to recommend a business'), findsOneWidget);

    await tester.tap(find.text('Register my business'));
    await tester.pumpAndSettle();
    expect(find.text('Business name'), findsOneWidget);
    expect(server.calls.any((call) => call.path == '/my/businesses'), isFalse);
    expect(tester.takeException(), isNull);
  });

  testWidgets(
    'recommendation form submits the short form and confirms success',
    (tester) async {
      final tokens = MemoryTokens()..tokens = const Tokens('access', 'refresh');
      final server = FakeServer({
        ...browsingRoutes(),
        'GET /my/recommendations/duplicates': (_) => (200, []),
        'POST /my/recommendations': (_) => (
          201,
          {
            'id': 'recommendation-1',
            'name': 'Neighbourhood Kota',
            'categoryId': 'c1',
            'suburb': 'Soweto',
            'status': 'SUBMITTED',
            'hasPhoto': false,
            'createdAt': '2026-03-01T10:00:00Z',
            'updatedAt': '2026-03-01T10:00:00Z',
          },
        ),
      });
      await pumpApp(tester, server, tokens: tokens);

      await openListingChooser(tester);
      await tester.tap(find.text('Recommend a business').last);
      await tester.pumpAndSettle();

      await tester.enterText(
        find.byType(TextFormField).first,
        'Neighbourhood Kota',
      );
      final dropdowns = find.byType(DropdownButtonFormField<String>);
      await tester.tap(dropdowns.at(0));
      await tester.pumpAndSettle();
      await tester.tap(find.text('Food and drink').last);
      await tester.pumpAndSettle();
      await tester.tap(dropdowns.at(1));
      await tester.pumpAndSettle();
      await tester.tap(find.text('Soweto').last);
      await tester.pumpAndSettle();

      await tapRecommendationSubmit(tester);

      expect(find.text('Thanks for growing KasiConnect!'), findsOneWidget);
      expect(
        server.calls.any((call) => call.path == '/my/recommendations'),
        isTrue,
      );
      expect(tester.takeException(), isNull);
    },
  );

  testWidgets('recommendation form shows required-field validation', (
    tester,
  ) async {
    final tokens = MemoryTokens()..tokens = const Tokens('access', 'refresh');
    await pumpApp(tester, FakeServer(browsingRoutes()), tokens: tokens);

    await openListingChooser(tester);
    await tester.tap(find.text('Recommend a business').last);
    await tester.pumpAndSettle();
    await tapRecommendationSubmit(tester);

    expect(find.text('Required'), findsWidgets);
    expect(tester.takeException(), isNull);
  });
}
