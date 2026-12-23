abstract final class AppConfig {
  // The default reaches the host machine from the Android emulator.
  static const apiBaseUrl = String.fromEnvironment(
    'API_BASE_URL',
    defaultValue: 'http://10.0.2.2:8081/api/v1',
  );

  /// The public OSM server is for light use only; set a commercial tile URL for launch.
  static const mapTileUrl = String.fromEnvironment(
    'MAP_TILE_URL',
    defaultValue: 'https://tile.openstreetmap.org/{z}/{x}/{y}.png',
  );

  static const userAgentPackage = 'za.co.kasiconnect';

  static String photoUrl(String id, {bool thumb = false}) =>
      '$apiBaseUrl/photos/$id${thumb ? '?thumb=true' : ''}';
}
