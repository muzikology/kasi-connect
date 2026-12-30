import 'package:dio/dio.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:kasiconnect/core/network/api_error.dart';

void main() {
  test('keeps API problem detail and status code', () {
    final request = RequestOptions(path: '/api/v1/my/businesses');
    final failure = ApiError.from(
      DioException(
        requestOptions: request,
        response: Response(
          requestOptions: request,
          statusCode: 422,
          data: {'code': 'LISTING_INCOMPLETE', 'detail': 'Add a product.'},
        ),
      ),
    );

    expect(failure.code, 'LISTING_INCOMPLETE');
    expect(failure.message, 'Add a product.');
    expect(failure.statusCode, 422);
  });

  test('reports an unexpected non-JSON HTTP response with its status', () {
    final request = RequestOptions(path: '/api/v1/my/businesses/1/submit');
    final failure = ApiError.from(
      DioException(
        requestOptions: request,
        response: Response(
          requestOptions: request,
          statusCode: 502,
          data: '<html>gateway error</html>',
        ),
      ),
    );

    expect(failure.code, 'HTTP_ERROR');
    expect(failure.statusCode, 502);
  });
}
