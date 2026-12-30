import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';

import '../../../core/network/api_error.dart';
import '../../../core/widgets/states.dart';
import '../../discovery/domain/models.dart';
import '../data/merchant_repository.dart';

class PromotionManagement extends ConsumerStatefulWidget {
  const PromotionManagement({
    super.key,
    required this.businessId,
    required this.published,
  });

  final String businessId;
  final bool published;

  @override
  ConsumerState<PromotionManagement> createState() =>
      _PromotionManagementState();
}

class _PromotionManagementState extends ConsumerState<PromotionManagement> {
  bool _saving = false;

  Future<void> _edit([BusinessPromotion? promotion]) async {
    final draft = await showDialog<_PromotionDraft>(
      context: context,
      builder: (_) => _PromotionEditor(promotion: promotion),
    );
    if (draft == null || !mounted) return;
    await _save(draft, promotion);
  }

  Future<void> _save(
    _PromotionDraft draft,
    BusinessPromotion? promotion,
  ) async {
    setState(() => _saving = true);
    try {
      await ref
          .read(merchantRepositoryProvider)
          .savePromotion(
            widget.businessId,
            draft.title,
            draft.description,
            draft.endsAt,
            promotionId: promotion?.id,
          );
      ref.invalidate(businessPromotionsProvider(widget.businessId));
    } on ApiError catch (error) {
      if (mounted) context.showMessage(context.errorText(error));
    } on Exception catch (error) {
      debugPrint('Promotion save failed (${error.runtimeType}).');
      if (mounted) context.showMessage(context.l10n.errorTitle);
    } finally {
      if (mounted) setState(() => _saving = false);
    }
  }

  Future<void> _end(BusinessPromotion promotion) async {
    setState(() => _saving = true);
    try {
      await ref
          .read(merchantRepositoryProvider)
          .endPromotion(widget.businessId, promotion.id);
      ref.invalidate(businessPromotionsProvider(widget.businessId));
    } on ApiError catch (error) {
      if (mounted) context.showMessage(context.errorText(error));
    } on Exception catch (error) {
      debugPrint('Promotion end failed (${error.runtimeType}).');
      if (mounted) context.showMessage(context.l10n.errorTitle);
    } finally {
      if (mounted) setState(() => _saving = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    final promotions = ref.watch(businessPromotionsProvider(widget.businessId));
    final strings = context.l10n;
    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        Padding(
          padding: const EdgeInsets.only(top: 24, bottom: 8),
          child: Text(
            strings.managePromotions,
            style: Theme.of(context).textTheme.titleMedium
                ?.copyWith(fontWeight: FontWeight.w800),
          ),
        ),
        if (promotions.isLoading)
          const Padding(
            padding: EdgeInsets.all(12),
            child: Center(child: CircularProgressIndicator()),
          )
        else if (promotions.hasError)
          ErrorState(
            error: promotions.error!,
            onRetry: () =>
                ref.invalidate(businessPromotionsProvider(widget.businessId)),
          )
        else if (promotions.value!.isEmpty)
          Text(strings.noPromotions)
        else
          for (final promotion in promotions.value!)
            Card(
              child: ListTile(
                title: Text(promotion.title),
                subtitle: Text(
                  [
                    if (promotion.description != null) promotion.description!,
                    strings.promotionStatus(
                      promotion.active
                          ? strings.promotionActive
                          : promotion.endedAt != null
                          ? strings.promotionEnded
                          : promotion.endsAt.isBefore(DateTime.now())
                          ? strings.promotionExpired
                          : strings.promotionHidden,
                    ),
                    strings.promotionEndsOn(
                      MaterialLocalizations.of(context)
                          .formatMediumDate(promotion.endsAt.toLocal()),
                    ),
                  ].join('\n'),
                ),
                isThreeLine: true,
                trailing: promotion.active
                    ? PopupMenuButton<String>(
                        enabled: !_saving,
                        onSelected: (action) {
                          if (action == 'edit') _edit(promotion);
                          if (action == 'end') _end(promotion);
                        },
                        itemBuilder: (_) => [
                          PopupMenuItem(
                            value: 'edit',
                            child: Text(strings.editPromotion),
                          ),
                          PopupMenuItem(
                            value: 'end',
                            child: Text(strings.endPromotion),
                          ),
                        ],
                      )
                    : null,
              ),
            ),
        if (!widget.published) Text(strings.promotionPublishRequired),
        if (widget.published)
          Align(
            alignment: Alignment.centerLeft,
            child: TextButton.icon(
              onPressed:
                  _saving ||
                      promotions.isLoading ||
                      promotions.hasError ||
                      (promotions.value?.where((item) => item.active).length ??
                              0) >=
                          3
                  ? null
                  : () => _edit(),
              icon: const Icon(Icons.add),
              label: Text(strings.addPromotion),
            ),
          ),
        if (widget.published &&
            (promotions.value?.where((item) => item.active).length ?? 0) >= 3)
          Text(strings.promotionLimit),
      ],
    );
  }
}

