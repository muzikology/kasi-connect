import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../core/network/api_client.dart';
import '../domain/review.dart';

class ReviewRepository {
  ReviewRepository(this._api);

  final ApiClient _api;

  Future<OrderReviewStatus> statusForOrder(String orderId) async =>
      OrderReviewStatus.fromJson(
        await _api.get('/my/orders/$orderId/review') as Map<String, dynamic>,
      );

  Future<OrderReviewStatus> submit(
    String orderId,
    int rating,
    String comment,
  ) async => OrderReviewStatus.fromJson(
    await _api.post('/my/orders/$orderId/review', {
      'rating': rating,
      if (comment.trim().isNotEmpty) 'comment': comment.trim(),
    }) as Map<String, dynamic>,
  );
}

final reviewRepositoryProvider = Provider(
  (ref) => ReviewRepository(ref.watch(apiProvider)),
);

final orderReviewStatusProvider = FutureProvider.autoDispose.family(
  (ref, String orderId) =>
      ref.watch(reviewRepositoryProvider).statusForOrder(orderId),
);
