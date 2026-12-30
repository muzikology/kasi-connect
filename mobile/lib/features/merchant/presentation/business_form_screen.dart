import 'package:flutter_map/flutter_map.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';
import 'package:latlong2/latlong.dart';
import 'package:material_ui/material_ui.dart';
import 'package:uuid/uuid.dart';

import '../../../core/location/place.dart';
import '../../../core/network/api_error.dart';
import '../../../core/storage/local_store.dart';
import '../../../core/theme/app_theme.dart';
import '../../../core/widgets/states.dart';
import '../../auth/data/auth_repository.dart';
import '../../discovery/data/discovery_repository.dart';
import '../../discovery/domain/models.dart';
import '../../map/presentation/map_screen.dart';
import '../data/merchant_repository.dart';

/// Two short steps to create or edit a listing. A new listing is kept on the phone until saved.
class BusinessFormScreen extends ConsumerStatefulWidget {
  const BusinessFormScreen({super.key, this.existing});

  final ManagedBusiness? existing;

  @override
  ConsumerState<BusinessFormScreen> createState() => _BusinessFormScreenState();
}

class _BusinessFormScreenState extends ConsumerState<BusinessFormScreen> {
  static const _draftKey = LocalStore.merchantDraft;

  final _form = GlobalKey<FormState>();
  late final Map<String, dynamic> _values = _initialValues();
  var _step = 0;
  var _saving = false;
  var _searchingLocation = false;
  var _streetAddressRevision = 0;
  List<LocationSearchResult> _locationMatches = const [];
  String? _locationSearchError;
  String? _error;

  bool get _isNew => widget.existing == null;

  Map<String, dynamic> _initialValues() {
    final existing = widget.existing?.json;
    if (existing == null) {
      final saved = ref.read(localStoreProvider).read(_draftKey);
      if (saved is Map<String, dynamic>) return saved;
      return {
        'id': const Uuid().v4(),
        'categoryIds': <dynamic>[],
        'offersCollection': true,
        'offersDelivery': false,
        'homeBased': false,
        'phone': ref.read(sessionProvider).value?.phone,
      };
    }
    final location = existing['location'] as Map<String, dynamic>?;
    return {
      'name': existing['pendingName'] ?? existing['name'],
      'description': existing['description'],
      'phone': existing['phone'],
      'whatsapp': existing['whatsapp'],
      'categoryIds': [
        ...(existing['pendingCategoryIds'] as List).isNotEmpty
            ? existing['pendingCategoryIds'] as List
            : existing['categoryIds'] as List,
      ],
      'offersDelivery': existing['offersDelivery'],
      'offersCollection': existing['offersCollection'],
      'homeBased': existing['homeBased'],
      ...?location,
    };
  }

  void _set(String key, Object? value) {
    _values[key] = value;
    if (_isNew) ref.read(localStoreProvider).write(_draftKey, _values);
  }

  Widget _text(
    String key,
    String label, {
    int? maxLength,
    int maxLines = 1,
    TextInputType? keyboard,
    bool required = false,
    String? help,
  }) => Padding(
    padding: const EdgeInsets.only(bottom: 12),
    child: TextFormField(
      key: Key(key == 'streetAddress' ? '$key-$_streetAddressRevision' : key),
      initialValue: _values[key] as String?,
      maxLength: maxLength,
      maxLines: maxLines,
      keyboardType: keyboard,
      decoration: InputDecoration(labelText: label, helperText: help),
      onChanged: (value) => _set(key, value),
      validator: required
          ? (v) => (v ?? '').trim().isEmpty ? context.l10n.required : null
          : null,
    ),
  );

  Widget _switch(String key, String title, {String? help}) => SwitchListTile(
    contentPadding: EdgeInsets.zero,
    title: Text(title),
    subtitle: help == null ? null : Text(help),
    value: _values[key] as bool? ?? false,
    onChanged: (value) => setState(() => _set(key, value)),
  );

  Future<void> _useDevice() async {
    final position = await ref.read(locationServiceProvider).current();
    if (!mounted) return;
    if (position == null) {
      context.showMessage(context.l10n.locationUnavailable);
      return;
    }
    setState(() {
      _set('latitude', position.latitude);
      _set('longitude', position.longitude);
    });
  }

  Future<void> _searchLocation() async {
    final query = (_values['streetAddress'] as String? ?? '').trim();
    if (query.length < 3) {
      setState(() {
        _locationMatches = const [];
        _locationSearchError = context.l10n.locationSearchTooShort;
      });
      return;
    }

    setState(() {
      _searchingLocation = true;
      _locationSearchError = null;
      _locationMatches = const [];
    });
    try {
      final matches = await ref
          .read(discoveryRepositoryProvider)
          .searchLocations(query);
      if (!mounted) return;
      setState(() {
        _locationMatches = matches;
        if (matches.isEmpty) {
          _locationSearchError = context.l10n.locationSearchNoResults;
        }
      });
    } on Exception catch (error) {
      if (mounted) {
        setState(() => _locationSearchError = context.errorText(error));
      }
    } finally {
      if (mounted) setState(() => _searchingLocation = false);
    }
  }

