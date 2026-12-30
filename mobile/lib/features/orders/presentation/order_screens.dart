import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';
import 'package:material_ui/material_ui.dart';

import '../../../core/network/api_error.dart';
import '../../../core/widgets/states.dart';
import '../../../l10n/app_localizations.dart';
import '../../discovery/data/discovery_repository.dart';
import '../../discovery/domain/models.dart';
import '../../reviews/data/review_repository.dart';
import '../../reviews/domain/review.dart';
import '../data/order_repository.dart';
import '../domain/order.dart';

class OrderComposeScreen extends ConsumerStatefulWidget {
  const OrderComposeScreen({super.key, required this.businessId});

  final String businessId;

  @override
  ConsumerState<OrderComposeScreen> createState() => _OrderComposeScreenState();
}

class _OrderComposeScreenState extends ConsumerState<OrderComposeScreen> {
  final Map<String, int> _quantities = {};
  var _busy = false;
  String? _fulfillment;
  String? _error;

  Future<void> _submit(String fulfillment) async {
    final selected = Map<String, int>.fromEntries(
      _quantities.entries.where((entry) => entry.value > 0),
    );
    if (selected.isEmpty) return;

    setState(() {
      _busy = true;
      _error = null;
    });
    try {
      await ref
          .read(orderRepositoryProvider)
          .create(widget.businessId, fulfillment, selected);
      ref.invalidate(myOrdersProvider);
      if (mounted) context.go('/my-orders');
    } on ApiError catch (error) {
      if (mounted) setState(() => _error = context.errorText(error));
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    final profile = ref.watch(profileProvider(widget.businessId));
    return profile.when(
      loading: () => Scaffold(
        appBar: AppBar(title: Text(context.l10n.requestOrder)),
        body: const Loading(),
      ),
      error: (error, _) => Scaffold(
        appBar: AppBar(title: Text(context.l10n.requestOrder)),
        body: ErrorState(
          error: error,
          onRetry: () => ref.invalidate(profileProvider(widget.businessId)),
        ),
      ),
      data: (fetched) {
        final business = fetched.value;
        final selectable = business.items
            .where((item) => item.available && item.price != null)
            .toList();
        final fulfillment =
            _fulfillment ??
            (business.summary.offersCollection ? 'COLLECTION' : 'DELIVERY');
        final canDeliver = business.summary.offersDelivery;
        final canCollect = business.summary.offersCollection;

        return Scaffold(
          appBar: AppBar(title: Text(context.l10n.requestOrder)),
          body: Narrow(
            child: ListView(
              padding: const EdgeInsets.all(16),
              children: [
                Text(
                  business.summary.name,
                  style: Theme.of(context).textTheme.titleLarge,
                ),
                const SizedBox(height: 8),
                if (!business.summary.openNow)
                  MessageState(
                    icon: Icons.schedule,
                    title: context.l10n.businessClosedOrders,
                  )
                else ...[
                  Text(context.l10n.selectOrderItems),
                  const SizedBox(height: 8),
                  if (selectable.isEmpty)
                    MessageState(
                      icon: Icons.shopping_bag_outlined,
                      title: context.l10n.noPricedItems,
                    ),
                  for (final item in selectable)
                    _OrderItemPicker(
                      item: item,
                      quantity: _quantities[item.id] ?? 0,
                      onChanged: (quantity) => setState(() {
                        _quantities[item.id] = quantity;
                      }),
                    ),
                  if (canDeliver || canCollect) ...[
                    const SizedBox(height: 16),
                    Text(
                      context.l10n.fulfillmentMethod,
                      style: Theme.of(context).textTheme.titleMedium,
                    ),
                    RadioGroup<String>(
                      groupValue: fulfillment,
                      onChanged: (value) => setState(() {
                        _fulfillment = value;
                      }),
                      child: Column(
                        children: [
                          if (canCollect)
                            RadioListTile<String>(
                              value: 'COLLECTION',
                              title: Text(context.l10n.collection),
                            ),
                          if (canDeliver)
                            RadioListTile<String>(
                              value: 'DELIVERY',
                              title: Text(context.l10n.delivery),
                            ),
                        ],
                      ),
                    ),
                  ],
                  Card(
                    color: Theme.of(context).colorScheme.secondaryContainer,
                    child: Padding(
                      padding: const EdgeInsets.all(16),
                      child: Text(context.l10n.deliveryDetailsOffline),
                    ),
                  ),
                  if (_error != null) ...[
                    const SizedBox(height: 12),
                    Notice(text: _error!),
                  ],
                  const SizedBox(height: 12),
                  FilledButton.icon(
                    onPressed:
                        _busy ||
                            !business.summary.openNow ||
                            selectable.isEmpty ||
                            _quantities.values.every(
                              (quantity) => quantity == 0,
                            ) ||
                            (!canDeliver && !canCollect)
                        ? null
                        : () => _submit(fulfillment),
                    icon: _busy
                        ? const SizedBox(
                            width: 18,
                            height: 18,
                            child: CircularProgressIndicator(strokeWidth: 2),
                          )
                        : const Icon(Icons.send),
                    label: Text(context.l10n.sendOrderRequest),
                  ),
                ],
              ],
            ),
          ),
        );
      },
    );
  }
}

class _OrderItemPicker extends StatelessWidget {
  const _OrderItemPicker({
    required this.item,
    required this.quantity,
    required this.onChanged,
  });

