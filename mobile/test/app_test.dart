import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:kasiconnect/app.dart';
import 'package:material_ui/material_ui.dart';

void main() {
  testWidgets('starts on Home and reaches every tab', (tester) async {
    await tester.pumpWidget(const ProviderScope(child: KasiConnectApp()));
    await tester.pumpAndSettle();

    expect(find.widgetWithText(AppBar, 'Home'), findsOneWidget);

    for (final tab in ['Explore', 'Map', 'Profile', 'Home']) {
      await tester.tap(
        find.descendant(
          of: find.byType(NavigationBar),
          matching: find.text(tab),
        ),
      );
      await tester.pumpAndSettle();

      expect(find.widgetWithText(AppBar, tab), findsOneWidget);
    }
  });

  testWidgets('fits a small screen with large text', (tester) async {
    tester.view.physicalSize = const Size(320, 480);
    tester.view.devicePixelRatio = 1;
    tester.platformDispatcher.textScaleFactorTestValue = 2;
    addTearDown(tester.view.reset);
    addTearDown(tester.platformDispatcher.clearAllTestValues);

    await tester.pumpWidget(const ProviderScope(child: KasiConnectApp()));
    await tester.pumpAndSettle();

    expect(tester.takeException(), isNull);
  });
}
