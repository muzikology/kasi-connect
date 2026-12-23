import 'package:cached_network_image/cached_network_image.dart';
import 'package:material_ui/material_ui.dart';

import '../config/app_config.dart';
import '../theme/app_theme.dart';

/// A listing photo, or a branded tile when there is none or it cannot load.
class ListingPhoto extends StatelessWidget {
  const ListingPhoto({
    super.key,
    required this.photoId,
    required this.name,
    this.thumb = false,
    this.headers,
  });

  final String? photoId;
  final String name;
  final bool thumb;

  /// Needed to see photos that are not public yet.
  final Map<String, String>? headers;

  @override
  Widget build(BuildContext context) {
    final fallback = DecoratedBox(
      decoration: const BoxDecoration(
        gradient: LinearGradient(
          colors: [AppTheme.forestGreen, AppTheme.deepGreen],
          begin: Alignment.topLeft,
          end: Alignment.bottomRight,
        ),
      ),
      child: Center(
        child: Text(
          name.isEmpty ? '' : name.characters.first.toUpperCase(),
          style: const TextStyle(
            color: AppTheme.amber,
            fontSize: 40,
            fontWeight: FontWeight.w800,
          ),
        ),
      ),
    );
    if (photoId == null) return fallback;
    return CachedNetworkImage(
      imageUrl: AppConfig.photoUrl(photoId!, thumb: thumb),
      httpHeaders: headers,
      fit: BoxFit.cover,
      width: double.infinity,
      height: double.infinity,
      placeholder: (_, _) => fallback,
      errorWidget: (_, _, _) => fallback,
    );
  }
}
