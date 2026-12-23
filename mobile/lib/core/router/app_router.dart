import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';
import 'package:material_ui/material_ui.dart';

import '../../features/auth/presentation/legal_screen.dart';
import '../../features/auth/presentation/sign_in_screen.dart';
import '../../features/discovery/presentation/business_screen.dart';
import '../../features/explore/presentation/explore_screen.dart';
import '../../features/home/presentation/home_screen.dart';
import '../../features/map/presentation/map_screen.dart';
import '../../features/merchant/presentation/business_form_screen.dart';
import '../../features/merchant/presentation/manage_business_screen.dart';
import '../../features/merchant/presentation/my_businesses_screen.dart';
import '../../features/profile/presentation/profile_screen.dart';
import '../storage/token_store.dart';
import 'app_shell.dart';

final routerProvider = Provider<GoRouter>((ref) {
  final root = GlobalKey<NavigatorState>();

  StatefulShellBranch tab(String path, Widget screen) => StatefulShellBranch(
    routes: [GoRoute(path: path, builder: (_, _) => screen)],
  );

  // Browsing is open; only merchant pages need an account.
  Future<String?> signedIn(BuildContext context, GoRouterState state) async =>
      await ref.read(tokenStoreProvider).read() == null
      ? Uri(
          path: '/sign-in',
          queryParameters: {'next': '${state.uri}'},
        ).toString()
      : null;

  final router = GoRouter(
    navigatorKey: root,
    routes: [
      StatefulShellRoute.indexedStack(
        builder: (context, state, shell) => AppShell(shell: shell),
        branches: [
          tab('/', const HomeScreen()),
          tab('/explore', const ExploreScreen()),
          tab('/map', const MapScreen()),
          tab('/profile', const ProfileScreen()),
        ],
      ),
      GoRoute(
        path: '/business/:id',
        builder: (_, state) => BusinessScreen(id: state.pathParameters['id']!),
      ),
      GoRoute(
        path: '/sign-in',
        builder: (_, state) {
          // Only in-app paths are followed.
          final next = state.uri.queryParameters['next'];
          return SignInScreen(
            next: next != null && next.startsWith('/my-businesses')
                ? next
                : null,
          );
        },
      ),
      GoRoute(
        path: '/legal/:document',
        builder: (_, state) =>
            LegalScreen(privacy: state.pathParameters['document'] == 'privacy'),
      ),
      GoRoute(
        path: '/my-businesses',
        redirect: signedIn,
        builder: (_, _) => const MyBusinessesScreen(),
        routes: [
          GoRoute(path: 'new', builder: (_, _) => const BusinessFormScreen()),
          GoRoute(
            path: ':id',
            builder: (_, state) =>
                ManageBusinessScreen(id: state.pathParameters['id']!),
          ),
        ],
      ),
    ],
  );
  ref.onDispose(router.dispose);
  return router;
});