  final CatalogueItem item;
  final int quantity;
  final ValueChanged<int> onChanged;

  @override
  Widget build(BuildContext context) => Card(
    child: ListTile(
      title: Text(item.name),
      subtitle: Text('R ${item.price!.toStringAsFixed(2)}'),
      trailing: Row(
        mainAxisSize: MainAxisSize.min,
        children: [
          IconButton(
            tooltip: context.l10n.decreaseQuantity,
            onPressed: quantity == 0 ? null : () => onChanged(quantity - 1),
            icon: const Icon(Icons.remove_circle_outline),
          ),
          SizedBox(
            width: 28,
            child: Text('$quantity', textAlign: TextAlign.center),
          ),
          IconButton(
            tooltip: context.l10n.increaseQuantity,
            onPressed: quantity >= 99 ? null : () => onChanged(quantity + 1),
            icon: const Icon(Icons.add_circle_outline),
          ),
        ],
      ),
    ),
  );
}

class OrdersScreen extends ConsumerWidget {
  const OrdersScreen({super.key, required this.merchantView});

  final bool merchantView;

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final orders = ref.watch(
      merchantView ? businessOrdersProvider : myOrdersProvider,
    );
    final strings = context.l10n;
    return Scaffold(
      appBar: AppBar(
        title: Text(merchantView ? strings.businessOrders : strings.myOrders),
      ),
      body: orders.when(
        loading: () => const Loading(),
        error: (error, _) => ErrorState(
          error: error,
          onRetry: () => ref.invalidate(
            merchantView ? businessOrdersProvider : myOrdersProvider,
          ),
        ),
        data: (items) => items.isEmpty
            ? MessageState(
                icon: Icons.receipt_long_outlined,
                title: merchantView
                    ? strings.noBusinessOrders
                    : strings.noOrders,
              )
            : Narrow(
                child: ListView.builder(
                  padding: const EdgeInsets.all(16),
                  itemCount: items.length,
                  itemBuilder: (context, index) {
                    final order = items[index];
                    return Card(
                      child: ListTile(
                        leading: const CircleAvatar(
                          child: Icon(Icons.receipt_long),
                        ),
                        title: Text(
                          merchantView
                              ? order.customerName ??
                                    order.customerPhone ??
                                    strings.customer
                              : order.businessName,
                        ),
                        subtitle: Text(
                          '${statusLabel(strings, order.status)} · '
                          '${order.items.length} ${strings.orderItems}',
                        ),
                        trailing: const Icon(Icons.chevron_right),
                        onTap: () => context.push(
                          merchantView
                              ? '/business-orders/${order.id}'
                              : '/my-orders/${order.id}',
                        ),
                      ),
                    );
                  },
                ),
              ),
      ),
    );
  }
}

