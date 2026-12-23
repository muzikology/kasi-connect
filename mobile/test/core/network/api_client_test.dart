import 'package:dio/dio.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:kasiconnect/core/network/api_client.dart';
import 'package:kasiconnect/core/network/api_error.dart';
import 'package:kasiconnect/core/storage/token_store.dart';
import 'package:kasiconnect/features/discovery/data/discovery_repository.dart';

import '../../support.dart';

void main() {
  ApiClient client(
    FakeServer server,
    MemoryTokens tokens, {
    void Function()? onSignedOut,
  }) => ApiClient(
    Dio(BaseOptions(baseUrl: 'https://api.test'))..httpClientAdapter = server,
    tokens,
    onSignedOut: onSignedOut ?? () {},
  );

  test('an expired token is renewed once and the request repeated', () async {
    final tokens = MemoryTokens()..tokens = const Tokens('old', 'r1');
    final server = FakeServer({
      'GET /me': (request) => request.headers['Authorization'] == 'Bearer new'
          ? (200, {'ok': true})
          : (401, {'code': 'UNAUTHENTICATED', 'detail': ''}),
      'POST /auth/refresh': (_) =>
          (200, {'accessToken': 'new', 'refreshToken': 'r2'}),
    });
    final api = client(server, tokens);

    final results = await Future.wait([api.get('/me'), api.get('/me')]);

    expect(results, hasLength(2));
    expect(server.calls.where((c) => c.path == '/auth/refresh'), hasLength(1));
    expect(tokens.tokens?.refresh, 'r2');
  });

  test('a refused renewal signs the person out', () async {
    final tokens = MemoryTokens()..tokens = const Tokens('old', 'r1');
    var signedOut = false;
    final server = FakeServer({
      'GET /me': (_) => (401, {'code': 'UNAUTHENTICATED', 'detail': ''}),
      'POST /auth/refresh': (_) =>
          (401, {'code': 'SESSION_EXPIRED', 'detail': ''}),
    });

    await expectLater(
      client(server, tokens, onSignedOut: () => signedOut = true).get('/me'),
      throwsA(isA<ApiError>()),
    );

    expect(signedOut, isTrue);
    expect(tokens.tokens, isNull);
  });

  test('saved results are shown when offline', () async {
    final server = FakeServer(browsingRoutes());
    final repository = DiscoveryRepository(
      client(server, MemoryTokens()),
      await emptyStore(),
    );
    await repository.search(const SearchFilters(query: 'kota'), null);
    server.offline = true;

    final saved = await repository.search(
      const SearchFilters(query: 'kota'),
      null,
    );

    expect(saved.stale, isTrue);
    expect(saved.value.items.single.name, 'Mama Joy Kitchen');
    await expectLater(
      repository.search(const SearchFilters(query: 'never searched'), null),
      throwsA(isA<ApiError>()),
    );
  });
}