class _PromotionDraft {
  const _PromotionDraft(this.title, this.description, this.endsAt);

  final String title;
  final String? description;
  final DateTime endsAt;
}

class _PromotionEditor extends StatefulWidget {
  const _PromotionEditor({this.promotion});

  final BusinessPromotion? promotion;

  @override
  State<_PromotionEditor> createState() => _PromotionEditorState();
}

class _PromotionEditorState extends State<_PromotionEditor> {
  final _formKey = GlobalKey<FormState>();
  late final TextEditingController _title = TextEditingController(
    text: widget.promotion?.title ?? '',
  );
  late final TextEditingController _description = TextEditingController(
    text: widget.promotion?.description ?? '',
  );
  late DateTime _endDate =
      widget.promotion?.endsAt.toLocal() ??
      DateTime.now().add(const Duration(days: 7));
  bool _choosingDate = false;

  @override
  void dispose() {
    _title.dispose();
    _description.dispose();
    super.dispose();
  }

  DateTime get _latestEnd {
    final now = DateTime.now();
    final start = widget.promotion?.startsAt;
    if (start == null) {
      return now.add(const Duration(days: 30, minutes: -5));
    }
    final maximum = start.add(const Duration(days: 30)).toLocal();
    return maximum.isBefore(now.add(const Duration(days: 30)))
        ? maximum
        : now.add(const Duration(days: 30));
  }

  Future<void> _chooseEndDate() async {
    final now = DateTime.now();
    setState(() => _choosingDate = true);
    try {
      final selected = await showDatePicker(
        context: context,
        initialDate: _endDate.isAfter(_latestEnd) ? _latestEnd : _endDate,
        firstDate: DateTime(now.year, now.month, now.day),
        lastDate: DateTime(_latestEnd.year, _latestEnd.month, _latestEnd.day),
      );
      if (selected == null || !mounted) return;
      final endOfDay = DateTime(
        selected.year,
        selected.month,
        selected.day,
        23,
        59,
      );
      setState(
        () => _endDate = endOfDay.isAfter(_latestEnd) ? _latestEnd : endOfDay,
      );
    } finally {
      if (mounted) setState(() => _choosingDate = false);
    }
  }

  void _submit() {
    if (!_formKey.currentState!.validate()) return;
    final now = DateTime.now();
    final endsAt = _endDate.isAfter(_latestEnd) ? _latestEnd : _endDate;
    if (!endsAt.isAfter(now)) {
      context.showMessage(context.l10n.invalidPromotionEnd);
      return;
    }
    Navigator.of(context).pop(
      _PromotionDraft(
        _title.text.trim(),
        _description.text.trim().isEmpty ? null : _description.text.trim(),
        endsAt,
      ),
    );
  }

  @override
  Widget build(BuildContext context) {
    final strings = context.l10n;
    final editing = widget.promotion != null;
    final startDate = DateTime.now();
    return AlertDialog(
      title: Text(editing ? strings.editPromotion : strings.addPromotion),
      content: Form(
        key: _formKey,
        child: SingleChildScrollView(
          child: Column(
            mainAxisSize: MainAxisSize.min,
            children: [
              TextFormField(
                controller: _title,
                maxLength: 120,
                decoration: InputDecoration(labelText: strings.promotionTitle),
                validator: (value) => value == null || value.trim().isEmpty
                    ? strings.promotionTitleRequired
                    : null,
              ),
              TextFormField(
                controller: _description,
                maxLength: 500,
                maxLines: 3,
                decoration: InputDecoration(
                  labelText: strings.promotionDescription,
                ),
              ),
              const SizedBox(height: 8),
              Align(
                alignment: Alignment.centerLeft,
                child: Text(
                  strings.promotionStartsOn(
                    MaterialLocalizations.of(context).formatMediumDate(
                      (widget.promotion?.startsAt.toLocal() ?? startDate),
                    ),
                  ),
                ),
              ),
              OutlinedButton.icon(
                onPressed: _choosingDate ? null : _chooseEndDate,
                icon: const Icon(Icons.calendar_today_outlined),
                label: Text(
                  strings.promotionEndsOn(
                    MaterialLocalizations.of(context)
                        .formatMediumDate(_endDate),
                  ),
                ),
              ),
              Text(strings.promotionDurationLimit),
            ],
          ),
        ),
      ),
      actions: [
        TextButton(
          onPressed: _choosingDate ? null : () => Navigator.pop(context),
          child: Text(strings.cancel),
        ),
        FilledButton(
          onPressed: _choosingDate ? null : _submit,
          child: Text(strings.save),
        ),
      ],
    );
  }
}
