class EnquiryRecord {
  EnquiryRecord.fromJson(Map<String, dynamic> json)
    : id = json['id'] as String,
      businessId = json['businessId'] as String?,
      businessName = json['businessName'] as String,
      message = json['message'] as String,
      status = json['status'] as String,
      createdAt = DateTime.parse(json['createdAt'] as String),
      handledAt = json['handledAt'] == null
          ? null
          : DateTime.parse(json['handledAt'] as String),
      customerName = json['customerName'] as String?,
      customerPhone = json['customerPhone'] as String?;

  final String id;
  final String? businessId;
  final String businessName;
  final String message;
  final String status;
  final DateTime createdAt;
  final DateTime? handledAt;
  final String? customerName;
  final String? customerPhone;
}
