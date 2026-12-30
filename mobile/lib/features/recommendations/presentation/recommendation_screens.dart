import 'dart:typed_data';

import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';
import 'package:image_picker/image_picker.dart';
import 'package:material_ui/material_ui.dart';
import 'package:uuid/uuid.dart';

import '../../../core/network/api_error.dart';
import '../../../core/widgets/states.dart';
import '../../discovery/data/discovery_repository.dart';
import '../../merchant/data/photo_encoder.dart';
import '../data/recommendation_repository.dart';

class RecommendationFormScreen extends ConsumerStatefulWidget {
  const RecommendationFormScreen({super.key});

  @override
  ConsumerState<RecommendationFormScreen> createState() =>
      _RecommendationFormState();
}

class _RecommendationFormState extends ConsumerState<RecommendationFormScreen> {
  final _form = GlobalKey<FormState>();
  final _name = TextEditingController();
  final _description = TextEditingController();
  final _contactPhone = TextEditingController();
  final _submissionId = const Uuid().v4();
  String? _categoryId;
  String? _suburb;
  Uint8List? _photo;
  var _contactPermission = false;
  var _saving = false;
  String? _error;

  @override
  void dispose() {
    _name.dispose();
    _description.dispose();
    _contactPhone.dispose();
    super.dispose();
  }

  Future<void> _choosePhoto() async {
    try {
      final selected = await ImagePicker().pickImage(
        source: ImageSource.gallery,
        maxWidth: 1600,
        maxHeight: 1600,
        imageQuality: 80,
      );
      if (selected == null) return;
      final encoded = encodeBusinessPhoto(await selected.readAsBytes());
      if (mounted) setState(() => _photo = encoded);
    } on FormatException {
      if (mounted) context.showMessage(context.l10n.photoInvalid);
    } on Exception catch (error) {
      debugPrint(
        'Recommendation photo selection failed (${error.runtimeType}).',
      );
      if (mounted) context.showMessage(context.l10n.photoReadFailed);
    }
  }