class OrderDetailsScreen extends ConsumerWidget {
  const OrderDetailsScreen({
    super.key,
    required this.id,
    required this.merchantView,
  });

  final String id;
  final bool merchantView;

  Future<String?> _reason(BuildContext context) async {
    final controller = TextEditingController();
    final result = await showDialog<String>(
      context: context,
      builder: (context) => AlertDialog(
        title: Text(context.l10n.cancellationReason),
        content: TextField(
          controller: controller,
          maxLength: 500,
          decoration: InputDecoration(
            hintText: context.l10n.cancellationReasonHint,
          ),
        ),
        actions: [
          TextButton(
            onPressed: () => Navigator.pop(context),
            child: Text(context.l10n.back),
          ),
          FilledButton(
            onPressed: () => Navigator.pop(context, controller.text.trim()),
            child: Text(context.l10n.cancelOrder),
          ),
        ],
      ),
    );
    controller.dispose();
    return result;
  }

  Future<void> _act(
    BuildContext context,
    WidgetRef ref,
    String action, {
    bool reasonRequired = false,
  }) async {
    String? reason;
    if (reasonRequired) {
      reason = await _reason(context);
      if (reason == null || reason.isEmpty || !context.mounted) return;
    }
    try {
      await ref.read(orderRepositoryProvider).act(id, action, reason: reason);
      ref.invalidate(myOrdersProvider);
      ref.invalidate(businessOrdersProvider);
      ref.invalidate(myOrderProvider(id));
      ref.invalidate(businessOrderProvider(id));
    } on ApiError catch (error) {
      if (context.mounted) context.showMessage(context.errorText(error));
    }
  }

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final order = ref.watch(
      merchantView ? businessOrderProvider(id) : myOrderProvider(id),
    );
    return Scaffold(
      appBar: AppBar(title: Text(context.l10n.orderDetails)),
      body: order.when(
        loading: () => const Loading(),
        error: (error, _) => ErrorState(
          error: error,
          onRetry: () => ref.invalidate(
            merchantView ? businessOrderProvider(id) : myOrderProvider(id),
          ),
        ),
        data: (value) => _OrderDetailBody(
          order: value,
          merchantView: merchantView,
          onAction: (action, {reasonRequired = false}) =>
              _act(context, ref, action, reasonRequired: reasonRequired),
        ),
      ),
    );
  }
}

class _OrderDetailBody extends ConsumerWidget {
  const _OrderDetailBody({
    required this.order,
    required this.merchantView,
    required this.onAction,
  });

  final OrderRecord order;
  final bool merchantView;
  final Future<void> Function(String action, {bool reasonRequired}) onAction;

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final strings = context.l10n;
    final theme = Theme.of(context);
    final actions = <Widget>[];
    if (merchantView && order.status == 'SUBMITTED') {
      actions.add(
        FilledButton(
          onPressed: () => onAction('ACCEPT'),
          child: Text(strings.acceptOrder),
        ),
      );
      actions.add(
        OutlinedButton(
          onPressed: () => onAction('REJECT'),
          child: Text(strings.rejectOrder),
        ),
      );
    }
    if (merchantView && order.status == 'ACCEPTED') {
      actions.add(
        FilledButton(
          onPressed: () => onAction('READY'),
          child: Text(strings.markReady),
        ),
      );
      actions.add(
        OutlinedButton(
          onPressed: () => onAction('CANCEL', reasonRequired: true),
          child: Text(strings.cancelOrder),
        ),
      );
    }
    if (merchantView && order.status == 'READY') {
      actions.add(
        FilledButton(
          onPressed: () => onAction('COMPLETE'),
          child: Text(strings.completeOrder),
        ),
      );
      actions.add(
        OutlinedButton(
          onPressed: () => onAction('CANCEL'),
          child: Text(strings.cancelOrder),
        ),
      );
    }
    if (!merchantView && order.status == 'SUBMITTED') {
      actions.add(
        OutlinedButton(
          onPressed: () => onAction('CANCEL'),
          child: Text(strings.cancelOrder),
        ),
      );
    }
    if (!merchantView && order.status == 'ACCEPTED') {
      actions.add(
        OutlinedButton(
          onPressed: () => onAction('CANCEL', reasonRequired: true),
          child: Text(strings.cancelOrder),
        ),
      );
    }

