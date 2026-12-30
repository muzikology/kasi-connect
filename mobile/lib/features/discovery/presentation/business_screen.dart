import 'package:flutter_map/flutter_map.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';
import 'package:latlong2/latlong.dart';
import 'package:material_ui/material_ui.dart';
import 'package:url_launcher/url_launcher.dart';

import '../../../core/config/app_config.dart';
import '../../../core/location/place.dart';
import '../../../core/network/api_error.dart';
import '../../../core/storage/token_store.dart';
import '../../../core/theme/app_theme.dart';
import '../../../core/widgets/listing_photo.dart';
import '../../../core/widgets/states.dart';
import '../../favourites/data/favourites_repository.dart';
import '../data/discovery_repository.dart';
import '../domain/models.dart';
import 'business_card.dart';

String priceText(BuildContext context, double? price) =>
    price == null ? context.l10n.askForPrice : 'R ${price.toStringAsFixed(2)}';

String dayName(BuildContext context, int day) {
  final s = context.l10n;
  return [s.day1, s.day2, s.day3, s.day4, s.day5, s.day6, s.day7][day - 1];
}

class BusinessScreen extends ConsumerWidget {
  const BusinessScreen({super.key, required this.id});

  final String id;

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final profile = ref.watch(profileProvider(id));
    return profile.when(
      loading: () => Scaffold(appBar: AppBar(), body: const Loading()),
      error: (error, _) => Scaffold(
        appBar: AppBar(),
        body: ErrorState(
          error: error,
          onRetry: () => ref.invalidate(profileProvider(id)),
        ),
      ),
      data: (data) => _Profile(profile: data.value, stale: data.stale),
    );
  }
}

class _Profile extends ConsumerWidget {
  const _Profile({required this.profile, required this.stale});

  final BusinessProfile profile;
  final bool stale;

  Future<void> _toggleFavourite(
    BuildContext context,
    WidgetRef ref,
    String businessId,
    bool saved,
  ) async {
    final tokens = await ref.read(tokenStoreProvider).read();
    if (tokens == null) {
      final signIn = Uri(
        path: '/sign-in',
        queryParameters: {'next': '/business/$businessId'},
      );
      if (context.mounted) context.push(signIn.toString());
      return;
    }
    try {
      final repository = ref.read(favouritesRepositoryProvider);
      if (saved) {
        await repository.remove(businessId);
      } else {
        await repository.save(businessId);
      }
      ref.invalidate(favouriteStatusProvider(businessId));
      ref.invalidate(favouritesProvider);
      if (context.mounted) {
        context.showMessage(
          saved
              ? context.l10n.businessRemovedFromFavourites
              : context.l10n.businessAddedToFavourites,
        );
      }
    } on ApiError catch (error) {
      if (context.mounted) context.showMessage(context.errorText(error));
    }
  }

