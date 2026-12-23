import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:kasiconnect/core/network/dio_provider.dart';

void main() {
  test('Dio client targets the versioned API with timeouts', () {
    final container = ProviderContainer.test();

    final options = container.read(dioProvider).options;

    expect(options.baseUrl, endsWith('/api/v1'));
    expect(options.connectTimeout, isNotNull);
    expect(options.receiveTimeout, isNotNull);
  });
}
