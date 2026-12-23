import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';

import '../../../core/location/place.dart';
import '../../../core/widgets/states.dart';
import '../data/discovery_repository.dart';

String placeLabel(BuildContext context, Place? place) =>
    place == null ? context.l10n.allGauteng : place.area ?? context.l10n.nearMe;

/// Device location on request, or an area picked by hand.
Future<void> showPlacePicker(BuildContext context) => showModalBottomSheet(
  context: context,
  isScrollControlled: true,
  showDragHandle: true,
  builder: (context) => Consumer(
    builder: (context, ref, _) {
      final places = ref.read(placeProvider.notifier);
      return SafeArea(
        child: SizedBox(
          height: MediaQuery.sizeOf(context).height * 0.7,
          child: ListView(
            children: [
              ListTile(
                leading: const Icon(Icons.my_location),
                title: Text(context.l10n.useMyLocation),
                onTap: () async {
                  final found = await places.useDevice();
                  if (!context.mounted) return;
                  if (!found) {
                    context.showMessage(context.l10n.locationUnavailable);
                  }
                  Navigator.pop(context);
                },
              ),
              ListTile(
                leading: const Icon(Icons.public),
                title: Text(context.l10n.allGauteng),
                onTap: () {
                  places.clear();
                  Navigator.pop(context);
                },
              ),
              const Divider(),
              ...ref
                  .watch(areasProvider)
                  .when(
                    loading: () => const [Loading()],
                    error: (error, _) => [
                      ErrorState(
                        error: error,
                        onRetry: () => ref.invalidate(areasProvider),
                      ),
                    ],
                    data: (areas) => [
                      for (final area in areas)
                        ListTile(
                          title: Text(area.name),
                          subtitle: Text(area.city),
                          onTap: () {
                            places.chooseArea(
                              area.name,
                              area.latitude,
                              area.longitude,
                            );
                            Navigator.pop(context);
                          },
                        ),
                    ],
                  ),
            ],
          ),
        ),
      );
    },
  ),
);