  Future<void> _open(BuildContext context, Uri uri) async {
    var opened = false;
    try {
      opened = await launchUrl(uri, mode: LaunchMode.externalApplication);
    } on Exception {
      opened = false;
    }
    if (!opened && context.mounted) {
      context.showMessage(context.l10n.cannotOpen);
    }
  }

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final theme = Theme.of(context);
    final b = profile.summary;
    final favourite = ref.watch(favouriteStatusProvider(b.id));
    final place = ref.watch(placeProvider);
    final heading = theme.textTheme.titleMedium?.copyWith(
      fontWeight: FontWeight.w800,
    );
    final businessPoint = b.latitude == null || b.longitude == null
        ? null
        : LatLng(b.latitude!, b.longitude!);
    final origin = place == null
        ? null
        : LatLng(place.latitude, place.longitude);
    Widget section(String title, List<Widget> children) => Padding(
      padding: const EdgeInsets.only(top: 24),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Text(title, style: heading),
          const SizedBox(height: 8),
          ...children,
        ],
      ),
    );

    return Scaffold(
      appBar: AppBar(
        actions: [
          IconButton(
            tooltip: favourite.when(
              data: (saved) => saved
                  ? context.l10n.removeFavourite
                  : context.l10n.saveBusiness,
              loading: () => context.l10n.saveBusiness,
              error: (_, _) => context.l10n.saveBusiness,
            ),
            onPressed: favourite.isLoading
                ? null
                : favourite.hasError
                ? () => ref.invalidate(favouriteStatusProvider(b.id))
                : () => _toggleFavourite(
                    context,
                    ref,
                    b.id,
                    favourite.value ?? false,
                  ),
            icon: Icon(
              favourite.value == true ? Icons.favorite : Icons.favorite_border,
            ),
          ),
        ],
      ),
      bottomNavigationBar: SafeArea(
        child: Padding(
          padding: const EdgeInsets.fromLTRB(12, 8, 12, 12),
          child: Row(
            spacing: 8,
            children: [
              if (profile.phone != null)
                Expanded(
                  child: _Action(
                    icon: Icons.call,
                    label: context.l10n.call,
                    onPressed: () =>
                        _open(context, Uri(scheme: 'tel', path: profile.phone)),
                  ),
                ),
              if (profile.whatsapp != null)
                Expanded(
                  child: _Action(
                    icon: Icons.chat,
                    label: context.l10n.whatsapp,
                    onPressed: () => _open(
                      context,
                      Uri.https(
                        'wa.me',
                        '/${profile.whatsapp!.replaceAll('+', '')}',
                      ),
                    ),
                  ),
                ),
              if (b.latitude != null)
                Expanded(
                  child: _Action(
                    icon: Icons.directions,
                    label: context.l10n.directions,
                    onPressed: () => _open(
                      context,
                      Uri.https('www.google.com', '/maps/dir/', {
                        'api': '1',
                        'destination': '${b.latitude},${b.longitude}',
                        if (place != null)
                          'origin': '${place.latitude},${place.longitude}',
                      }),
                    ),
                  ),
                ),
            ],
          ),
        ),
      ),
      body: ListView(
        children: [
          Narrow(
            child: Padding(
              padding: const EdgeInsets.all(16),
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  if (stale) const OfflineBanner(),
                  ClipRRect(
                    borderRadius: BorderRadius.circular(20),
                    child: AspectRatio(
                      aspectRatio: 1.7,
                      child: profile.photoIds.isEmpty
                          ? ListingPhoto(photoId: null, name: b.name)
                          : PageView(
                              children: [
                                for (final photo in profile.photoIds)
                                  ListingPhoto(photoId: photo, name: b.name),
                              ],
                            ),
                    ),
                  ),
                  const SizedBox(height: 16),
                  Text(
                    b.name,
                    style: theme.textTheme.headlineSmall?.copyWith(
                      fontWeight: FontWeight.w800,
                    ),
                  ),
                  if (b.categories.isNotEmpty) Text(b.categories),
                  const SizedBox(height: 10),
                  Wrap(
                    spacing: 8,
                    runSpacing: 8,
                    crossAxisAlignment: WrapCrossAlignment.center,
                    children: [
                      OpenBadge(open: b.openNow),
                      if (b.phoneVerified)
                        Chip(
                          avatar: const Icon(Icons.phone_android, size: 16),
                          label: Text(context.l10n.phoneVerified),
                        ),
                      if (b.identityVerified)
                        Chip(
                          avatar: const Icon(Icons.verified, size: 16),
                          label: Text(context.l10n.identityVerified),
                        ),
                      if (b.offersDelivery)
                        Chip(label: Text(context.l10n.delivery)),
                      if (b.offersCollection)
                        Chip(label: Text(context.l10n.collection)),
                    ],
                  ),
                  if (place == null)
                    OutlinedButton.icon(
                      onPressed: () async {
                        final found = await ref
                            .read(placeProvider.notifier)
                            .useDevice();
                        if (!found && context.mounted) {
                          context.showMessage(context.l10n.locationUnavailable);
                        }
                      },
                      icon: const Icon(Icons.my_location),
                      label: Text(context.l10n.showDistance),
                    ),
                  if (place != null && businessPoint != null) ...[
                    const SizedBox(height: 12),
                    Text(
                      place.area == null
                          ? context.l10n.distanceFromYou(
                              distanceText(
                                    context,
                                    b.distanceMetres,
                                    approximate: b.distanceApproximate,
                                  ) ??
                                  '',
                            )
                          : context.l10n.distanceFromArea(
                              place.area!,
                              distanceText(
                                    context,
                                    b.distanceMetres,
                                    approximate: b.distanceApproximate,
                                  ) ??
                                  '',
                            ),
                      style: theme.textTheme.titleSmall?.copyWith(
                        fontWeight: FontWeight.w700,
                      ),
                    ),
                    if (profile.homeBased)
                      Padding(
                        padding: const EdgeInsets.only(top: 4, bottom: 8),
                        child: Text(
                          context.l10n.approximateLocation,
                          style: theme.textTheme.bodySmall,
                        ),
                      ),
                    SizedBox(
                      height: 210,
                      child: ClipRRect(
                        borderRadius: BorderRadius.circular(20),
                        child: FlutterMap(
                          options: MapOptions(
                            initialCenter: LatLng(
                              (place.latitude + businessPoint.latitude) / 2,
                              (place.longitude + businessPoint.longitude) / 2,
                            ),
                            initialZoom: (b.distanceMetres ?? 0) < 2000
                                ? 13
                                : (b.distanceMetres ?? 0) < 15000
                                ? 11
                                : (b.distanceMetres ?? 0) < 50000
                                ? 8
                                : (b.distanceMetres ?? 0) < 200000
                                ? 6
                                : (b.distanceMetres ?? 0) < 1000000
                                ? 4
                                : 3,
                            interactionOptions: const InteractionOptions(
                              flags:
                                  InteractiveFlag.all & ~InteractiveFlag.rotate,
                            ),
                          ),
                          children: [
                            TileLayer(
                              urlTemplate: AppConfig.mapTileUrl,
                              userAgentPackageName: AppConfig.userAgentPackage,
                            ),
                            PolylineLayer(
                              polylines: [
                                Polyline(
                                  points: [origin!, businessPoint],
                                  color: theme.colorScheme.primary,
                                  strokeWidth: 3,
                                ),
                              ],
                            ),
                            MarkerLayer(
                              markers: [
                                Marker(
                                  point: origin,
                                  width: 42,
                                  height: 42,
                                  child: const Icon(
                                    Icons.person_pin_circle,
                                    color: Color(0xFF2475D0),
                                    size: 40,
                                  ),
                                ),
                                Marker(
                                  point: businessPoint,
                                  width: 42,
                                  height: 42,
                                  child: const Icon(
                                    Icons.location_on,
                                    color: AppTheme.forestGreen,
                                    size: 40,
                                  ),
                                ),
                              ],
                            ),
                            SimpleAttributionLayer.singleLink(
                              text: '© OpenStreetMap contributors',
                            ),
                          ],
                        ),
                      ),
                    ),
                  ],
                  if (profile.description != null)
                    section(context.l10n.about, [Text(profile.description!)]),
                  if (profile.promotions.isNotEmpty)
                    section(context.l10n.businessPromotions, [
                      for (final promotion in profile.promotions)
                        Card(
                          child: ListTile(
                            leading: const Icon(Icons.local_offer_outlined),
                            title: Text(promotion.title),
                            subtitle: promotion.description == null
                                ? null
                                : Text(promotion.description!),
                            trailing: Text(
                              context.l10n.promotionEndsOn(
                                MaterialLocalizations.of(
                                  context,
                                ).formatMediumDate(promotion.endsAt.toLocal()),
                              ),
                            ),
                          ),
                        ),
                    ]),
                  section(context.l10n.businessReviews, [
                    if (profile.reviews.reviewCount == 0)
                      Text(context.l10n.noBusinessReviews)
                    else ...[
                      Text(
                        context.l10n.reviewAverage(
                          profile.reviews.averageRating!.toStringAsFixed(1),
                          profile.reviews.reviewCount,
                        ),
                        style: heading,
                      ),
                      const SizedBox(height: 8),
                      for (final review in profile.reviews.reviews)
                        Card(
                          child: ListTile(
                            leading: CircleAvatar(
                              child: Text('${review.rating}★'),
                            ),
                            title: Text('${review.rating} / 5'),
                            subtitle: review.comment == null
                                ? null
                                : Text(review.comment!),
                            trailing: Text(
                              review.createdAt.toLocal().toString().substring(
                                0,
                                10,
                              ),
                            ),
                          ),
                        ),
                    ],
                  ]),
                  section(context.l10n.productsAndServices, [
                    for (final item in profile.items)
                      Padding(
                        padding: const EdgeInsets.only(bottom: 8),
                        child: Card(
                          child: ListTile(
                            title: Text(item.name),
                            subtitle: item.description == null && item.available
                                ? null
                                : Text(
                                    [
                                      item.description,
                                      if (!item.available)
                                        context.l10n.unavailable,
                                    ].nonNulls.join('\n'),
                                  ),
                            trailing: Text(
                              priceText(context, item.price),
                              style: heading,
                            ),
                          ),
                        ),
                      ),
                  ]),
                  if ((b.offersDelivery || b.offersCollection) &&
                      profile.items.any(
                        (item) => item.available && item.price != null,
                      )) ...[
                    const SizedBox(height: 16),
                    SizedBox(
                      width: double.infinity,
                      child: FilledButton.icon(
                        onPressed: () =>
                            context.push('/business/${b.id}/order'),
                        icon: const Icon(Icons.shopping_bag_outlined),
                        label: Text(context.l10n.requestOrder),
                      ),
                    ),
                  ],
                  const SizedBox(height: 12),
                  SizedBox(
                    width: double.infinity,
                    child: OutlinedButton.icon(
                      onPressed: () =>
                          context.push('/business/${b.id}/enquiry'),
                      icon: const Icon(Icons.mail_outline),
                      label: Text(context.l10n.sendEnquiry),
                    ),
                  ),
                  section(context.l10n.openingHours, [
                    if (profile.hours.isEmpty) Text(context.l10n.hoursNotGiven),
                    if (profile.hours.isNotEmpty)
                      for (var day = 1; day <= 7; day++)
                        Padding(
                          padding: const EdgeInsets.symmetric(vertical: 2),
                          child: Row(
                            children: [
                              Expanded(child: Text(dayName(context, day))),
                              Text(
                                profile.hours.any((h) => h.day == day)
                                    ? profile.hours
                                          .where((h) => h.day == day)
                                          .map(
                                            (h) => '${h.opens} – ${h.closes}',
                                          )
                                          .join(', ')
                                    : context.l10n.closedDay,
                              ),
                            ],
                          ),
                        ),
                  ]),
                  section(context.l10n.location, [
                    Text(
                      [
                        b.suburb,
                        profile.landmark,
                        distanceText(context, b.distanceMetres),
                      ].nonNulls.join(' · '),
                    ),
                    if (profile.homeBased)
                      Padding(
                        padding: const EdgeInsets.only(top: 8),
                        child: Notice(text: context.l10n.approximateLocation),
                      ),
                  ]),
                  const SizedBox(height: 16),
                  TextButton.icon(
                    onPressed: () => showModalBottomSheet(
                      context: context,
                      isScrollControlled: true,
                      showDragHandle: true,
                      builder: (_) => _ReportSheet(businessId: b.id),
                    ),
                    icon: const Icon(Icons.flag_outlined),
                    label: Text(context.l10n.reportListing),
                  ),
                ],
              ),
            ),
          ),
        ],
      ),
    );
  }
}

