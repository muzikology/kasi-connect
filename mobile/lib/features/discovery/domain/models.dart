import '../../reviews/domain/review.dart';

class Category {
  Category.fromJson(Map<String, dynamic> json)
    : id = json['id'] as String,
      parentId = json['parentId'] as String?,
      name = json['name'] as String,
      slug = json['slug'] as String;

  final String id;
  final String? parentId;
  final String name;
  final String slug;
}

class Area {
  Area.fromJson(Map<String, dynamic> json)
    : name = json['name'] as String,
      city = json['city'] as String,
      latitude = (json['latitude'] as num).toDouble(),
      longitude = (json['longitude'] as num).toDouble();

  final String name;
  final String city;
  final double latitude;
  final double longitude;
}

class LocationSearchResult {
  LocationSearchResult.fromJson(Map<String, dynamic> json)
    : displayName = json['displayName'] as String,
      latitude = (json['latitude'] as num).toDouble(),
      longitude = (json['longitude'] as num).toDouble();

  final String displayName;
  final double latitude;
  final double longitude;
}

class BusinessCardData {
  BusinessCardData.fromJson(Map<String, dynamic> json)
    : id = json['id'] as String,
      name = json['name'] as String,
      categories = json['categories'] as String? ?? '',
      suburb = json['suburb'] as String?,
      distanceMetres = (json['distanceMetres'] as num?)?.toDouble(),
      openNow = json['openNow'] as bool,
      offersDelivery = json['offersDelivery'] as bool,
      offersCollection = json['offersCollection'] as bool,
      phoneVerified = json['phoneVerified'] as bool,
      identityVerified = json['identityVerified'] as bool,
      photoId = json['photoId'] as String?,
      latitude = (json['latitude'] as num?)?.toDouble(),
      longitude = (json['longitude'] as num?)?.toDouble(),
      distanceApproximate = json['distanceApproximate'] as bool? ?? false,
      activePromotionTitle = json['activePromotionTitle'] as String?,
      activePromotionCount = json['activePromotionCount'] as int? ?? 0;

  final String id;
  final String name;
  final String categories;
  final String? suburb;
  final double? distanceMetres;
  final bool openNow;
  final bool offersDelivery;
  final bool offersCollection;
  final bool phoneVerified;
  final bool identityVerified;
  final String? photoId;
  final double? latitude;
  final double? longitude;
  final bool distanceApproximate;
  final String? activePromotionTitle;
  final int activePromotionCount;
}

class BusinessPromotion {
  BusinessPromotion.fromJson(Map<String, dynamic> json)
    : id = json['id'] as String,
      businessId = json['businessId'] as String,
      title = json['title'] as String,
      description = json['description'] as String?,
      startsAt = DateTime.parse(json['startsAt'] as String),
      endsAt = DateTime.parse(json['endsAt'] as String),
      endedAt = json['endedAt'] == null
          ? null
          : DateTime.parse(json['endedAt'] as String),
      active = json['active'] as bool;

  final String id;
  final String businessId;
  final String title;
  final String? description;
  final DateTime startsAt;
  final DateTime endsAt;
  final DateTime? endedAt;
  final bool active;
}

class CatalogueItem {
  CatalogueItem.fromJson(Map<String, dynamic> json)
    : id = json['id'] as String,
      type = json['type'] as String,
      name = json['name'] as String,
      description = json['description'] as String?,
      price = (json['price'] as num?)?.toDouble(),
      available = json['available'] as bool;

  final String id;
  final String type;
  final String name;
  final String? description;
  final double? price;
  final bool available;
}

class OpeningPeriod {
  const OpeningPeriod(this.day, this.opens, this.closes);

  OpeningPeriod.fromJson(Map<String, dynamic> json)
    : day = json['day'] as int,
      opens = (json['opens'] as String).substring(0, 5),
      closes = (json['closes'] as String).substring(0, 5);

  /// 1 is Monday.
  final int day;
  final String opens;
  final String closes;

  Map<String, dynamic> toJson() => {
    'day': day,
    'opens': opens,
    'closes': closes,
  };
}

class BusinessProfile {
  BusinessProfile.fromJson(Map<String, dynamic> json)
    : summary = BusinessCardData.fromJson(
        json['summary'] as Map<String, dynamic>,
      ),
      description = json['description'] as String?,
      phone = json['phone'] as String?,
      whatsapp = json['whatsapp'] as String?,
      landmark = json['landmark'] as String?,
      homeBased = json['homeBased'] as bool,
      items = [
        for (final i in json['items'] as List)
          CatalogueItem.fromJson(i as Map<String, dynamic>),
      ],
      hours = [
        for (final h in json['hours'] as List)
          OpeningPeriod.fromJson(h as Map<String, dynamic>),
      ],
      photoIds = (json['photoIds'] as List).cast<String>(),
      reviews = BusinessReviewSummary.fromJson(
        json['reviews'] as Map<String, dynamic>? ?? const {},
      ),
      promotions = [
        for (final p in json['promotions'] as List? ?? const [])
          BusinessPromotion.fromJson(p as Map<String, dynamic>),
      ];

  final BusinessCardData summary;
  final String? description;
  final String? phone;
  final String? whatsapp;
  final String? landmark;
  final bool homeBased;
  final List<CatalogueItem> items;
  final List<OpeningPeriod> hours;
  final List<String> photoIds;
  final BusinessReviewSummary reviews;
  final List<BusinessPromotion> promotions;
}
