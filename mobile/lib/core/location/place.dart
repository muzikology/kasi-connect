import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:geolocator/geolocator.dart';

import '../storage/local_store.dart';

/// Where "nearby" is measured from: the phone's position or a chosen area.
class Place {
  const Place(this.latitude, this.longitude, {this.area});

  final double latitude;
  final double longitude;

  /// Null when this is the phone's own position.
  final String? area;
}

class PlaceNotifier extends Notifier<Place?> {
  static const _key = 'place';

  @override
  Place? build() {
    final saved = ref.watch(localStoreProvider).read(_key);
    if (saved is! Map) return null;
    return Place(
      saved['latitude'] as double,
      saved['longitude'] as double,
      area: saved['area'] as String,
    );
  }

  void chooseArea(String name, double latitude, double longitude) {
    ref.read(localStoreProvider).write(_key, {
      'area': name,
      'latitude': latitude,
      'longitude': longitude,
    });
    state = Place(latitude, longitude, area: name);
  }

  void clear() {
    ref.read(localStoreProvider).remove(_key);
    state = null;
  }

  /// Asks for permission only now, and does not store the position.
  Future<bool> useDevice() async {
    final position = await ref.read(locationServiceProvider).current();
    if (position == null) return false;
    state = Place(position.latitude, position.longitude);
    return true;
  }
}

class LocationService {
  const LocationService();

  Future<({double latitude, double longitude})?> current() async {
    try {
      var permission = await Geolocator.checkPermission();
      if (permission == LocationPermission.denied) {
        permission = await Geolocator.requestPermission();
      }
      if (permission == LocationPermission.denied ||
          permission == LocationPermission.deniedForever) {
        return null;
      }
      final position = await Geolocator.getCurrentPosition(
        locationSettings: const LocationSettings(
          accuracy: LocationAccuracy.medium,
          timeLimit: Duration(seconds: 15),
        ),
      );
      return (latitude: position.latitude, longitude: position.longitude);
    } on Exception {
      return null;
    }
  }
}

final locationServiceProvider = Provider<LocationService>(
  (ref) => const LocationService(),
);

final placeProvider = NotifierProvider<PlaceNotifier, Place?>(
  PlaceNotifier.new,
);