class _Action extends StatelessWidget {
  const _Action({
    required this.icon,
    required this.label,
    required this.onPressed,
  });

  final IconData icon;
  final String label;
  final VoidCallback onPressed;

  @override
  Widget build(BuildContext context) => FilledButton(
    style: FilledButton.styleFrom(padding: const EdgeInsets.all(8)),
    onPressed: onPressed,
    child: Column(
      mainAxisSize: MainAxisSize.min,
      children: [
        Icon(icon),
        Text(label, maxLines: 1, overflow: TextOverflow.ellipsis),
      ],
    ),
  );
}

class _ReportSheet extends ConsumerStatefulWidget {
  const _ReportSheet({required this.businessId});

  final String businessId;

  @override
  ConsumerState<_ReportSheet> createState() => _ReportSheetState();
}

class _ReportSheetState extends ConsumerState<_ReportSheet> {
  final _details = TextEditingController();
  String _reason = 'WRONG_DETAILS';
  bool _sending = false;
  String? _error;

  @override
  void dispose() {
    _details.dispose();
    super.dispose();
  }

  Future<void> _send() async {
    setState(() => _sending = true);
    try {
      await ref
          .read(discoveryRepositoryProvider)
          .report(widget.businessId, _reason, _details.text.trim());
      if (!mounted) return;
      context.showMessage(context.l10n.reportThanks);
      Navigator.pop(context);
    } on Exception catch (error) {
      if (mounted) {
        setState(() {
          _sending = false;
          _error = context.errorText(error);
        });
      }
    }
  }

