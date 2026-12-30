class OrderNotification {
  OrderNotification.fromJson(Map<String, dynamic> json)
    : id = json['id'] as String,
      type = json['type'] as String,
      orderId = json['orderId'] as String?,
      enquiryId = json['enquiryId'] as String?,
      recipientRole = json['recipientRole'] as String,
      createdAt = DateTime.parse(json['createdAt'] as String),
      readAt = json['readAt'] == null
          ? null
          : DateTime.parse(json['readAt'] as String);

  final String id;
  final String type;
  final String? orderId;
  final String? enquiryId;
  final String recipientRole;
  final DateTime createdAt;
  final DateTime? readAt;

  bool get isRead => readAt != null;
}

class NotificationInbox {
  NotificationInbox.fromJson(Map<String, dynamic> json)
    : notifications = [
        for (final item in json['notifications'] as List)
          OrderNotification.fromJson(item as Map<String, dynamic>),
      ],
      unreadCount = json['unreadCount'] as int;

  final List<OrderNotification> notifications;
  final int unreadCount;
}
