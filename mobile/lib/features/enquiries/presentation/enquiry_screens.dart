import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';
import 'package:material_ui/material_ui.dart';

import '../../../core/network/api_error.dart';
import '../../../core/widgets/states.dart';
import '../../discovery/data/discovery_repository.dart';
import '../data/enquiries_repository.dart';

class EnquiryComposeScreen extends ConsumerStatefulWidget {
  const EnquiryComposeScreen({super.key, required this.businessId});

  final String businessId;

  @override
  ConsumerState<EnquiryComposeScreen> createState() =>
      _EnquiryComposeScreenState();
}

class _EnquiryComposeScreenState extends ConsumerState<EnquiryComposeScreen> {
  final _message = TextEditingController();
  var _busy = false;
  String? _error;

  @override
  void dispose() {
    _message.dispose();
    super.dispose();
  }

  Future<void> _submit() async {
    final message = _message.text.trim();
    if (message.isEmpty) return;
    setState(() {
      _busy = true;
      _error = null;
    });
    try {
      await ref
          .read(enquiriesRepositoryProvider)
          .create(widget.businessId, message);
      ref.invalidate(myEnquiriesProvider);
      if (mounted) context.go('/my-enquiries');
    } on ApiError catch (error) {
      if (mounted) setState(() => _error = context.errorText(error));
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    final profile = ref.watch(profileProvider(widget.businessId));
    final strings = context.l10n;
    return profile.when(
      loading: () => Scaffold(
        appBar: AppBar(title: Text(strings.sendEnquiry)),
        body: const Loading(),
      ),
      error: (error, _) => Scaffold(
        appBar: AppBar(title: Text(strings.sendEnquiry)),
        body: ErrorState(
          error: error,
          onRetry: () => ref.invalidate(profileProvider(widget.businessId)),
        ),
      ),
      data: (fetched) => Scaffold(
        appBar: AppBar(title: Text(strings.sendEnquiry)),
        body: Narrow(
          child: ListView(
            padding: const EdgeInsets.all(16),
            children: [
              Text(
                fetched.value.summary.name,
                style: Theme.of(context).textTheme.titleLarge,
              ),
              const SizedBox(height: 12),
              Card(
                child: Padding(
                  padding: const EdgeInsets.all(16),
                  child: Text(strings.enquiryPhoneDisclosure),
                ),
              ),
              const SizedBox(height: 12),
              TextField(
                controller: _message,
                key: const Key('enquiry-message'),
                maxLength: 2000,
                minLines: 4,
                maxLines: 8,
                onChanged: (_) => setState(() {}),
                decoration: InputDecoration(
                  labelText: strings.enquiryMessage,
                  alignLabelWithHint: true,
                ),
              ),
              if (_error != null) ...[
                const SizedBox(height: 8),
                Notice(text: _error!),
              ],
              const SizedBox(height: 12),
              FilledButton(
                onPressed: _busy || _message.text.trim().isEmpty
                    ? null
                    : _submit,
                child: Text(strings.sendEnquiry),
              ),
            ],
          ),
        ),
      ),
    );
  }
}

class EnquiriesScreen extends ConsumerWidget {
  const EnquiriesScreen({super.key, required this.merchantView});

  final bool merchantView;

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final enquiries = ref.watch(
      merchantView ? businessEnquiriesProvider : myEnquiriesProvider,
    );
    final strings = context.l10n;
    return Scaffold(
      appBar: AppBar(
        title: Text(
          merchantView ? strings.businessEnquiries : strings.myEnquiries,
        ),
      ),
      body: enquiries.when(
        loading: () => const Loading(),
        error: (error, _) => ErrorState(
          error: error,
          onRetry: () => ref.invalidate(
            merchantView ? businessEnquiriesProvider : myEnquiriesProvider,
          ),
        ),
        data: (items) => items.isEmpty
            ? MessageState(
                icon: Icons.mail_outline,
                title: merchantView
                    ? strings.noBusinessEnquiries
                    : strings.noEnquiries,
              )
            : Narrow(
                child: ListView.builder(
                  padding: const EdgeInsets.all(16),
                  itemCount: items.length,
                  itemBuilder: (context, index) {
                    final enquiry = items[index];
                    return Card(
                      child: ListTile(
                        leading: const Icon(Icons.mail_outline),
                        title: Text(
                          merchantView
                              ? enquiry.customerName ??
                                    enquiry.customerPhone ??
                                    strings.customer
                              : enquiry.businessName,
                        ),
                        subtitle: Text(
                          '${enquiry.status == 'OPEN' ? strings.enquiryOpen : strings.enquiryHandled} · '
                          '${enquiry.message}',
                          maxLines: 2,
                          overflow: TextOverflow.ellipsis,
                        ),
                        trailing: const Icon(Icons.chevron_right),
                        onTap: () => context.push(
                          merchantView
                              ? '/business-enquiries/${enquiry.id}'
                              : '/my-enquiries/${enquiry.id}',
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

class EnquiryDetailsScreen extends ConsumerWidget {
  const EnquiryDetailsScreen({
    super.key,
    required this.id,
    required this.merchantView,
  });

  final String id;
  final bool merchantView;

  Future<void> _markHandled(BuildContext context, WidgetRef ref) async {
    try {
      await ref.read(enquiriesRepositoryProvider).markHandled(id);
      ref.invalidate(businessEnquiriesProvider);
      ref.invalidate(businessEnquiryProvider(id));
      if (context.mounted) {
        context.showMessage(context.l10n.enquiryMarkedHandled);
      }
    } on ApiError catch (error) {
      if (context.mounted) context.showMessage(context.errorText(error));
    }
  }

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final enquiry = ref.watch(
      merchantView ? businessEnquiryProvider(id) : myEnquiryProvider(id),
    );
    final strings = context.l10n;
    return Scaffold(
      appBar: AppBar(title: Text(strings.enquiryDetails)),
      body: enquiry.when(
        loading: () => const Loading(),
        error: (error, _) => ErrorState(
          error: error,
          onRetry: () => ref.invalidate(
            merchantView ? businessEnquiryProvider(id) : myEnquiryProvider(id),
          ),
        ),
        data: (value) => Narrow(
          child: ListView(
            padding: const EdgeInsets.all(16),
            children: [
              Text(
                value.businessName,
                style: Theme.of(context).textTheme.titleLarge,
              ),
              const SizedBox(height: 8),
              Text(
                '${strings.enquiryStatus}: '
                '${value.status == 'OPEN' ? strings.enquiryOpen : strings.enquiryHandled}',
              ),
              if (merchantView && value.customerPhone != null) ...[
                const SizedBox(height: 8),
                Text('${strings.customerContact}: ${value.customerPhone}'),
                Text(strings.enquiryFollowUp),
              ],
              const SizedBox(height: 20),
              Text(
                strings.enquiryMessage,
                style: Theme.of(context).textTheme.titleMedium,
              ),
              const SizedBox(height: 8),
              SelectableText(value.message),
              if (merchantView && value.status == 'OPEN') ...[
                const SizedBox(height: 24),
                FilledButton(
                  onPressed: () => _markHandled(context, ref),
                  child: Text(strings.markEnquiryHandled),
                ),
              ],
            ],
          ),
        ),
      ),
    );
  }
}