    return Narrow(
      child: ListView(
        padding: const EdgeInsets.all(16),
        children: [
          Text(
            merchantView
                ? order.customerName ?? order.customerPhone ?? strings.customer
                : order.businessName,
            style: theme.textTheme.titleLarge,
          ),
          if (merchantView && order.customerPhone != null)
            SelectableText(
              '${strings.customerContact}: ${order.customerPhone}',
            ),
          const SizedBox(height: 8),
          Text('${strings.orderStatus}: ${statusLabel(strings, order.status)}'),
          if (!merchantView && order.status == 'COMPLETED')
            _OrderReviewPanel(
              orderId: order.id,
              businessId: order.businessId,
            ),
          Text(
            '${strings.fulfillmentMethod}: '
            '${order.fulfillment == 'DELIVERY' ? strings.delivery : strings.collection}',
          ),
          const SizedBox(height: 16),
          Text(strings.orderItems, style: theme.textTheme.titleMedium),
          for (final item in order.items)
            ListTile(
              contentPadding: EdgeInsets.zero,
              title: Text(item.name),
              subtitle: Text(
                '${item.quantity} × R ${item.unitPrice.toStringAsFixed(2)}',
              ),
              trailing: Text(
                'R ${(item.quantity * item.unitPrice).toStringAsFixed(2)}',
              ),
            ),
          Align(
            alignment: Alignment.centerRight,
            child: Text(
              '${strings.orderTotal}: R ${order.total.toStringAsFixed(2)}',
              style: theme.textTheme.titleMedium,
            ),
          ),
          if (actions.isNotEmpty) ...[
            const SizedBox(height: 16),
            Wrap(spacing: 8, runSpacing: 8, children: actions),
          ],
          const SizedBox(height: 24),
          Text(strings.orderHistory, style: theme.textTheme.titleMedium),
          for (final event in order.history)
            ListTile(
              contentPadding: EdgeInsets.zero,
              title: Text(statusLabel(strings, event.toStatus)),
              subtitle: Text(
                [
                  event.actorType == 'SYSTEM'
                      ? strings.system
                      : event.actorType == 'MERCHANT'
                      ? strings.merchant
                      : strings.customer,
                  if (event.reason != null) event.reason!,
                  event.createdAt.toLocal().toString().substring(0, 16),
                ].join(' · '),
              ),
            ),
        ],
      ),
    );
  }
}

class _OrderReviewPanel extends ConsumerWidget {
  const _OrderReviewPanel({required this.orderId, required this.businessId});

  final String orderId;
  final String? businessId;

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final status = ref.watch(orderReviewStatusProvider(orderId));
    return status.when(
      loading: () => Card(
        child: ListTile(title: Text(context.l10n.reviewLoading)),
      ),
      error: (error, _) => Card(
        child: ListTile(
          title: Text(context.l10n.reviewUnavailable),
          subtitle: Text(context.errorText(error)),
          trailing: IconButton(
            tooltip: context.l10n.retry,
            onPressed: () => ref.invalidate(orderReviewStatusProvider(orderId)),
            icon: const Icon(Icons.refresh),
          ),
        ),
      ),
      data: (value) {
        final review = value.review;
        if (review != null) return _ReviewReceipt(review: review);
        if (!value.eligible) return const SizedBox.shrink();
        return _ReviewComposer(
          orderId: orderId,
          businessId: businessId,
        );
      },
    );
  }
}

class _ReviewComposer extends ConsumerStatefulWidget {
  const _ReviewComposer({required this.orderId, required this.businessId});

