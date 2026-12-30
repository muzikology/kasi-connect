import 'dart:convert';

import 'package:flutter/services.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';
import 'package:material_ui/material_ui.dart';

import '../../../core/network/api_error.dart';
import '../../../core/widgets/states.dart';
import '../../auth/data/auth_repository.dart';

Future<bool> confirm(
  BuildContext context,
  String title,
  String body,
  String action,
) async =>
    await showDialog<bool>(
      context: context,
      builder: (context) => AlertDialog(
        title: Text(title),
        content: Text(body),
        actions: [
          TextButton(
            onPressed: () => Navigator.pop(context, false),
            child: Text(context.l10n.cancel),
          ),
          FilledButton(
            onPressed: () => Navigator.pop(context, true),
            child: Text(action),
          ),
        ],
      ),
    ) ??
    false;

class ProfileScreen extends ConsumerWidget {
  const ProfileScreen({super.key});

  /// Runs an account change, then reloads who is signed in.
  Future<void> _change(
    BuildContext context,
    WidgetRef ref,
    Future<void> Function() action,
  ) async {
    try {
      await action();
      ref.invalidate(sessionProvider);
    } on ApiError catch (error) {
      if (context.mounted) context.showMessage(context.errorText(error));
    }
  }

  Future<void> _showData(BuildContext context, WidgetRef ref) async {
    try {
      final data = await ref.read(authRepositoryProvider).export();
      final text = const JsonEncoder.withIndent('  ').convert(data);
      if (!context.mounted) return;
      await showDialog<void>(
        context: context,
        builder: (context) => AlertDialog(
          title: Text(context.l10n.downloadData),
          content: SingleChildScrollView(child: SelectableText(text)),
          actions: [
            TextButton(
              onPressed: () {
                Clipboard.setData(ClipboardData(text: text));
                context.showMessage(context.l10n.copied);
              },
              child: Text(context.l10n.copy),
            ),
            TextButton(
              onPressed: () => Navigator.pop(context),
              child: Text(context.l10n.close),
            ),
          ],
        ),
      );
    } on ApiError catch (error) {
      if (context.mounted) context.showMessage(context.errorText(error));
    }
  }

  Future<void> _rename(BuildContext context, WidgetRef ref, Me me) async {
    final name = await showDialog<String>(
      context: context,
      builder: (_) => _NameDialog(initial: me.displayName ?? ''),
    );
    if (name != null && context.mounted) {
      await _change(
        context,
        ref,
        () => ref.read(authRepositoryProvider).rename(name),
      );
    }
  }

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final s = context.l10n;
    final session = ref.watch(sessionProvider);
    final auth = ref.read(authRepositoryProvider);
    final legalLinks = [
      ListTile(
        leading: const Icon(Icons.privacy_tip_outlined),
        title: Text(s.privacy),
        onTap: () => context.push('/legal/privacy'),
      ),
      ListTile(
        leading: const Icon(Icons.description_outlined),
        title: Text(s.terms),
        onTap: () => context.push('/legal/terms'),
      ),
    ];

