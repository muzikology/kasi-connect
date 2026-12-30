class OrderItem {
  const OrderItem({
    required this.name,
    required this.quantity,
    required this.unitPrice,
    required this.currency,
  });

  OrderItem.fromJson(Map<String, dynamic> json)
    : name = json['name'] as String,
      quantity = json['quantity'] as int,
      unitPrice = (json['unitPrice'] as num).toDouble(),
      currency = json['currency'] as String;

  final String name;
  final int quantity;
  final double unitPrice;
  final String currency;
}

class OrderStatusEvent {
  const OrderStatusEvent({
    required this.fromStatus,
    required this.toStatus,
    required this.actorType,
    required this.reason,
    required this.createdAt,
  });

  OrderStatusEvent.fromJson(Map<String, dynamic> json)
    : fromStatus = json['fromStatus'] as String?,
      toStatus = json['toStatus'] as String,
      actorType = json['actorType'] as String,
      reason = json['reason'] as String?,
      createdAt = DateTime.parse(json['createdAt'] as String);

  final String? fromStatus;
  final String toStatus;
  final String actorType;
  final String? reason;
  final DateTime createdAt;
}

class OrderRecord {
  OrderRecord.fromJson(Map<String, dynamic> json)
    : id = json['id'] as String,
      businessId = json['businessId'] as String?,
      businessName = json['businessName'] as String,
      status = json['status'] as String,
      fulfillment = json['fulfillment'] as String,
      expiresAt = DateTime.parse(json['expiresAt'] as String),
      createdAt = DateTime.parse(json['createdAt'] as String),
      items = [
        for (final item in json['items'] as List)
          OrderItem.fromJson(item as Map<String, dynamic>),
      ],
      history = [
        for (final event in json['history'] as List)
          OrderStatusEvent.fromJson(event as Map<String, dynamic>),
      ],
      customerName = json['customerName'] as String?,
      customerPhone = json['customerPhone'] as String?;

  final String id;
  final String? businessId;
  final String businessName;
  final String status;
  final String fulfillment;
  final DateTime expiresAt;
  final DateTime createdAt;
  final List<OrderItem> items;
  final List<OrderStatusEvent> history;
  final String? customerName;
  final String? customerPhone;

  double get total =>
      items.fold(0, (sum, item) => sum + item.unitPrice * item.quantity);
}
