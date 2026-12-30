import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';
import 'package:image_picker/image_picker.dart';
import 'package:material_ui/material_ui.dart';

import '../../../core/network/api_error.dart';
import '../../../core/storage/token_store.dart';
import '../../../core/widgets/listing_photo.dart';
import '../../../core/widgets/states.dart';
import '../../auth/data/auth_repository.dart';
import '../../discovery/presentation/business_screen.dart';
import '../../profile/presentation/profile_screen.dart';
import '../data/merchant_repository.dart';
import 'business_form_screen.dart';
import 'hours_editor.dart';
import 'item_editor.dart';
import 'my_businesses_screen.dart';
import '../data/photo_encoder.dart';
import 'promotion_management.dart';
import 'merchant_analytics_section.dart';

final _photoHeadersProvider = FutureProvider.autoDispose((ref) async {
  final tokens = await ref.watch(tokenStoreProvider).read();
  return {if (tokens != null) 'Authorization': 'Bearer ${tokens.access}'};
});

/// Everything an owner can do with one listing.
class ManageBusinessScreen extends ConsumerStatefulWidget {
  const ManageBusinessScreen({super.key, required this.id});

  final String id;

  @override
  ConsumerState<ManageBusinessScreen> createState() => _ManageState();
}

class _ManageState extends ConsumerState<ManageBusinessScreen> {
  var _busy = false;

  MerchantRepository get _repository => ref.read(merchantRepositoryProvider);