  Future<bool> _confirmDuplicates(
    List<RecommendationDuplicate> duplicates,
  ) async {
    if (duplicates.isEmpty) return true;
    return await showDialog<bool>(
          context: context,
          builder: (context) => AlertDialog(
            title: Text(context.l10n.possibleBusinessMatches),
            content: Column(
              mainAxisSize: MainAxisSize.min,
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text(context.l10n.possibleBusinessMatchesBody),
                const SizedBox(height: 8),
                for (final match in duplicates)
                  Padding(
                    padding: const EdgeInsets.only(bottom: 4),
                    child: Text('${match.name} · ${match.suburb}'),
                  ),
              ],
            ),
            actions: [
              TextButton(
                onPressed: () => Navigator.pop(context, false),
                child: Text(context.l10n.cancel),
              ),
              FilledButton(
                onPressed: () => Navigator.pop(context, true),
                child: Text(context.l10n.continueAnyway),
              ),
            ],
          ),
        ) ??
        false;
  }

  Future<void> _submit({bool confirmedDuplicates = false}) async {
    if (!_form.currentState!.validate()) return;
    setState(() {
      _saving = true;
      _error = null;
    });
    try {
      final repo = ref.read(recommendationRepositoryProvider);
      var confirm = confirmedDuplicates;
      if (!confirm) {
        final matches = await repo.duplicates(_name.text.trim(), _suburb!);
        if (matches.isNotEmpty) {
          if (!await _confirmDuplicates(matches)) return;
          confirm = true;
        }
      }
      try {
        await repo.submit(
          name: _name.text.trim(),
          description: _description.text.trim(),
          categoryId: _categoryId!,
          suburb: _suburb!,
          contactPhone: _contactPhone.text.trim(),
          contactPermissionGranted: _contactPermission,
          confirmPotentialDuplicates: confirm,
          photo: _photo,
          submissionId: _submissionId,
        );
      } on ApiError catch (error) {
        if (error.code != 'POTENTIAL_DUPLICATE' || confirm) rethrow;
        final matches = await repo.duplicates(_name.text.trim(), _suburb!);
        if (!await _confirmDuplicates(matches)) return;
        await repo.submit(
          name: _name.text.trim(),
          description: _description.text.trim(),
          categoryId: _categoryId!,
          suburb: _suburb!,
          contactPhone: _contactPhone.text.trim(),
          contactPermissionGranted: _contactPermission,
          confirmPotentialDuplicates: true,
          photo: _photo,
          submissionId: _submissionId,
        );
      }
      if (mounted) context.pushReplacement('/recommendations/submitted');
    } on ApiError catch (error) {
      if (mounted) setState(() => _error = context.errorText(error));
    } on Exception catch (error) {
      debugPrint('Recommendation submission failed (${error.runtimeType}).');
      if (mounted) {
        setState(() => _error = context.l10n.recommendationSubmitFailed);
      }
    } finally {
      if (mounted) setState(() => _saving = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    final s = context.l10n;
    final categoriesState = ref.watch(categoriesProvider);
    final areasState = ref.watch(areasProvider);
    final categories = categoriesState.value ?? const [];
    final leafCategories = categories
        .where(
          (category) =>
              !categories.any((candidate) => candidate.parentId == category.id),
        )
        .toList();
    final areas = areasState.value ?? const [];

    return Scaffold(
      appBar: AppBar(title: Text(s.recommendBusiness)),
      body: Narrow(
        child: Form(
          key: _form,
          child: ListView(
            padding: const EdgeInsets.all(16),
            children: [
              Text(s.recommendationFormIntro),
              const SizedBox(height: 16),
              TextFormField(
                controller: _name,
                maxLength: 100,
                textCapitalization: TextCapitalization.words,
                decoration: InputDecoration(labelText: s.businessName),
                validator: (value) =>
                    (value ?? '').trim().isEmpty ? s.required : null,
              ),
              const SizedBox(height: 12),
              if (categoriesState.hasError)
                ErrorState(
                  error: categoriesState.error!,
                  onRetry: () => ref.invalidate(categoriesProvider),
                )
              else
                DropdownButtonFormField<String>(
                  initialValue: _categoryId,
                  decoration: InputDecoration(labelText: s.businessCategory),
                  items: [
                    for (final category in leafCategories)
                      DropdownMenuItem(
                        value: category.id,
                        child: Text(category.name),
                      ),
                  ],
                  onChanged: _saving
                      ? null
                      : (value) => setState(() => _categoryId = value),
                  validator: (value) => value == null ? s.required : null,
                ),
              if (categoriesState.isLoading)
                const Padding(
                  padding: EdgeInsets.all(12),
                  child: LinearProgressIndicator(),
                ),
              const SizedBox(height: 12),
              if (areasState.hasError)
                ErrorState(
                  error: areasState.error!,
                  onRetry: () => ref.invalidate(areasProvider),
                )
              else
                DropdownButtonFormField<String>(
                  initialValue: _suburb,
                  decoration: InputDecoration(labelText: s.generalBusinessArea),
                  items: [
                    for (final area in areas)
                      DropdownMenuItem(
                        value: area.name,
                        child: Text(area.name),
                      ),
                  ],
                  onChanged: _saving
                      ? null
                      : (value) => setState(() => _suburb = value),
                  validator: (value) => value == null ? s.required : null,
                ),
              if (areasState.isLoading)
                const Padding(
                  padding: EdgeInsets.all(12),
                  child: LinearProgressIndicator(),
                ),
              const SizedBox(height: 12),
              TextFormField(
                controller: _description,
                maxLength: 1000,
                maxLines: 3,
                decoration: InputDecoration(labelText: s.optionalDescription),
              ),
              const SizedBox(height: 12),
              TextFormField(
                controller: _contactPhone,
                maxLength: 20,
                keyboardType: TextInputType.phone,
                onChanged: (value) => setState(() {
                  if (value.trim().isEmpty) _contactPermission = false;
                }),
                decoration: InputDecoration(
                  labelText: s.optionalBusinessContact,
                  helperText: s.optionalBusinessContactHelp,
                ),
                validator: (value) {
                  if ((value ?? '').trim().isNotEmpty && !_contactPermission) {
                    return s.contactPermissionRequired;
                  }
                  return null;
                },
              ),
              if (_contactPhone.text.trim().isNotEmpty)
                CheckboxListTile(
                  contentPadding: EdgeInsets.zero,
                  value: _contactPermission,
                  onChanged: _saving
                      ? null
                      : (value) =>
                            setState(() => _contactPermission = value ?? false),
                  title: Text(s.contactPermissionLabel),
                  subtitle: Text(s.contactPermissionHelp),
                ),
              const SizedBox(height: 8),
              if (_photo != null)
                ClipRRect(
                  borderRadius: BorderRadius.circular(16),
                  child: Image.memory(_photo!, height: 180, fit: BoxFit.cover),
                ),
              OutlinedButton.icon(
                onPressed: _saving ? null : _choosePhoto,
                icon: const Icon(Icons.add_a_photo_outlined),
                label: Text(_photo == null ? s.addPhoto : s.changePhoto),
              ),
              if (_photo != null)
                TextButton(
                  onPressed: _saving
                      ? null
                      : () => setState(() => _photo = null),
                  child: Text(s.removePhoto),
                ),
              if (_error != null) Notice(text: _error!),
              const SizedBox(height: 12),
              FilledButton(
                onPressed: _saving ? null : _submit,
                child: _saving
                    ? const SizedBox.square(
                        dimension: 20,
                        child: CircularProgressIndicator(strokeWidth: 2),
                      )
                    : Text(s.submitRecommendation),
              ),
            ],
          ),
        ),
      ),
    );
  }
}

class RecommendationSubmittedScreen extends StatelessWidget {
  const RecommendationSubmittedScreen({super.key});

  @override
  Widget build(BuildContext context) {
    final s = context.l10n;
    return Scaffold(
      body: Narrow(
        child: Center(
          child: Padding(
            padding: const EdgeInsets.all(24),
            child: Column(
              mainAxisSize: MainAxisSize.min,
              children: [
                const Icon(Icons.volunteer_activism, size: 56),
                const SizedBox(height: 16),
                Text(
                  s.recommendationThanksTitle,
                  textAlign: TextAlign.center,
                  style: Theme.of(context).textTheme.headlineSmall,
                ),
                const SizedBox(height: 8),
                Text(s.recommendationThanksBody, textAlign: TextAlign.center),
                const SizedBox(height: 24),
                FilledButton(
                  onPressed: () => context.go('/'),
                  child: Text(s.backToHome),
                ),
              ],
            ),
          ),
        ),
      ),
    );
  }
}

class MyRecommendationsScreen extends ConsumerWidget {
  const MyRecommendationsScreen({super.key});

  String _status(BuildContext context, String status) => switch (status) {
    'SUBMITTED' => context.l10n.recommendationSubmitted,
    'UNDER_REVIEW' => context.l10n.recommendationUnderReview,
    'AWAITING_OWNER_CONFIRMATION' => context.l10n.awaitingBusinessConfirmation,
    'PUBLISHED' => context.l10n.recommendationPublished,
    'REJECTED' => context.l10n.recommendationRejected,
    _ => context.l10n.recommendationUnderReview,
  };

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final s = context.l10n;
    return Scaffold(
      appBar: AppBar(title: Text(s.myRecommendations)),
      body: ref
          .watch(myRecommendationsProvider)
          .when(
            loading: () => const Loading(),
            error: (error, _) => ErrorState(
              error: error,
              onRetry: () => ref.invalidate(myRecommendationsProvider),
            ),
            data: (items) => items.isEmpty
                ? MessageState(
                    icon: Icons.volunteer_activism_outlined,
                    title: s.noRecommendations,
                  )
                : Narrow(
                    child: ListView(
                      padding: const EdgeInsets.all(16),
                      children: [
                        for (final item in items)
                          Card(
                            child: ListTile(
                              leading: Icon(
                                item.hasPhoto
                                    ? Icons.photo_outlined
                                    : Icons.storefront_outlined,
                              ),
                              title: Text(item.name),
                              subtitle: Text(
                                '${item.suburb}\n${_status(context, item.status)}',
                              ),
                              isThreeLine: true,
                            ),
                          ),
                      ],
                    ),
                  ),
          ),
    );
  }
}

