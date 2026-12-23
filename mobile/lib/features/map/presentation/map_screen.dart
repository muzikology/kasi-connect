import 'package:flutter_map/flutter_map.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:latlong2/latlong.dart';
import 'package:material_ui/material_ui.dart';

import '../../../core/config/app_config.dart';
import '../../../core/location/place.dart';
import '../../../core/theme/app_theme.dart';
import '../../../core/widgets/states.dart';
import '../../discovery/data/discovery_repository.dart';
import '../../discovery/domain/models.dart';
import '../../discovery/presentation/business_card.dart';
import '../../discovery/presentation/place_picker.dart';

const _gauteng = LatLng(-26.15, 28.05);

/// The nearest listings to the chosen place, as pins.
final mapListingsProvider = FutureProvider(
  (ref) => ref
      .watch(discoveryRepositoryProvider)
      .search(const SearchFilters(), ref.watch(placeProvider), size: 50),
);

Widget mapTiles() => TileLayer(
  urlTemplate: AppConfig.mapTileUrl,
  userAgentPackageName: AppConfig.userAgentPackage,
);

Widget mapAttribution() =>
    SimpleAttributionLayer.singleLink(text: '© OpenStreetMap contributors');

class MapScreen extends ConsumerStatefulWidget {
  const MapScreen({super.key});

  @override
  ConsumerState<MapScreen> createState() => _MapScreenState();
}

class _MapScreenState extends ConsumerState<MapScreen> {
  final _map = MapController();
  BusinessCardData? _selected;

  @override
  void dispose() {
    _map.dispose();
    super.dispose();
  }

  /// Zooms so that the chosen place and its closest listings are both in view.
  void _showNearest() {
    final place = ref.read(placeProvider);
    final points = [
      if (place != null) LatLng(place.latitude, place.longitude),
      for (final b
          in (ref.read(mapListingsProvider).value?.value.items ??
                  const <BusinessCardData>[])
              .take(place == null ? 50 : 3))
        if (b.latitude != null && b.longitude != null)
          LatLng(b.latitude!, b.longitude!),
    ];
    if (points.isEmpty) {
      _map.move(_gauteng, 10);
    } else {
      _map.fitCamera(
        CameraFit.coordinates(
          coordinates: points,
          padding: const EdgeInsets.all(56),
          maxZoom: 14,
        ),
      );
    }
  }

  @override
  Widget build(BuildContext context) {
    final place = ref.watch(placeProvider);
    final listings = ref.watch(mapListingsProvider);
    ref.listen(mapListingsProvider, (_, next) {
      if (!next.isLoading && next.hasValue) _showNearest();
    });

    return Scaffold(
      appBar: AppBar(
        title: Text(context.l10n.navMap),
        actions: [
          TextButton.icon(
            onPressed: () => showPlacePicker(context),
            icon: const Icon(Icons.place),
            label: Text(placeLabel(context, place)),
          ),
        ],
      ),
      body: Stack(
        children: [
          FlutterMap(
            mapController: _map,
            options: MapOptions(
              initialCenter: place == null
                  ? _gauteng
                  : LatLng(place.latitude, place.longitude),
              initialZoom: place == null ? 10 : 13,
              onTap: (_, _) => setState(() => _selected = null),
            ),
            children: [
              mapTiles(),
              MarkerLayer(
                markers: [
                  for (final b
                      in listings.value?.value.items ??
                          const <BusinessCardData>[])
                    if (b.latitude != null && b.longitude != null)
                      Marker(
                        point: LatLng(b.latitude!, b.longitude!),
                        width: 48,
                        height: 48,
                        alignment: Alignment.topCenter,
                        child: IconButton(
                          tooltip: b.name,
                          padding: EdgeInsets.zero,
                          iconSize: 44,
                          color: _selected?.id == b.id
                              ? AppTheme.amber
                              : AppTheme.forestGreen,
                          icon: const Icon(Icons.location_on),
                          onPressed: () => setState(() => _selected = b),
                        ),
                      ),
                ],
              ),
              mapAttribution(),
            ],
          ),
          if (listings.hasError)
            Positioned(
              left: 16,
              right: 16,
              top: 16,
              child: Card(
                child: ListTile(
                  title: Text(context.errorText(listings.error!)),
                  trailing: TextButton(
                    onPressed: () => ref.invalidate(mapListingsProvider),
                    child: Text(context.l10n.retry),
                  ),
                ),
              ),
            ),
          if (_selected != null)
            Positioned(
              left: 16,
              right: 16,
              bottom: 28,
              child: Narrow(
                child: ConstrainedBox(
                  constraints: BoxConstraints(
                    maxHeight: MediaQuery.sizeOf(context).height * 0.5,
                  ),
                  child: SingleChildScrollView(
                    child: BusinessCard(business: _selected!),
                  ),
                ),
              ),
            ),
        ],
      ),
    );
  }
}
