import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';
import 'package:material_ui/material_ui.dart';

import '../../../core/network/api_error.dart';
import '../../../core/widgets/listing_photo.dart';
import '../../../core/widgets/states.dart';
import '../data/favourites_repository.dart';

class FavouritesScreen extends ConsumerWidget {
  const FavouritesScreen({super.key});

  Future<void> _remove(
    BuildContext context,
    WidgetRef ref,
    String businessId,
  ) async {
    try {
      await ref.read(favouritesRepositoryProvider).remove(businessId);
      ref.invalidate(favouritesProvider);
      ref.invalidate(favouriteStatusProvider(businessId));
      if (context.mounted) {
        context.showMessage(context.l10n.businessRemovedFromFavourites);
      }
    } on ApiError catch (error) {
      if (context.mounted) context.showMessage(context.errorText(error));
    }
  }

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final favourites = ref.watch(favouritesProvider);
    final strings = context.l10n;
    return Scaffold(
      appBar: AppBar(title: Text(strings.favourites)),
      body: favourites.when(
        loading: () => const Loading(),
        error: (error, _) => ErrorState(
          error: error,
          onRetry: () => ref.invalidate(favouritesProvider),
        ),
        data: (items) => items.isEmpty
            ? MessageState(
                icon: Icons.favorite_border,
                title: strings.noFavourites,
              )
            : Narrow(
                child: ListView.builder(
                  padding: const EdgeInsets.all(16),
                  itemCount: items.length,
                  itemBuilder: (context, index) {
                    final business = items[index];
                    return Card(
                      child: ListTile(
                        leading: SizedBox(
                          width: 56,
                          height: 56,
                          child: ClipRRect(
                            borderRadius: BorderRadius.circular(12),
                            child: ListingPhoto(
                              photoId: business.photoId,
                              name: business.name,
                              thumb: true,
                            ),
                          ),
                        ),
                        title: Text(business.name),
                        subtitle: business.categories.isEmpty
                            ? null
                            : Text(business.categories),
                        trailing: IconButton(
                          tooltip: strings.removeFavourite,
                          onPressed: () => _remove(context, ref, business.id),
                          icon: const Icon(Icons.favorite),
                        ),
                        onTap: () => context.push('/business/${business.id}'),
                      ),
                    );
                  },
                ),
              ),
      ),
    );
  }
}
