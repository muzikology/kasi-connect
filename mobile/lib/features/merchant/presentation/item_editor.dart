import 'package:material_ui/material_ui.dart';
import 'package:uuid/uuid.dart';

import '../../../core/widgets/states.dart';
import '../../discovery/domain/models.dart';

/// Returns the item to save, or null if cancelled.
Future<Map<String, dynamic>?> showItemEditor(
  BuildContext context,
  CatalogueItem? item,
) => showModalBottomSheet<Map<String, dynamic>>(
  context: context,
  isScrollControlled: true,
  showDragHandle: true,
  builder: (_) => _ItemEditor(item: item),
);

class _ItemEditor extends StatefulWidget {
  const _ItemEditor({this.item});

  final CatalogueItem? item;

  @override
  State<_ItemEditor> createState() => _ItemEditorState();
}

class _ItemEditorState extends State<_ItemEditor> {
  final _form = GlobalKey<FormState>();
  late final _name = TextEditingController(text: widget.item?.name);
  late final _description = TextEditingController(
    text: widget.item?.description,
  );
  late final _price = TextEditingController(
    text: widget.item?.price?.toStringAsFixed(2),
  );
  late var _type = widget.item?.type ?? 'PRODUCT';
  late var _available = widget.item?.available ?? true;

  @override
  void dispose() {
    _name.dispose();
    _description.dispose();
    _price.dispose();
    super.dispose();
  }

  String get _priceText => _price.text.trim().replaceAll(',', '.');

  void _save() {
    if (!_form.currentState!.validate()) return;
    Navigator.pop(context, {
      // Chosen here so that a retry after a dropped connection does not duplicate.
      'id': widget.item?.id ?? const Uuid().v4(),
      'type': _type,
      'name': _name.text.trim(),
      'description': _description.text.trim(),
      'price': _priceText.isEmpty ? null : double.parse(_priceText),
      'available': _available,
    });
  }

  @override
  Widget build(BuildContext context) {
    final s = context.l10n;
    return Padding(
      padding: EdgeInsets.fromLTRB(
        16,
        0,
        16,
        MediaQuery.viewInsetsOf(context).bottom + 16,
      ),
      child: Form(
        key: _form,
        child: SingleChildScrollView(
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.stretch,
            spacing: 12,
            children: [
              Text(
                widget.item == null ? s.addItem : s.editItem,
                style: Theme.of(context).textTheme.titleLarge,
              ),
              SegmentedButton<String>(
                segments: [
                  ButtonSegment(value: 'PRODUCT', label: Text(s.product)),
                  ButtonSegment(value: 'SERVICE', label: Text(s.service)),
                ],
                selected: {_type},
                onSelectionChanged: (v) => setState(() => _type = v.first),
              ),
              TextFormField(
                key: const Key('itemName'),
                controller: _name,
                maxLength: 100,
                decoration: InputDecoration(labelText: s.itemName),
                validator: (v) => (v ?? '').trim().isEmpty ? s.required : null,
              ),
              TextFormField(
                controller: _description,
                maxLength: 500,
                decoration: InputDecoration(labelText: s.itemDescription),
              ),
              TextFormField(
                key: const Key('price'),
                controller: _price,
                keyboardType: const TextInputType.numberWithOptions(
                  decimal: true,
                ),
                decoration: InputDecoration(labelText: s.price),
                validator: (_) =>
                    _priceText.isEmpty ||
                        RegExp(r'^\d{1,7}(\.\d{1,2})?$').hasMatch(_priceText)
                    ? null
                    : s.invalidPrice,
              ),
              SwitchListTile(
                contentPadding: EdgeInsets.zero,
                title: Text(s.available),
                value: _available,
                onChanged: (v) => setState(() => _available = v),
              ),
              FilledButton(onPressed: _save, child: Text(s.save)),
            ],
          ),
        ),
      ),
    );
  }
}
