import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';

import '../../../core/widgets/states.dart';
import '../data/merchant_repository.dart';

class MerchantAnalyticsSection extends ConsumerStatefulWidget {
  const MerchantAnalyticsSection({super.key, required this.businessId});

  final String businessId;

  @override
  ConsumerState<MerchantAnalyticsSection> createState() =>
      _MerchantAnalyticsSectionState();
}

class _MerchantAnalyticsSectionState
    extends ConsumerState<MerchantAnalyticsSection> {
  int _periodDays = 30;

  @override
  Widget build(BuildContext context) {
    final analytics = ref.watch(
      businessAnalyticsProvider((
        businessId: widget.businessId,
        periodDays: _periodDays,
      )),
    );
    final strings = context.l10n;
    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        Padding(
          padding: const EdgeInsets.only(top: 24, bottom: 8),
          child: Text(
            strings.merchantAnalytics,
            style: Theme.of(context).textTheme.titleMedium
                ?.copyWith(fontWeight: FontWeight.w800),
          ),
        ),
        DropdownButton<int>(
          value: _periodDays,
          isExpanded: true,
          onChanged: (value) {
            if (value != null) setState(() => _periodDays = value);
          },
          items: [
            for (final days in const [7, 30, 90])
              DropdownMenuItem(
                value: days,
                child: Text(strings.analyticsPeriod(days)),
              ),
          ],
        ),
        analytics.when(
          skipLoadingOnReload: true,
          loading: () => const Padding(
            padding: EdgeInsets.all(12),
            child: Center(child: CircularProgressIndicator()),
          ),
          error: (error, _) => ErrorState(
            error: error,
            onRetry: () => ref.invalidate(
              businessAnalyticsProvider((
                businessId: widget.businessId,
                periodDays: _periodDays,
              )),
            ),
          ),
          data: (data) => _AnalyticsSummary(data: data),
        ),
      ],
    );
  }
}

class _AnalyticsSummary extends StatelessWidget {
  const _AnalyticsSummary({required this.data});

  final MerchantAnalytics data;

  @override
  Widget build(BuildContext context) {
    final strings = context.l10n;
    final theme = Theme.of(context);
    final orderStatuses = [
      (strings.orderSubmittedStatus, data.orders.submitted),
      (strings.orderAcceptedStatus, data.orders.accepted),
      (strings.orderRejectedStatus, data.orders.rejected),
      (strings.orderCancelledStatus, data.orders.cancelled),
      (strings.orderExpiredStatus, data.orders.expired),
      (strings.orderReadyStatus, data.orders.ready),
      (strings.orderCompletedStatus, data.orders.completed),
    ];
    final hasActivity = data.enquiryTotal > 0 || data.orders.total > 0;
    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        if (!hasActivity)
          Padding(
            padding: const EdgeInsets.only(bottom: 8),
            child: Text(strings.noAnalyticsActivity),
          ),
        Card(
          child: ListTile(
            leading: const Icon(Icons.mail_outline),
            title: Text(strings.analyticsEnquiries),
            subtitle: Text(
              '${strings.analyticsOpen}: ${data.enquiryOpen} · '
              '${strings.analyticsHandled}: ${data.enquiryHandled}',
            ),
            trailing: Text(
              '${data.enquiryTotal}',
              style: theme.textTheme.titleLarge,
            ),
          ),
        ),
        Card(
          child: Padding(
            padding: const EdgeInsets.all(16),
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text(
                  strings.analyticsOrderRequests(data.orders.total),
                  style: theme.textTheme.titleMedium,
                ),
                const SizedBox(height: 8),
                Wrap(
                  spacing: 8,
                  runSpacing: 4,
                  children: [
                    for (final (label, count) in orderStatuses)
                      if (count > 0) Chip(label: Text('$label: $count')),
                  ],
                ),
                if (data.orders.total == 0) Text(strings.analyticsNoOrders),
              ],
            ),
          ),
        ),
        Card(
          child: ListTile(
            leading: const Icon(Icons.favorite_border),
            title: Text(strings.analyticsFavourites),
            trailing: Text(
              '${data.totalSavedFavourites}',
              style: theme.textTheme.titleLarge,
            ),
          ),
        ),
        Card(
          child: ListTile(
            leading: const Icon(Icons.star_outline),
            title: Text(strings.analyticsReviews),
            subtitle: data.allTimeApprovedReviewAverage == null
                ? Text(strings.analyticsNoApprovedReviews)
                : Text(
                    strings.reviewAverage(
                      data.allTimeApprovedReviewAverage!.toStringAsFixed(1),
                      data.allTimeApprovedReviewCount,
                    ),
                  ),
          ),
        ),
      ],
    );
  }
}
