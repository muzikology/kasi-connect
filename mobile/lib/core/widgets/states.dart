import 'package:material_ui/material_ui.dart';

import '../../l10n/app_localizations.dart';
import '../network/api_error.dart';

extension L10nContext on BuildContext {
  AppLocalizations get l10n => AppLocalizations.of(this);

  String errorText(Object error) {
    final failure = ApiError.from(error);
    if (failure.isOffline) return l10n.offlineMessage;
    if (failure.code == 'HTTP_ERROR' && failure.statusCode != null) {
      return l10n.serverError(
        failure.statusCode!,
        failure.traceId == null
            ? ''
            : ' (${l10n.errorReference(failure.traceId!)})',
      );
    }
    if (failure.message.isNotEmpty) {
      return failure.traceId == null
          ? failure.message
          : '${failure.message}\n${l10n.errorReference(failure.traceId!)}';
    }
    if (failure.traceId != null) {
      return '${l10n.errorTitle}\n${l10n.errorReference(failure.traceId!)}';
    }
    return l10n.errorTitle;
  }

  void showMessage(String message) => ScaffoldMessenger.of(this)
    ..hideCurrentSnackBar()
    ..showSnackBar(SnackBar(content: Text(message)));
}

/// Centred icon, title and optional action; used for empty and error states.
class MessageState extends StatelessWidget {
  const MessageState({
    super.key,
    required this.icon,
    required this.title,
    this.body,
    this.actionLabel,
    this.onAction,
  });

  final IconData icon;
  final String title;
  final String? body;
  final String? actionLabel;
  final VoidCallback? onAction;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    return Center(
      child: SingleChildScrollView(
        padding: const EdgeInsets.all(32),
        child: Column(
          mainAxisSize: MainAxisSize.min,
          children: [
            CircleAvatar(
              radius: 36,
              backgroundColor: theme.colorScheme.secondaryContainer,
              child: Icon(icon, size: 36),
            ),
            const SizedBox(height: 16),
            Text(
              title,
              textAlign: TextAlign.center,
              style: theme.textTheme.titleLarge,
            ),
            if (body != null) ...[
              const SizedBox(height: 8),
              Text(body!, textAlign: TextAlign.center),
            ],
            if (actionLabel != null) ...[
              const SizedBox(height: 20),
              FilledButton(onPressed: onAction, child: Text(actionLabel!)),
            ],
          ],
        ),
      ),
    );
  }
}

class ErrorState extends StatelessWidget {
  const ErrorState({super.key, required this.error, required this.onRetry});

  final Object error;
  final VoidCallback onRetry;

  @override
  Widget build(BuildContext context) => MessageState(
    icon: ApiError.from(error).isOffline ? Icons.wifi_off : Icons.error_outline,
    title: context.errorText(error),
    actionLabel: context.l10n.retry,
    onAction: onRetry,
  );
}

class Loading extends StatelessWidget {
  const Loading({super.key});

  @override
  Widget build(BuildContext context) => const Center(
    child: Padding(
      padding: EdgeInsets.all(32),
      child: CircularProgressIndicator(),
    ),
  );
}

class OfflineBanner extends StatelessWidget {
  const OfflineBanner({super.key});

  @override
  Widget build(BuildContext context) =>
      Notice(icon: Icons.cloud_off, text: context.l10n.showingSaved);
}

class Notice extends StatelessWidget {
  const Notice({super.key, required this.text, this.icon = Icons.info_outline});

  final String text;
  final IconData icon;

  @override
  Widget build(BuildContext context) => Container(
    margin: const EdgeInsets.only(bottom: 12),
    padding: const EdgeInsets.all(12),
    decoration: BoxDecoration(
      color: Theme.of(context).colorScheme.secondaryContainer,
      borderRadius: BorderRadius.circular(14),
    ),
    child: Row(
      children: [
        Icon(icon),
        const SizedBox(width: 12),
        Expanded(child: Text(text)),
      ],
    ),
  );
}

/// Keeps content readable on tablets and browsers.
class Narrow extends StatelessWidget {
  const Narrow({super.key, required this.child});

  final Widget child;

  @override
  Widget build(BuildContext context) => Align(
    alignment: Alignment.topCenter,
    child: ConstrainedBox(
      constraints: const BoxConstraints(maxWidth: 640),
      child: child,
    ),
  );
}
