import 'package:dio/dio.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../storage/token_store.dart';
import 'api_error.dart';
import 'dio_provider.dart';

/// Adds the access token, renews it once when it expires and reports failures as [ApiError].
class ApiClient {
  ApiClient(this._dio, this._tokens, {required this.onSignedOut}) {
    _dio.interceptors.add(
      InterceptorsWrapper(
        onRequest: (options, handler) async {
          final tokens = await _tokens.read();
          if (tokens != null && !options.path.startsWith('/auth/')) {
            options.headers['Authorization'] = 'Bearer ${tokens.access}';
          }
          handler.next(options);
        },
      ),
    );
  }

  final Dio _dio;
  final TokenStore _tokens;
  final void Function() onSignedOut;
  Future<bool>? _refreshing;

  Future<dynamic> get(String path, {Map<String, dynamic>? query}) =>
      _send('GET', path, query: query);

  Future<dynamic> post(String path, [Object? body]) =>
      _send('POST', path, body: body);

  Future<dynamic> put(String path, [Object? body]) =>
      _send('PUT', path, body: body);

  Future<dynamic> patch(String path, [Object? body]) =>
      _send('PATCH', path, body: body);

  Future<dynamic> delete(String path) => _send('DELETE', path);

  Future<dynamic> _send(
    String method,
    String path, {
    Object? body,
    Map<String, dynamic>? query,
    bool retried = false,
  }) async {
    try {
      final response = await _dio.request<dynamic>(
        path,
        // Multipart bodies can only be sent once, so each attempt gets a copy.
        data: body is FormData ? body.clone() : body,
        queryParameters: query,
        options: Options(method: method),
      );
      return response.data;
    } on DioException catch (error) {
      if (error.response?.statusCode == 401 &&
          !retried &&
          !path.startsWith('/auth/')) {
        // Retried with the new token, or anonymously if the session has ended.
        if (await (_refreshing ??= _refresh()) ||
            await _tokens.read() == null) {
          return _send(method, path, body: body, query: query, retried: true);
        }
      }
      throw ApiError.from(error);
    }
  }

  Future<bool> _refresh() async {
    try {
      final tokens = await _tokens.read();
      if (tokens == null) return false;
      final response = await _dio.post<dynamic>(
        '/auth/refresh',
        data: {'refreshToken': tokens.refresh},
      );
      await _tokens.write(
        Tokens(
          response.data['accessToken'] as String,
          response.data['refreshToken'] as String,
        ),
      );
      return true;
    } on DioException catch (error) {
      // Only a refusal ends the session; a dropped connection does not.
      if (error.response?.statusCode == 401) {
        await _tokens.clear();
        onSignedOut();
      }
      return false;
    } finally {
      _refreshing = null;
    }
  }
}

/// Raised when the server ends the session, so that the UI can sign out.
class SessionExpiry extends Notifier<int> {
  @override
  int build() => 0;

  void signal() => state++;
}

final sessionExpiryProvider = NotifierProvider<SessionExpiry, int>(
  SessionExpiry.new,
);

final apiProvider = Provider<ApiClient>(
  (ref) => ApiClient(
    ref.watch(dioProvider),
    ref.watch(tokenStoreProvider),
    onSignedOut: () => ref.read(sessionExpiryProvider.notifier).signal(),
  ),
);