    return Scaffold(
      appBar: AppBar(title: Text(s.navProfile)),
      body: session.when(
        loading: () => const Loading(),
        error: (error, _) => ErrorState(
          error: error,
          onRetry: () => ref.invalidate(sessionProvider),
        ),
        data: (me) => Narrow(
          child: ListView(
            padding: const EdgeInsets.all(16),
            children: me == null
                ? [
                    Card(
                      child: Padding(
                        padding: const EdgeInsets.all(20),
                        child: Column(
                          crossAxisAlignment: CrossAxisAlignment.stretch,
                          children: [
                            Text(s.signInPrompt),
                            const SizedBox(height: 16),
                            FilledButton(
                              onPressed: () => context.push('/sign-in'),
                              child: Text(s.signIn),
                            ),
                          ],
                        ),
                      ),
                    ),
                    const SizedBox(height: 12),
                    ...legalLinks,
                  ]
                : [
                    if (me.consentRequired)
                      Card(
                        child: ListTile(
                          title: Text(s.updatedTerms),
                          trailing: FilledButton(
                            onPressed: () => _change(
                              context,
                              ref,
                              () async => auth.accept(
                                await ref.read(legalProvider.future),
                              ),
                            ),
                            child: Text(s.agreeAndContinue),
                          ),
                        ),
                      ),
                    Card(
                      child: ListTile(
                        leading: const CircleAvatar(child: Icon(Icons.person)),
                        title: Text(me.displayName ?? s.yourName),
                        subtitle: Text(me.phone),
                        trailing: const Icon(Icons.edit_outlined),
                        onTap: () => _rename(context, ref, me),
                      ),
                    ),
                    const SizedBox(height: 12),
                    ListTile(
                      leading: const Icon(Icons.storefront),
                      title: Text(s.myBusinesses),
                      trailing: const Icon(Icons.chevron_right),
                      onTap: () => context.push('/my-businesses'),
                    ),
                    ListTile(
                      leading: const Icon(Icons.favorite_border),
                      title: Text(s.favourites),
                      trailing: const Icon(Icons.chevron_right),
                      onTap: () => context.push('/favourites'),
                    ),
                    ListTile(
                      leading: const Icon(Icons.receipt_long_outlined),
                      title: Text(s.myOrders),
                      trailing: const Icon(Icons.chevron_right),
                      onTap: () => context.push('/my-orders'),
                    ),
                    ListTile(
                      leading: const Icon(Icons.mail_outline),
                      title: Text(s.myEnquiries),
                      trailing: const Icon(Icons.chevron_right),
                      onTap: () => context.push('/my-enquiries'),
                    ),
                    ListTile(
                      leading: const Icon(Icons.notifications_outlined),
                      title: Text(s.notifications),
                      subtitle: Text(s.viewNotifications),
                      trailing: const Icon(Icons.chevron_right),
                      onTap: () => context.push('/notifications'),
                    ),
                    ListTile(
                      leading: const Icon(Icons.store_mall_directory_outlined),
                      title: Text(s.businessOrders),
                      trailing: const Icon(Icons.chevron_right),
                      onTap: () => context.push('/business-orders'),
                    ),
                    ListTile(
                      leading: const Icon(Icons.mark_email_unread_outlined),
                      title: Text(s.businessEnquiries),
                      trailing: const Icon(Icons.chevron_right),
                      onTap: () => context.push('/business-enquiries'),
                    ),
                    SwitchListTile(
                      secondary: const Icon(Icons.campaign_outlined),
                      title: Text(s.marketingMessages),
                      value: me.marketingOptIn,
                      onChanged: (value) =>
                          _change(context, ref, () => auth.setMarketing(value)),
                    ),
                    ListTile(
                      leading: const Icon(Icons.folder_shared_outlined),
                      title: Text(s.downloadData),
                      onTap: () => _showData(context, ref),
                    ),
                    ...legalLinks,
                    const Divider(),
                    ListTile(
                      leading: const Icon(Icons.logout),
                      title: Text(s.signOut),
                      onTap: () => _change(context, ref, auth.signOut),
                    ),
                    ListTile(
                      leading: const Icon(Icons.delete_forever_outlined),
                      title: Text(s.deleteAccount),
                      onTap: () async {
                        if (await confirm(
                              context,
                              s.deleteAccount,
                              s.deleteAccountWarning,
                              s.delete,
                            ) &&
                            context.mounted) {
                          await _change(context, ref, auth.deleteAccount);
                        }
                      },
                    ),
                  ],
          ),
        ),
      ),
    );
  }
}

class _NameDialog extends StatefulWidget {
  const _NameDialog({required this.initial});

  final String initial;

  @override
  State<_NameDialog> createState() => _NameDialogState();
}

class _NameDialogState extends State<_NameDialog> {
  late final _name = TextEditingController(text: widget.initial);

  @override
  void dispose() {
    _name.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) => AlertDialog(
    title: Text(context.l10n.yourName),
    content: TextField(controller: _name, maxLength: 80, autofocus: true),
    actions: [
      TextButton(
        onPressed: () => Navigator.pop(context),
        child: Text(context.l10n.cancel),
      ),
      FilledButton(
        onPressed: () => Navigator.pop(context, _name.text),
        child: Text(context.l10n.save),
      ),
    ],
  );
}
