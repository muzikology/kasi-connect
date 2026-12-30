import 'dart:typed_data';

import 'package:flutter_test/flutter_test.dart';
import 'package:image/image.dart' as img;
import 'package:kasiconnect/features/merchant/data/photo_encoder.dart';

void main() {
  test('normalizes PNG input to a smaller-edge JPEG', () {
    final png = img.encodePng(img.Image(width: 2000, height: 1000));

    final encoded = encodeBusinessPhoto(Uint8List.fromList(png));
    final decoded = img.decodeImage(encoded);

    expect(decoded, isNotNull);
    expect(decoded!.width, 1600);
    expect(decoded.height, 800);
    expect(img.decodeJpg(encoded), isNotNull);
  });

  test('rejects data that is not a supported image', () {
    expect(
      () => encodeBusinessPhoto(Uint8List.fromList([0, 1, 2, 3])),
      throwsA(isA<FormatException>()),
    );
  });
}