  @override
  Widget build(BuildContext context) {
    final s = context.l10n;
    final reasons = {
      'WRONG_DETAILS': s.reasonWrongDetails,
      'CLOSED': s.reasonClosed,
      'OFFENSIVE': s.reasonOffensive,
      'SCAM': s.reasonScam,
      'NOT_MY_BUSINESS': s.reasonNotMine,
      'OTHER': s.reasonOther,
    };
    return Padding(
      padding: EdgeInsets.fromLTRB(
        16,
        0,
        16,
        MediaQuery.viewInsetsOf(context).bottom + 16,
      ),
      child: SingleChildScrollView(
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [
            Text(s.reportReason, style: Theme.of(context).textTheme.titleLarge),
            const SizedBox(height: 8),
            Wrap(
              spacing: 8,
              children: [
                for (final entry in reasons.entries)
                  ChoiceChip(
                    label: Text(entry.value),
                    selected: _reason == entry.key,
                    onSelected: (_) => setState(() => _reason = entry.key),
                  ),
              ],
            ),
            const SizedBox(height: 12),
            TextField(
              controller: _details,
              maxLength: 500,
              maxLines: 3,
              decoration: InputDecoration(labelText: s.reportDetails),
            ),
            if (_error != null) Notice(text: _error!),
            FilledButton(
              onPressed: _sending ? null : _send,
              child: Text(s.reportSend),
            ),
          ],
        ),
      ),
    );
  }
}
