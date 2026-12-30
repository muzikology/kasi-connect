import 'package:go_router/go_router.dart';
import 'package:material_ui/material_ui.dart';

import '../../../core/theme/app_theme.dart';
import '../../../core/widgets/listing_photo.dart';
import '../../../core/widgets/states.dart';
import '../domain/models.dart';

String? distanceText(
  BuildContext context,
  double? metres, {
  bool approximate = false,
}) {
  if (metres == null) return null;
  final distance = metres < 1000
      ? context.l10n.metresAway((metres / 50).round() * 50)
      : context.l10n.kmAway((metres / 1000).toStringAsFixed(1));
  return approximate ? context.l10n.approxDistance(distance) : distance;
}

class OpenBadge extends StatelessWidget {
  const OpenBadge({super.key, required this.open});

  final bool open;

  @override
  Widget build(BuildContext context) => Container(
    padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 4),
    decoration: BoxDecoration(
      color: open ? AppTheme.success : AppTheme.secondaryText,
      borderRadius: BorderRadius.circular(20),
    ),
    child: Text(
      open ? context.l10n.openNow : context.l10n.closedNow,
      style: const TextStyle(
        color: Colors.white,
        fontSize: 12,
        fontWeight: FontWeight.w700,
      ),
    ),
  );
}

/// Photo-led card used in lists.
class BusinessCard extends StatelessWidget {
  const BusinessCard({super.key, required this.business});

  final BusinessCardData business;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final where = [
      business.suburb,
      distanceText(
        context,
        business.distanceMetres,
        approximate: business.distanceApproximate,
      ),
    ].nonNulls.join(' · ');
    return Card(
      child: InkWell(
        onTap: () => context.push('/business/${business.id}'),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            AspectRatio(
              aspectRatio: 2.2,
              child: Stack(
                fit: StackFit.expand,
                children: [
                  ListingPhoto(
                    photoId: business.photoId,
                    name: business.name,
                    thumb: true,
                  ),
                  Positioned(
                    left: 12,
                    top: 12,
                    child: OpenBadge(open: business.openNow),
                  ),
                ],
              ),
            ),
            Padding(
              padding: const EdgeInsets.all(14),
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Row(
                    children: [
                      Flexible(
                        child: Text(
                          business.name,
                          style: theme.textTheme.titleMedium?.copyWith(
                            fontWeight: FontWeight.w700,
                          ),
                        ),
                      ),
                      if (business.identityVerified) ...[
                        const SizedBox(width: 6),
                        Icon(
                          Icons.verified,
                          size: 18,
                          color: theme.colorScheme.primary,
                          semanticLabel: context.l10n.identityVerified,
                        ),
                      ],
                    ],
                  ),
                  if (business.categories.isNotEmpty) Text(business.categories),
                  if (business.activePromotionTitle != null) ...[
                    const SizedBox(height: 8),
                    _Fact(
                      Icons.local_offer_outlined,
                      business.activePromotionCount > 1
                          ? context.l10n.promotionCard(
                              business.activePromotionTitle!,
                              business.activePromotionCount - 1,
                            )
                          : business.activePromotionTitle!,
                    ),
                  ],
                  const SizedBox(height: 6),
                  Wrap(
                    spacing: 12,
                    runSpacing: 4,
                    children: [
                      if (where.isNotEmpty) _Fact(Icons.place_outlined, where),
                      if (business.offersDelivery)
                        _Fact(Icons.delivery_dining, context.l10n.delivery),
                      if (business.offersCollection)
                        _Fact(
                          Icons.shopping_bag_outlined,
                          context.l10n.collection,
                        ),
                    ],
                  ),
                ],
              ),
            ),
          ],
        ),
      ),
    );
  }
}

class BusinessCardSkeleton extends StatelessWidget {
  const BusinessCardSkeleton({super.key});

  @override
  Widget build(BuildContext context) {
    final placeholder = Theme.of(context).colorScheme.surfaceContainerHighest;
    Widget bar(double width, double height) => Container(
      width: width,
      height: height,
      decoration: BoxDecoration(
        color: placeholder,
        borderRadius: BorderRadius.circular(height),
      ),
    );

    return Semantics(
      label: context.l10n.loadingBusiness,
      child: ExcludeSemantics(
        child: Card(
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              const AspectRatio(
                aspectRatio: 2.2,
                child: ColoredBox(color: AppTheme.border),
              ),
              Padding(
                padding: const EdgeInsets.all(14),
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    bar(190, 18),
                    const SizedBox(height: 10),
                    bar(140, 13),
                    const SizedBox(height: 8),
                    bar(220, 13),
                  ],
                ),
              ),
            ],
          ),
        ),
      ),
    );
  }
}

class _Fact extends StatelessWidget {
  const _Fact(this.icon, this.text);

  final IconData icon;
  final String text;

  @override
  Widget build(BuildContext context) => Row(
    mainAxisSize: MainAxisSize.min,
    children: [
      Icon(icon, size: 16, color: Theme.of(context).colorScheme.primary),
      const SizedBox(width: 4),
      Flexible(child: Text(text, style: Theme.of(context).textTheme.bodySmall)),
    ],
  );
}
