import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';
import 'package:material_ui/material_ui.dart';

import '../../features/auth/presentation/legal_screen.dart';
import '../../features/auth/presentation/sign_in_screen.dart';
import '../../features/discovery/presentation/business_screen.dart';
import '../../features/enquiries/presentation/enquiry_screens.dart';
import '../../features/explore/presentation/explore_screen.dart';
import '../../features/favourites/presentation/favourites_screen.dart';
import '../../features/home/presentation/home_screen.dart';
import '../../features/map/presentation/map_screen.dart';
import '../../features/merchant/presentation/business_form_screen.dart';
import '../../features/merchant/presentation/manage_business_screen.dart';
import '../../features/merchant/presentation/my_businesses_screen.dart';
import '../../features/notifications/presentation/notification_screen.dart';
import '../../features/orders/presentation/order_screens.dart';
import '../../features/profile/presentation/profile_screen.dart';
import '../../features/recommendations/presentation/listing_choice_screen.dart';
import '../../features/recommendations/presentation/recommendation_screens.dart';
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
        routes: [
          GoRoute(
            path: 'enquiry',
            redirect: signedIn,
            builder: (_, state) =>
                EnquiryComposeScreen(businessId: state.pathParameters['id']!),
          ),
          GoRoute(
            path: 'order',
            redirect: signedIn,
            builder: (_, state) =>
                OrderComposeScreen(businessId: state.pathParameters['id']!),
          ),
        ],
      ),
      GoRoute(
        path: '/my-enquiries',
        redirect: signedIn,
        builder: (_, _) => const EnquiriesScreen(merchantView: false),
        routes: [
          GoRoute(
            path: ':id',
            builder: (_, state) => EnquiryDetailsScreen(
              id: state.pathParameters['id']!,
              merchantView: false,
            ),
          ),
        ],
      ),
      GoRoute(
        path: '/business-enquiries',
        redirect: signedIn,
        builder: (_, _) => const EnquiriesScreen(merchantView: true),
        routes: [
          GoRoute(
            path: ':id',
            builder: (_, state) => EnquiryDetailsScreen(
              id: state.pathParameters['id']!,
              merchantView: true,
            ),
          ),
        ],
      ),
      GoRoute(
        path: '/favourites',
        redirect: signedIn,
        builder: (_, _) => const FavouritesScreen(),
      ),
      GoRoute(
        path: '/notifications',
        redirect: signedIn,
        builder: (_, _) => const NotificationScreen(),
      ),
      GoRoute(
        path: '/my-orders',
        redirect: signedIn,
        builder: (_, _) => const OrdersScreen(merchantView: false),
        routes: [
          GoRoute(
            path: ':id',
            builder: (_, state) => OrderDetailsScreen(
              id: state.pathParameters['id']!,
              merchantView: false,
            ),
          ),
        ],
      ),
      GoRoute(
        path: '/business-orders',
        redirect: signedIn,
        builder: (_, _) => const OrdersScreen(merchantView: true),
        routes: [
          GoRoute(
            path: ':id',
            builder: (_, state) => OrderDetailsScreen(
              id: state.pathParameters['id']!,
              merchantView: true,
            ),
          ),
        ],
      ),
      GoRoute(
        path: '/add-business',
        redirect: signedIn,
        builder: (_, _) => const ListingChoiceScreen(),
      ),
      GoRoute(
        path: '/recommendations/new',
        redirect: signedIn,
        builder: (_, _) => const RecommendationFormScreen(),
      ),
      GoRoute(
        path: '/recommendations/submitted',
        redirect: signedIn,
        builder: (_, _) => const RecommendationSubmittedScreen(),
      ),
      GoRoute(
        path: '/recommendations/claim',
        redirect: signedIn,
        builder: (_, _) => const ClaimRecommendationScreen(),
      ),
      GoRoute(
        path: '/my-recommendations',
        redirect: signedIn,
        builder: (_, _) => const MyRecommendationsScreen(),
      ),
      GoRoute(
        path: '/sign-in',
        builder: (_, state) {
          // Only in-app paths are followed.
          final next = state.uri.queryParameters['next'];
          final orderPath = RegExp(
            r'^/business/[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}/order$',
          ).hasMatch(next ?? '');
          final merchantPath =
              next == '/my-businesses' ||
              (next?.startsWith('/my-businesses/') ?? false);
          final recommendationPath =
              next == '/add-business' ||
              next == '/my-recommendations' ||
              (next?.startsWith('/recommendations/') ?? false);
          final notificationsPath = next == '/notifications';
          final favouritesPath = next == '/favourites';
          final businessProfilePath = RegExp(
            r'^/business/[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$',
          ).hasMatch(next ?? '');
          final businessEnquiryPath = RegExp(
            r'^/business/[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}/enquiry$',
          ).hasMatch(next ?? '');
          final enquiryListPath =
              next == '/my-enquiries' || next == '/business-enquiries';
          return SignInScreen(
            next:
                orderPath ||
                    merchantPath ||
                    recommendationPath ||
                    notificationsPath ||
                    favouritesPath ||
                    businessProfilePath ||
                    businessEnquiryPath ||
                    enquiryListPath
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
