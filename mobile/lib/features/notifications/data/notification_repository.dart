import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../core/network/api_client.dart';
import '../domain/notification.dart';

class NotificationRepository {
  NotificationRepository(this._api);

  final ApiClient _api;

  Future<NotificationInbox> inbox() async =>
      NotificationInbox.fromJson(await _api.get('/my/notifications'));

  Future<OrderNotification> markRead(String id) async =>
      OrderNotification.fromJson(await _api.post('/my/notifications/$id/read'));
}

final notificationRepositoryProvider = Provider(
  (ref) => NotificationRepository(ref.watch(apiProvider)),
);

final notificationInboxProvider = FutureProvider.autoDispose(
  (ref) => ref.watch(notificationRepositoryProvider).inbox(),
);
