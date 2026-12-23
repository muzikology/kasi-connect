import 'dart:convert';

import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:shared_preferences/shared_preferences.dart';

/// Public listings kept for offline viewing, and unfinished merchant forms.
class LocalStore {
  LocalStore(this._prefs);

  static const merchantDraft = 'merchant.draft';
  static const _maxCached = 60;
  static const _index = 'cache.index';

  final SharedPreferences _prefs;

  Object? read(String key) {
    final raw = _prefs.getString(key);
    return raw == null ? null : jsonDecode(raw);
  }

  Future<void> write(String key, Object value) =>
      _prefs.setString(key, jsonEncode(value));

  Future<void> remove(String key) => _prefs.remove(key);

  /// Like [write], but drops the oldest entries so low-storage phones are not filled.
  Future<void> cache(String key, Object value) async {
    final keys = [...?_prefs.getStringList(_index)]
      ..remove(key)
      ..add(key);
    while (keys.length > _maxCached) {
      await _prefs.remove(keys.removeAt(0));
    }
    await _prefs.setStringList(_index, keys);
    await write(key, value);
  }
}

final localStoreProvider = Provider<LocalStore>(
  (ref) => throw UnimplementedError('Overridden at start-up.'),
);