  Future<void> _run(
    Future<void> Function() action, {
    String? done,
    String? failureMessage,
  }) async {
    setState(() => _busy = true);
    try {
      await action();
      ref.invalidate(managedBusinessProvider(widget.id));
      if (done != null && mounted) context.showMessage(done);
    } on ApiError catch (error) {
      if (mounted) {
        final fallback =
            error.code == 'INTERNAL_ERROR' || error.code == 'HTTP_ERROR'
            ? failureMessage ?? context.errorText(error)
            : context.errorText(error);
        context.showMessage(
          error.code == 'INVALID_IMAGE'
              ? context.l10n.photoInvalid
              : error.traceId == null ||
                    error.code != 'INTERNAL_ERROR' && error.code != 'HTTP_ERROR'
              ? fallback
              : '$fallback\n${context.l10n.errorReference(error.traceId!)}',
        );
      }
    } on Exception catch (error) {
      debugPrint('Business action failed (${error.runtimeType}).');
      if (mounted) {
        context.showMessage(failureMessage ?? context.l10n.errorTitle);
      }
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  Future<void> _addPhoto(ImageSource source) async {
    final uploadFailure = context.l10n.photoUploadFailed;
    try {
      final XFile? photo = await ImagePicker().pickImage(
        source: source,
        maxWidth: 1600,
        maxHeight: 1600,
        imageQuality: 80,
      );
      if (photo == null) return;
      final encoded = encodeBusinessPhoto(await photo.readAsBytes());
      await _run(
        () => _repository.addPhoto(widget.id, encoded, 'business.jpg'),
        failureMessage: uploadFailure,
      );
    } on FormatException {
      if (mounted) context.showMessage(context.l10n.photoInvalid);
    } on Exception catch (error) {
      debugPrint('Business photo selection failed (${error.runtimeType}).');
      if (mounted) context.showMessage(context.l10n.photoReadFailed);
      return;
    }
  }

  @override
  Widget build(BuildContext context) {
    final business = ref.watch(managedBusinessProvider(widget.id));
    return Scaffold(
      appBar: AppBar(
        title: Text(business.value?.name ?? context.l10n.myBusinesses),
        bottom: _busy
            ? const PreferredSize(
                preferredSize: Size.fromHeight(4),
                child: LinearProgressIndicator(),
              )
            : null,
      ),
      body: business.when(
        skipLoadingOnReload: true,
        loading: () => const Loading(),
        error: (error, _) => ErrorState(
          error: error,
          onRetry: () => ref.invalidate(managedBusinessProvider(widget.id)),
        ),
        data: (b) => AbsorbPointer(
          absorbing: _busy,
          child: ListView(
            padding: const EdgeInsets.all(16),
            children: [Narrow(child: _content(context, b))],
          ),
        ),
      ),
    );
  }

  Widget _content(BuildContext context, ManagedBusiness b) {
    final s = context.l10n;
    final me = ref.watch(sessionProvider).value;
    final isOwner = me != null && me.phone == b.json['ownerPhone'];
    final headers = ref.watch(_photoHeadersProvider).value;
    final canSubmit = b.status == 'DRAFT' || b.status == 'REJECTED';
    final missingLabels = {
      'name': s.missingName,
      'category': s.missingCategory,
      'phone': s.missingPhone,
      'location': s.missingLocation,
      'item': s.missingItem,
    };
    Widget heading(String text) => Padding(
      padding: const EdgeInsets.only(top: 24, bottom: 8),
      child: Text(
        text,
        style: Theme.of(context).textTheme.titleMedium
            ?.copyWith(fontWeight: FontWeight.w800),
      ),
    );

    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        Notice(
          icon: Icons.flag_circle_outlined,
          text: [statusText(context, b.status), ?b.statusReason].join('\n'),
        ),
        if (b.hasPendingChanges) Notice(text: s.changesPending),
        if (b.confirmationDue)
          Card(
            child: ListTile(
              title: Text(s.confirmDue),
              trailing: FilledButton(
                onPressed: () => _run(() => _repository.confirm(b.id)),
                child: Text(s.stillCorrect),
              ),
            ),
          ),
        OutlinedButton.icon(
          onPressed: () async {
            await Navigator.of(context).push(
              MaterialPageRoute<void>(
                builder: (_) => BusinessFormScreen(existing: b),
              ),
            );
            ref.invalidate(managedBusinessProvider(widget.id));
          },
          icon: const Icon(Icons.edit_outlined),
          label: Text(s.editDetails),
        ),
        heading(s.productsAndServices),
        for (final item in b.items)
          Card(
            child: ListTile(
              title: Text(item.name),
              subtitle: Text(
                [
                  priceText(context, item.price),
                  if (!item.available) s.unavailable,
                ].join(' · '),
              ),
              trailing: IconButton(
                tooltip: s.delete,
                icon: const Icon(Icons.delete_outline),
                onPressed: () =>
                    _run(() => _repository.removeItem(b.id, item.id)),
              ),
              onTap: () async {
                final edited = await showItemEditor(context, item);
                if (edited != null) {
                  await _run(
                    () => _repository.saveItem(b.id, edited, itemId: item.id),
                  );
                }
              },
            ),
          ),
        TextButton.icon(
          onPressed: () async {
            final added = await showItemEditor(context, null);
            if (added != null) {
              await _run(() => _repository.saveItem(b.id, added));
            }
          },
          icon: const Icon(Icons.add),
          label: Text(s.addItem),
        ),
        heading(s.photos),
        Wrap(
          spacing: 8,
          runSpacing: 8,
          children: [
            for (final photo in b.photos)
              SizedBox.square(
                dimension: 104,
                child: Stack(
                  fit: StackFit.expand,
                  children: [
                    ClipRRect(
                      borderRadius: BorderRadius.circular(14),
                      child: headers == null
                          ? const Loading()
                          : ListingPhoto(
                              photoId: photo.id,
                              name: b.name,
                              thumb: true,
                              headers: headers,
                            ),
                    ),
                    if (photo.pending)
                      Align(
                        alignment: Alignment.bottomCenter,
                        child: Chip(label: Text(s.underReview)),
                      ),
                    Align(
                      alignment: Alignment.topRight,
                      child: IconButton.filledTonal(
                        tooltip: s.delete,
                        icon: const Icon(Icons.close),
                        onPressed: () =>
                            _run(() => _repository.removePhoto(b.id, photo.id)),
                      ),
                    ),
                  ],
                ),
              ),
          ],
        ),
        Wrap(
          spacing: 8,
          children: [
            TextButton.icon(
              onPressed: () => _addPhoto(ImageSource.camera),
              icon: const Icon(Icons.photo_camera_outlined),
              label: Text(s.takePhoto),
            ),
            TextButton.icon(
              onPressed: () => _addPhoto(ImageSource.gallery),
              icon: const Icon(Icons.photo_library_outlined),
              label: Text(s.choosePhoto),
            ),
          ],
        ),
        heading(s.openingHours),
        for (final period in b.hours)
          Text(
            '${dayName(context, period.day)}: ${period.opens} – ${period.closes}',
          ),
        if (b.hours.isEmpty) Text(s.hoursNotGiven),
        TextButton.icon(
          onPressed: () async {
            final hours = await showHoursEditor(context, b.hours);
            if (hours != null) {
              await _run(() => _repository.setHours(b.id, hours));
            }
          },
          icon: const Icon(Icons.schedule),
          label: Text(s.editHours),
        ),
        MerchantAnalyticsSection(businessId: b.id),
        PromotionManagement(
          businessId: b.id,
          published: b.status == 'PUBLISHED',
        ),
        const SizedBox(height: 16),
        if (canSubmit && b.missing.isNotEmpty)
          Notice(
            icon: Icons.checklist,
            text: [
              s.checklistTitle,
              for (final m in b.missing) '• ${missingLabels[m] ?? m}',
            ].join('\n'),
          ),
        if (canSubmit && !isOwner) Notice(text: s.ownerMustSubmit),
        if (canSubmit && isOwner)
          FilledButton(
            onPressed: b.missing.isEmpty
                ? () => _run(
                    () => _repository.submit(b.id),
                    done: s.submitted,
                    failureMessage: s.submitFailed,
                  )
                : null,
            child: Text(s.submitForReview),
          ),
        const SizedBox(height: 8),
        TextButton.icon(
          onPressed: () async {
            if (await confirm(
              context,
              s.deleteListing,
              s.deleteListingWarning,
              s.delete,
            )) {
              try {
                await _repository.delete(b.id);
                if (context.mounted) context.pop();
              } on ApiError catch (error) {
                if (context.mounted) {
                  context.showMessage(context.errorText(error));
                }
              }
            }
          },
          icon: const Icon(Icons.delete_forever_outlined),
          label: Text(s.deleteListing),
        ),
      ],
    );
  }
}
