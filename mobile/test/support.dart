import 'dart:convert';

import 'package:dio/dio.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:kasiconnect/app.dart';
import 'package:kasiconnect/core/network/dio_provider.dart';
import 'package:kasiconnect/core/storage/local_store.dart';
import 'package:kasiconnect/core/storage/token_store.dart';
import 'package:shared_preferences/shared_preferences.dart';

/// Tokens in memory, so tests need no platform keystore.
class MemoryTokens implements TokenStore {
  Tokens? tokens;

  @override
  Future<Tokens?> read() async => tokens;

  @override
  Future<void> write(Tokens value) async => tokens = value;

  @override
  Future<void> clear() async => tokens = null;
}

typedef Reply = (int status, Object? body);

/// Answers API calls from a table of "METHOD /path" handlers and records them.
class FakeServer implements HttpClientAdapter {
  FakeServer(this.routes);

  final Map<String, Reply Function(RequestOptions request)> routes;
  final calls = <RequestOptions>[];
  var offline = false;

  @override
  Future<ResponseBody> fetch(
    RequestOptions options,
    Stream<List<int>>? requestStream,
    Future<void>? cancelFuture,
  ) async {
    calls.add(options);
    if (offline) {
      throw DioException.connectionError(
        requestOptions: options,
        reason: 'offline',
      );
    }
    final handler = routes['${options.method} ${options.path}'];
    final (status, body) =
        handler?.call(options) ?? (404, {'code': 'NOT_FOUND', 'detail': ''});
    return ResponseBody.fromString(
      jsonEncode(body),
      status,
      headers: {
        Headers.contentTypeHeader: [Headers.jsonContentType],
      },
    );
  }

  @override
  void close({bool force = false}) {}
}

Map<String, dynamic> cardJson(String id, String name, {bool open = true}) => {
  'id': id,
  'name': name,
  'categories': 'Kota and fast food',
  'suburb': 'Soweto',
  'distanceMetres': null,
  'openNow': open,
  'offersDelivery': true,
  'offersCollection': false,
  'phoneVerified': true,
  'identityVerified': false,
  'photoId': null,
  'latitude': -26.25,
  'longitude': 27.85,
};

Map<String, dynamic> pageJson(List<Map<String, dynamic>> items) => {
  'items': items,
  'page': 0,
  'size': 20,
  'totalElements': items.length,
  'totalPages': items.isEmpty ? 0 : 1,
};

Map<String, Reply Function(RequestOptions)> browsingRoutes() => {
  'GET /categories': (_) => (
    200,
    [
      {'id': 'c1', 'parentId': null, 'name': 'Food and drink', 'slug': 'food'},
    ],
  ),
  'GET /areas': (_) => (
    200,
    [
      {
        'name': 'Soweto',
        'city': 'Johannesburg',
        'latitude': -26.2485,
        'longitude': 27.854,
      },
    ],
  ),
  'POST /geocoding/search': (_) => (
    200,
    [
      {
        'displayName': '12 Main Road, Soweto, Johannesburg',
        'latitude': -26.25,
        'longitude': 27.85,
      },
    ],
  ),
  'GET /search/businesses': (_) =>
      (200, pageJson([cardJson('b1', 'Mama Joy Kitchen')])),
};

Future<LocalStore> emptyStore() async {
  SharedPreferences.setMockInitialValues({});
  return LocalStore(await SharedPreferences.getInstance());
}

Future<void> pumpApp(
  WidgetTester tester,
  FakeServer server, {
  MemoryTokens? tokens,
}) async {
  final store = await emptyStore();
  await tester.pumpWidget(
    ProviderScope(
      retry: (_, _) => null,
      overrides: [
        localStoreProvider.overrideWithValue(store),
        tokenStoreProvider.overrideWithValue(tokens ?? MemoryTokens()),
        dioProvider.overrideWithValue(
          Dio(BaseOptions(baseUrl: 'https://api.test/api/v1'))
            ..httpClientAdapter = server,
        ),
      ],
      child: const KasiConnectApp(),
    ),
  );
  await tester.pumpAndSettle();
}
