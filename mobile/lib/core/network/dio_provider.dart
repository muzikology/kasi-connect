import 'package:dio/dio.dart';
import 'package:flutter/foundation.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

// The default reaches the host machine from the Android emulator.
const _apiBaseUrl = String.fromEnvironment(
  'API_BASE_URL',
  defaultValue: 'http://10.0.2.2:8081/api/v1',
);

final dioProvider = Provider<Dio>((ref) {
  if (kReleaseMode && !_apiBaseUrl.startsWith('https://')) {
    throw StateError('Release builds need an https API_BASE_URL.');
  }

  final dio = Dio(
    BaseOptions(
      baseUrl: _apiBaseUrl,
      connectTimeout: const Duration(seconds: 15),
      // Browsers reject a send timeout on requests without a body.
      sendTimeout: kIsWeb ? null : const Duration(seconds: 30),
      receiveTimeout: const Duration(seconds: 30),
      headers: {'Accept': 'application/json, application/problem+json'},
    ),
  );
  ref.onDispose(dio.close);
  return dio;
});