  void _selectLocation(LocationSearchResult result) {
    setState(() {
      _set('latitude', result.latitude);
      _set('longitude', result.longitude);
      _set('streetAddress', result.displayName);
      _streetAddressRevision++;
      _locationMatches = const [];
      _locationSearchError = null;
    });
  }

  Future<void> _save() async {
    if (!_form.currentState!.validate()) return;
    setState(() {
      _saving = true;
      _error = null;
    });
    final values = _values;
    final request = {
      for (final key in const [
        'id',
        'name',
        'description',
        'phone',
        'whatsapp',
        'categoryIds',
        'offersDelivery',
        'offersCollection',
        'homeBased',
      ])
        key: values[key],
      'location': {
        for (final key in const [
          'latitude',
          'longitude',
          'suburb',
          'landmark',
          'streetAddress',
        ])
          key: values[key],
      },
    };
    try {
      final repository = ref.read(merchantRepositoryProvider);
      if (_isNew) {
        final ownerPhone = (values['ownerPhone'] as String?)?.trim();
        final created = await repository.create(
          request,
          ownerPhone: ownerPhone == null || ownerPhone.isEmpty
              ? null
              : ownerPhone,
        );
        await ref.read(localStoreProvider).remove(_draftKey);
        if (mounted) context.pushReplacement('/my-businesses/${created.id}');
      } else {
        await repository.update(widget.existing!.id, request);
        if (mounted) context.pop();
      }
    } on ApiError catch (error) {
      if (mounted) {
        setState(() {
          _saving = false;
          final fallback =
              error.code == 'INTERNAL_ERROR' || error.code == 'HTTP_ERROR'
              ? context.l10n.businessSaveFailed
              : context.errorText(error);
          _error = error.traceId == null
              ? fallback
              : '$fallback\n${context.l10n.errorReference(error.traceId!)}';
        });
      }
    } on Exception catch (error) {
      debugPrint('Business save failed (${error.runtimeType}).');
      if (mounted) {
        setState(() {
          _saving = false;
          _error = context.l10n.businessSaveFailed;
        });
      }
    }
  }

  List<Widget> _businessStep() {
    final s = context.l10n;
    final categories = ref.watch(categoriesProvider);
    final chosen = (_values['categoryIds'] as List).cast<String>();
    return [
      if (_isNew && (ref.watch(sessionProvider).value?.isAgent ?? false))
        _text(
          'ownerPhone',
          s.ownerPhone,
          keyboard: TextInputType.phone,
          help: s.ownerPhoneHelp,
        ),
      _text('name', s.businessName, maxLength: 100, required: true),
      Text(s.chooseCategories),
      const SizedBox(height: 4),
      ...categories.when(
        loading: () => const [Loading()],
        error: (error, _) => [
          ErrorState(
            error: error,
            onRetry: () => ref.invalidate(categoriesProvider),
          ),
        ],
        data: (all) => [
          for (final parent in all.where(
            (category) => category.parentId == null,
          ))
            if (all.any((category) => category.parentId == parent.id)) ...[
              Padding(
                padding: const EdgeInsets.only(top: 12, bottom: 4),
                child: Text(
                  parent.name,
                  style: Theme.of(context).textTheme.titleSmall
                      ?.copyWith(fontWeight: FontWeight.w800),
                ),
              ),
              Wrap(
                spacing: 8,
                runSpacing: 4,
                children: [
                  for (final category in all.where(
                    (category) => category.parentId == parent.id,
                  ))
                    FilterChip(
                      label: Text(category.name),
                      selected: chosen.contains(category.id),
                      onSelected: (selected) {
                        if (selected && chosen.length >= 5) return;
                        setState(
                          () => _set(
                            'categoryIds',
                            selected
                                ? [...chosen, category.id]
                                : chosen
                                      .where((id) => id != category.id)
                                      .toList(),
                          ),
                        );
                      },
                    ),
                ],
              ),
            ],
        ],
      ),
      const SizedBox(height: 16),
      _text('description', s.description, maxLength: 1000, maxLines: 3),
      _text('phone', s.contactNumber, keyboard: TextInputType.phone),
      _text('whatsapp', s.whatsappNumber, keyboard: TextInputType.phone),
    ];
  }