class ClaimRecommendationScreen extends ConsumerStatefulWidget {
  const ClaimRecommendationScreen({super.key});

  @override
  ConsumerState<ClaimRecommendationScreen> createState() =>
      _ClaimRecommendationState();
}

class _ClaimRecommendationState
    extends ConsumerState<ClaimRecommendationScreen> {
  final _form = GlobalKey<FormState>();
  final _code = TextEditingController();
  var _busy = false;
  String? _error;

  @override
  void dispose() {
    _code.dispose();
    super.dispose();
  }

  Future<void> _claim() async {
    if (!_form.currentState!.validate()) return;
    setState(() {
      _busy = true;
      _error = null;
    });
    try {
      final result = await ref
          .read(recommendationRepositoryProvider)
          .claim(_code.text);
      if (mounted) context.go('/my-businesses/${result.businessId}');
    } on ApiError catch (error) {
      if (mounted) setState(() => _error = context.errorText(error));
    } on Exception catch (error) {
      debugPrint('Recommendation claim failed (${error.runtimeType}).');
      if (mounted) setState(() => _error = context.l10n.claimBusinessFailed);
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    final s = context.l10n;
    return Scaffold(
      appBar: AppBar(title: Text(s.claimRecommendedBusiness)),
      body: Narrow(
        child: Form(
          key: _form,
          child: ListView(
            padding: const EdgeInsets.all(16),
            children: [
              Text(s.claimRecommendedBusinessHelp),
              const SizedBox(height: 16),
              TextFormField(
                controller: _code,
                maxLength: 64,
                decoration: InputDecoration(
                  labelText: s.businessInvitationCode,
                ),
                validator: (value) =>
                    (value ?? '').trim().isEmpty ? s.required : null,
              ),
              if (_error != null) Notice(text: _error!),
              FilledButton(
                onPressed: _busy ? null : _claim,
                child: _busy
                    ? const SizedBox.square(
                        dimension: 20,
                        child: CircularProgressIndicator(strokeWidth: 2),
                      )
                    : Text(s.confirmAndClaimBusiness),
              ),
            ],
          ),
        ),
      ),
    );
  }
}
