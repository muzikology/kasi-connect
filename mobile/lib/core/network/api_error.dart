import 'package:dio/dio.dart';

/// A failure from the API, or from not reaching it.
class ApiError implements Exception {
  const ApiError(this.code, this.message, {this.statusCode, this.traceId});

  factory ApiError.from(Object error) {
    if (error is ApiError) return error;
    if (error is DioException) {
      final body = error.response?.data;
      if (body is Map && body['code'] is String) {
        final fields = body['errors'];
        final message = fields is List && fields.isNotEmpty
            ? '${fields.first['field']}: ${fields.first['message']}'
            : body['detail'] as String? ?? '';
        return ApiError(
          body['code'] as String,
          message,
          statusCode: error.response?.statusCode,
          traceId: body['traceId'] as String?,
        );
      }
      if (error.response == null) return const ApiError(offline, '');
      return ApiError(
        'HTTP_ERROR',
        '',
        statusCode: error.response?.statusCode,
        traceId: error.response?.headers.value('X-Request-Id'),
      );
    }
    return const ApiError('UNKNOWN', '');
  }

  static const offline = 'OFFLINE';

  final String code;
  final int? statusCode;
  final String? traceId;

  /// Written for people by the server; empty when there was no server reply.
  final String message;

  bool get isOffline => code == offline;

  @override
  String toString() => 'ApiError($code)';
}