  List<Widget> _locationStep() {
    final s = context.l10n;
    final areas = ref.watch(areasProvider).value ?? const [];
    final latitude = (_values['latitude'] as num?)?.toDouble();
    final longitude = (_values['longitude'] as num?)?.toDouble();
    final pin = latitude == null || longitude == null
        ? null
        : LatLng(latitude, longitude);
    final suburb = _values['suburb'] as String?;
    final area = areas.where((a) => a.name == suburb).firstOrNull;

    return [
      DropdownButtonFormField<String>(
        key: ValueKey('area-${areas.length}'),
        initialValue: area?.name,
        decoration: InputDecoration(labelText: s.area),
        items: [
          for (final a in areas)
            DropdownMenuItem(value: a.name, child: Text(a.name)),
        ],
        onChanged: (value) => setState(() => _set('suburb', value)),
      ),
      const SizedBox(height: 12),
      _text('landmark', s.landmark, maxLength: 200),
      _text('streetAddress', s.streetAddress, maxLength: 200),
      OutlinedButton.icon(
        onPressed: _searchingLocation ? null : _searchLocation,
        icon: _searchingLocation
            ? const SizedBox.square(
                dimension: 18,
                child: CircularProgressIndicator(strokeWidth: 2),
              )
            : const Icon(Icons.search),
        label: Text(s.searchAddress),
      ),
      Text(
        s.locationSearchPrivacy,
        style: Theme.of(context).textTheme.bodySmall,
      ),
      if (_locationSearchError != null)
        Padding(
          padding: const EdgeInsets.only(top: 8),
          child: Notice(text: _locationSearchError!),
        ),
      if (_locationMatches.isNotEmpty)
        Card(
          child: Column(
            children: [
              for (final result in _locationMatches)
                ListTile(
                  leading: const Icon(Icons.place_outlined),
                  title: Text(result.displayName),
                  onTap: () => _selectLocation(result),
                ),
              const Padding(
                padding: EdgeInsets.fromLTRB(16, 0, 16, 12),
                child: Text('Search results © OpenStreetMap contributors'),
              ),
            ],
          ),
        ),
      _switch('homeBased', s.homeBased, help: s.homeBasedHelp),
      Text(s.pinTitle, style: Theme.of(context).textTheme.titleMedium),
      Text(pin == null ? s.pinHelp : s.pinSet),
      const SizedBox(height: 8),
      SizedBox(
        height: 260,
        child: ClipRRect(
          borderRadius: BorderRadius.circular(16),
          child: FlutterMap(
            key: ValueKey('${area?.name}-$latitude-$longitude'),
            options: MapOptions(
              initialCenter:
                  pin ??
                  (area == null
                      ? const LatLng(-26.15, 28.05)
                      : LatLng(area.latitude, area.longitude)),
              initialZoom: pin == null && area == null ? 10 : 15,
              onTap: (_, point) => setState(() {
                _set('latitude', point.latitude);
                _set('longitude', point.longitude);
              }),
            ),
            children: [
              mapTiles(),
              if (pin != null)
                MarkerLayer(
                  markers: [
                    Marker(
                      point: pin,
                      width: 44,
                      height: 44,
                      alignment: Alignment.topCenter,
                      child: const Icon(
                        Icons.location_on,
                        size: 44,
                        color: AppTheme.forestGreen,
                      ),
                    ),
                  ],
                ),
              mapAttribution(),
            ],
          ),
        ),
      ),
      Wrap(
        spacing: 8,
        children: [
          TextButton.icon(
            onPressed: _useDevice,
            icon: const Icon(Icons.my_location),
            label: Text(s.useMyLocation),
          ),
          if (pin != null)
            TextButton(
              onPressed: () => setState(() {
                _set('latitude', null);
                _set('longitude', null);
              }),
              child: Text(s.removePin),
            ),
        ],
      ),
      _switch('offersCollection', s.offersCollection),
      _switch('offersDelivery', s.offersDelivery),
    ];
  }

  @override
  Widget build(BuildContext context) {
    final s = context.l10n;
    return Scaffold(
      appBar: AppBar(
        title: Text(
          '${_step + 1}/2 · ${_step == 0 ? s.stepBusiness : s.stepLocation}',
        ),
      ),
      body: Narrow(
        child: Form(
          key: _form,
          child: SingleChildScrollView(
            padding: const EdgeInsets.all(16),
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.stretch,
              children: [
                LinearProgressIndicator(value: (_step + 1) / 2),
                const SizedBox(height: 16),
                ...(_step == 0 ? _businessStep() : _locationStep()),
                const SizedBox(height: 16),
                if (_error != null) Notice(text: _error!),
                FilledButton(
                  onPressed: _saving
                      ? null
                      : () {
                          if (_step == 0) {
                            if (_form.currentState!.validate()) {
                              setState(() => _step = 1);
                            }
                          } else {
                            _save();
                          }
                        },
                  child: Text(
                    _step == 0 ? s.next : (_isNew ? s.saveDraft : s.save),
                  ),
                ),
                if (_step == 1)
                  TextButton(
                    onPressed: () => setState(() => _step = 0),
                    child: Text(s.back),
                  ),
              ],
            ),
          ),
        ),
      ),
    );
  }
}
