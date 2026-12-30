import 'dart:typed_data';

import 'package:image/image.dart' as img;

const _maxPhotoEdge = 1600;
const _jpegQuality = 78;

Uint8List encodeBusinessPhoto(Uint8List bytes) {
  final decoded = img.decodeImage(bytes);
  if (decoded == null) {
    throw const FormatException('Unsupported image format.');
  }

  final oriented = img.bakeOrientation(decoded);
  final flattened = img.Image(
    width: oriented.width,
    height: oriented.height,
    numChannels: 3,
  )..clear(img.ColorRgb8(255, 255, 255));
  img.compositeImage(flattened, oriented);
  final longestEdge = flattened.width > flattened.height
      ? flattened.width
      : flattened.height;
  final normalized = longestEdge > _maxPhotoEdge
      ? img.copyResize(
          flattened,
          width: flattened.width >= flattened.height ? _maxPhotoEdge : null,
          height: flattened.height > flattened.width ? _maxPhotoEdge : null,
          interpolation: img.Interpolation.average,
        )
      : flattened;

  return Uint8List.fromList(img.encodeJpg(normalized, quality: _jpegQuality));
}
