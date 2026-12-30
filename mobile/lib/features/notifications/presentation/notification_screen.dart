import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';
import 'package:material_ui/material_ui.dart';

import '../../../core/network/api_error.dart';
import '../../../core/widgets/states.dart';
import '../../../l10n/app_localizations.dart';
import '../data/notification_repository.dart';
import '../domain/notification.dart';

class NotificationScreen extends ConsumerWidget {
  const NotificationScreen({super.key});

  Future<void> _open(
    BuildContext context,
    WidgetRef ref,
    OrderNotification notification,
  ) async {
    final path = switch (notification.type) {
      'ENQUIRY_SUBMITTED' =>
        notification.enquiryId == null
            ? null
            : '/business-enquiries/${notification.enquiryId}',
      _ =>
        notification.orderId == null
            ? null
            : notification.recipientRole == 'MERCHANT'
            ? '/business-orders/${notification.orderId}'
            : '/my-orders/${notification.orderId}',
    };
    if (path == null) {
      context.showMessage(context.l10n.notificationUnavailable);
      return;
    }
    try {
      await ref.read(notificationRepositoryProvider).markRead(notification.id);
      ref.invalidate(notificationInboxProvider);
      if (!context.mounted) return;
      context.push(path);
    } on ApiError catch (error) {
      if (context.mounted) context.showMessage(context.errorText(error));
    }
  }

  String _title(AppLocalizations strings, String type) => switch (type) {
    'ORDER_SUBMITTED' => strings.orderNotificationSubmitted,
    'ORDER_ACCEPTED' => strings.orderNotificationAccepted,
    'ORDER_REJECTED' => strings.orderNotificationRejected,
    'ORDER_CANCELLED' => strings.orderNotificationCancelled,
    'ORDER_EXPIRED' => strings.orderNotificationExpired,
    'ORDER_READY' => strings.orderNotificationReady,
    'ORDER_COMPLETED' => strings.orderNotificationCompleted,
    'ENQUIRY_SUBMITTED' => strings.enquiryNotificationSubmitted,
    _ => strings.notification,
  };

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final inbox = ref.watch(notificationInboxProvider);
    final strings = context.l10n;
    return Scaffold(
      appBar: AppBar(title: Text(strings.notifications)),
      body: inbox.when(
        loading: () => const Loading(),
        error: (error, _) => ErrorState(
          error: error,
          onRetry: () => ref.invalidate(notificationInboxProvider),
        ),
        data: (value) => value.notifications.isEmpty
            ? MessageState(
                icon: Icons.notifications_none_outlined,
                title: strings.noNotifications,
              )
            : Narrow(
                child: ListView(
                  padding: const EdgeInsets.all(16),
                  children: [
                    Padding(
                      padding: const EdgeInsets.only(bottom: 8),
                      child: Text(
                        strings.unreadNotifications(value.unreadCount),
                      ),
                    ),
                    for (final notification in value.notifications)
                      Card(
                        child: ListTile(
                          leading: Icon(
                            notification.isRead
                                ? Icons.notifications_none_outlined
                                : Icons.notifications_active_outlined,
                          ),
                          title: Text(_title(strings, notification.type)),
                          subtitle: Text(
                            notification.type == 'ENQUIRY_SUBMITTED'
                                ? strings.openEnquiryNotification
                                : strings.openOrderNotification,
                          ),
                          trailing: const Icon(Icons.chevron_right),
                          onTap: () => _open(context, ref, notification),
                        ),
                      ),
                  ],
                ),
              ),
      ),
    );
  }
}
