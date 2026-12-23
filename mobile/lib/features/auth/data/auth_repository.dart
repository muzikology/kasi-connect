import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:uuid/uuid.dart';

import '../../../core/network/api_client.dart';
import '../../../core/storage/local_store.dart';
import '../../../core/storage/token_store.dart';

class Me {
  Me.fromJson(Map<String, dynamic> json)
    : phone = json['phone'] as String,
      displayName = json['displayName'] as String?,
      roles = (json['roles'] as List).cast<String>(),
      marketingOptIn = json['marketingOptIn'] as bool,
      consentRequired = json['consentRequired'] as bool;

  final String phone;
  final String? displayName;
  final List<String> roles;
  final bool marketingOptIn;
  final bool consentRequired;

  bool get isAgent => roles.contains('AGENT');
}

class Legal {
  Legal.fromJson(Map<String, dynamic> json)
    : termsVersion = json['termsVersion'] as String,
      terms = json['terms'] as String,
      privacyVersion = json['privacyVersion'] as String,
      privacy = json['privacy'] as String;

  final String termsVersion;
  final String terms;
  final String privacyVersion;
  final String privacy;
}

class AuthRepository {
  AuthRepository(this._api, this._tokens, this._store);

  final ApiClient _api;
  final TokenStore _tokens;
  final LocalStore _store;

  Future<String> _deviceId() async {
    var id = _store.read('deviceId') as String?;
    if (id == null) {
      id = const Uuid().v4();
      await _store.write('deviceId', id);
    }
    return id;
  }

  Future<void> requestCode(String phone) async => _api.post(
    '/auth/otp/request',
    {'phone': phone, 'deviceId': await _deviceId()},
  );

  Future<void> verify(
    String phone,
    String code, {
    Legal? accepted,
    bool marketing = false,
  }) async {
    final data = await _api.post('/auth/otp/verify', {
      'phone': phone,
      'code': code,
      if (accepted != null)
        'acceptance': {
          'termsVersion': accepted.termsVersion,
          'privacyVersion': accepted.privacyVersion,
          'marketing': marketing,
        },
    });
    await _tokens.write(
      Tokens(data['accessToken'] as String, data['refreshToken'] as String),
    );
  }

  Future<Me?> me() async {
    if (await _tokens.read() == null) return null;
    return Me.fromJson(await _api.get('/me') as Map<String, dynamic>);
  }

  Future<void> signOut() async {
    final tokens = await _tokens.read();
    await _tokens.clear();
    await _store.remove(LocalStore.merchantDraft);
    if (tokens != null) {
      // Signing out locally must work without a connection.
      await _api
          .post('/auth/logout', {'refreshToken': tokens.refresh})
          .then((_) {}, onError: (_) {});
    }
  }

  Future<Legal> legal() async =>
      Legal.fromJson(await _api.get('/legal') as Map<String, dynamic>);

  Future<void> rename(String name) => _api.patch('/me', {'displayName': name});

  Future<void> setMarketing(bool granted) =>
      _api.put('/me/consents/marketing', {'granted': granted});

  Future<void> accept(Legal legal) => _api.post('/me/consents', {
    'termsVersion': legal.termsVersion,
    'privacyVersion': legal.privacyVersion,
  });

  Future<Object?> export() => _api.get('/me/export');

  Future<void> deleteAccount() async {
    await _api.delete('/me');
    await _tokens.clear();
    await _store.remove(LocalStore.merchantDraft);
  }
}

final authRepositoryProvider = Provider(
  (ref) => AuthRepository(
    ref.watch(apiProvider),
    ref.watch(tokenStoreProvider),
    ref.watch(localStoreProvider),
  ),
);

/// The signed-in person, or null.
final sessionProvider = FutureProvider<Me?>((ref) {
  ref.watch(sessionExpiryProvider);
  return ref.watch(authRepositoryProvider).me();
});

final legalProvider = FutureProvider(
  (ref) => ref.watch(authRepositoryProvider).legal(),
);
