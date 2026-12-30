import 'dart:convert';
import 'dart:typed_data';

import 'package:dio/dio.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:http_parser/http_parser.dart';

import '../../../core/network/api_client.dart';

class BusinessRecommendation {
  BusinessRecommendation.fromJson(Map<String, dynamic> json)
    : id = json['id'] as String,
      name = json['name'] as String,
      categoryId = json['categoryId'] as String,
      suburb = json['suburb'] as String,
      status = json['status'] as String,
      hasPhoto = json['hasPhoto'] as bool,
      createdAt = DateTime.parse(json['createdAt'] as String);

  final String id;
  final String name;
  final String categoryId;
  final String suburb;
  final String status;
  final bool hasPhoto;
  final DateTime createdAt;
}

class RecommendationDuplicate {
  RecommendationDuplicate.fromJson(Map<String, dynamic> json)
    : businessId = json['businessId'] as String,
      name = json['name'] as String,
      suburb = json['suburb'] as String;

  final String businessId;
  final String name;
  final String suburb;
}

class RecommendationClaim {
  RecommendationClaim.fromJson(Map<String, dynamic> json)
    : businessId = json['businessId'] as String;

  final String businessId;
}

class RecommendationRepository {
  RecommendationRepository(this._api);

  final ApiClient _api;

  Future<List<RecommendationDuplicate>> duplicates(
    String name,
    String suburb,
  ) async => [
    for (final item in await _api.get(
      '/my/recommendations/duplicates',
      query: {'name': name, 'suburb': suburb},
    ) as List)
      RecommendationDuplicate.fromJson(item as Map<String, dynamic>),
  ];

  Future<BusinessRecommendation> submit({
    required String name,
    required String description,
    required String categoryId,
    required String suburb,
    required String contactPhone,
    required bool contactPermissionGranted,
    required bool confirmPotentialDuplicates,
    required Uint8List? photo,
    required String submissionId,
  }) async {
    final request = {
      'id': submissionId,
      'name': name,
      'description': description.isEmpty ? null : description,
      'categoryId': categoryId,
      'suburb': suburb,
      'contactPhone': contactPhone.isEmpty ? null : contactPhone,
      'contactPermissionGranted': contactPermissionGranted,
      'confirmPotentialDuplicates': confirmPotentialDuplicates,
    };
    final form = FormData.fromMap({
      'request': MultipartFile.fromString(
        jsonEncode(request),
        filename: 'recommendation.json',
        contentType: MediaType('application', 'json'),
      ),
      if (photo != null)
        'file': MultipartFile.fromBytes(
          photo,
          filename: 'recommendation.jpg',
          contentType: MediaType('image', 'jpeg'),
        ),
    });
    return BusinessRecommendation.fromJson(
      await _api.post('/my/recommendations', form) as Map<String, dynamic>,
    );
  }

  Future<List<BusinessRecommendation>> mine() async => [
    for (final item in await _api.get('/my/recommendations') as List)
      BusinessRecommendation.fromJson(item as Map<String, dynamic>),
  ];

  Future<RecommendationClaim> claim(String invitationCode) async =>
      RecommendationClaim.fromJson(
        await _api.post('/my/recommendations/claim', {
          'invitationCode': invitationCode.trim(),
        }) as Map<String, dynamic>,
      );
}

final recommendationRepositoryProvider = Provider(
  (ref) => RecommendationRepository(ref.watch(apiProvider)),
);

final myRecommendationsProvider = FutureProvider.autoDispose(
  (ref) => ref.watch(recommendationRepositoryProvider).mine(),
);
