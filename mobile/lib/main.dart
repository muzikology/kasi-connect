import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';
import 'package:shared_preferences/shared_preferences.dart';

import 'app.dart';
import 'core/storage/local_store.dart';

Future<void> main() async {
  WidgetsFlutterBinding.ensureInitialized();
  final store = LocalStore(await SharedPreferences.getInstance());

  runApp(
    ProviderScope(
      overrides: [localStoreProvider.overrideWithValue(store)],
      // Screens offer "try again" instead of retrying in the background and using data.
      retry: (_, _) => null,
      child: const KasiConnectApp(),
    ),
  );
}