  final String orderId;
  final String? businessId;

  @override
  ConsumerState<_ReviewComposer> createState() => _ReviewComposerState();
}

class _ReviewComposerState extends ConsumerState<_ReviewComposer> {
  final _comment = TextEditingController();
  int _rating = 5;
  bool _sending = false;
  String? _error;

  @override
  void dispose() {
    _comment.dispose();
    super.dispose();
  }

  Future<void> _submit() async {
    setState(() {
      _sending = true;
      _error = null;
    });
    try {
      await ref.read(reviewRepositoryProvider).submit(
        widget.orderId,
        _rating,
        _comment.text,
      );
      ref.invalidate(orderReviewStatusProvider(widget.orderId));
      if (widget.businessId != null) {
        ref.invalidate(profileProvider(widget.businessId!));
      }
    } on ApiError catch (error) {
      if (mounted) setState(() => _error = context.errorText(error));
    } finally {
      if (mounted) setState(() => _sending = false);
    }
  }

  @override
  Widget build(BuildContext context) => Card(
    child: Padding(
      padding: const EdgeInsets.all(16),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Text(
            context.l10n.writeReview,
            style: Theme.of(context).textTheme.titleMedium,
          ),
          const SizedBox(height: 8),
          Text(context.l10n.reviewRating),
          Wrap(
            spacing: 6,
            children: [
              for (var rating = 1; rating <= 5; rating++)
                ChoiceChip(
                  label: Text('$rating ★'),
                  selected: rating == _rating,
                  onSelected: _sending ? null : (_) => setState(() => _rating = rating),
                ),
            ],
          ),
          const SizedBox(height: 8),
          TextField(
            controller: _comment,
            maxLength: 1000,
            maxLines: 3,
            decoration: InputDecoration(
              labelText: context.l10n.reviewComment,
              hintText: context.l10n.reviewCommentOptional,
            ),
          ),
          if (_error != null) ...[
            const SizedBox(height: 8),
            Notice(text: _error!),
          ],
          Align(
            alignment: Alignment.centerRight,
            child: FilledButton(
              onPressed: _sending ? null : _submit,
              child: _sending
                  ? const SizedBox(
                      width: 18,
                      height: 18,
                      child: CircularProgressIndicator(strokeWidth: 2),
                    )
                  : Text(context.l10n.submitReview),
            ),
          ),
        ],
      ),
    ),
  );
}

class _ReviewReceipt extends StatelessWidget {
  const _ReviewReceipt({required this.review});

  final CustomerReview review;

  @override
  Widget build(BuildContext context) {
    final strings = context.l10n;
    final title = switch (review.status) {
      'PENDING' => strings.reviewPending,
      'APPROVED' => strings.reviewApproved,
      'REJECTED' => strings.reviewRejected,
      _ => strings.reviewUnavailable,
    };
    return Card(
      child: Padding(
        padding: const EdgeInsets.all(16),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Text(title, style: Theme.of(context).textTheme.titleMedium),
            const SizedBox(height: 4),
            Text('${review.rating} / 5 ★'),
            if (review.comment != null) ...[
              const SizedBox(height: 4),
              Text(review.comment!),
            ],
            if (review.status == 'REJECTED' &&
                review.moderationReason != null) ...[
              const SizedBox(height: 8),
              Text('${strings.reviewDecisionReason}: ${review.moderationReason}'),
            ],
          ],
        ),
      ),
    );
  }
}

String statusLabel(AppLocalizations strings, String status) => switch (status) {
  'SUBMITTED' => strings.orderSubmittedStatus,
  'ACCEPTED' => strings.orderAcceptedStatus,
  'REJECTED' => strings.orderRejectedStatus,
  'CANCELLED' => strings.orderCancelledStatus,
  'EXPIRED' => strings.orderExpiredStatus,
  'READY' => strings.orderReadyStatus,
  'COMPLETED' => strings.orderCompletedStatus,
  _ => status,
};
