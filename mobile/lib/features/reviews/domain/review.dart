class CustomerReview {
  CustomerReview.fromJson(Map<String, dynamic> json)
    : id = json['id'] as String,
      orderId = json['orderId'] as String,
      rating = json['rating'] as int,
      comment = json['comment'] as String?,
      status = json['status'] as String,
      moderationReason = json['moderationReason'] as String?,
      createdAt = DateTime.parse(json['createdAt'] as String),
      moderatedAt = json['moderatedAt'] == null
          ? null
          : DateTime.parse(json['moderatedAt'] as String);

  final String id;
  final String orderId;
  final int rating;
  final String? comment;
  final String status;
  final String? moderationReason;
  final DateTime createdAt;
  final DateTime? moderatedAt;
}

class OrderReviewStatus {
  OrderReviewStatus.fromJson(Map<String, dynamic> json)
    : orderId = json['orderId'] as String,
      eligible = json['eligible'] as bool,
      review = json['review'] == null
          ? null
          : CustomerReview.fromJson(json['review'] as Map<String, dynamic>);

  final String orderId;
  final bool eligible;
  final CustomerReview? review;
}

class PublicBusinessReview {
  PublicBusinessReview.fromJson(Map<String, dynamic> json)
    : rating = json['rating'] as int,
      comment = json['comment'] as String?,
      createdAt = DateTime.parse(json['createdAt'] as String);

  final int rating;
  final String? comment;
  final DateTime createdAt;
}

class BusinessReviewSummary {
  BusinessReviewSummary.fromJson(Map<String, dynamic> json)
    : averageRating = (json['averageRating'] as num?)?.toDouble(),
      reviewCount = json['reviewCount'] as int? ?? 0,
      reviews = [
        for (final review in json['reviews'] as List? ?? const [])
          PublicBusinessReview.fromJson(review as Map<String, dynamic>),
      ];

  final double? averageRating;
  final int reviewCount;
  final List<PublicBusinessReview> reviews;
}
