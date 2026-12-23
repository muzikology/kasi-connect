import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';
import 'package:material_ui/material_ui.dart';

import '../../../core/network/api_error.dart';
import '../../../core/widgets/states.dart';
import '../data/auth_repository.dart';

/// Number, then code, then consent for people who are new.
class SignInScreen extends ConsumerStatefulWidget {
  const SignInScreen({super.key, this.next});

  /// Where to go once signed in.
  final String? next;

  @override
  ConsumerState<SignInScreen> createState() => _SignInScreenState();
}

enum _Step { phone, code, consent }

class _SignInScreenState extends ConsumerState<SignInScreen> {
  final _form = GlobalKey<FormState>();
  final _phone = TextEditingController();
  final _code = TextEditingController();
  var _step = _Step.phone;
  var _busy = false;
  var _terms = false;
  var _privacy = false;
  var _marketing = false;
  String? _error;

  @override
  void dispose() {
    _phone.dispose();
    _code.dispose();
    super.dispose();
  }

  Future<void> _run(Future<void> Function() action) async {
    setState(() {
      _busy = true;
      _error = null;
    });
    try {
      await action();
    } on ApiError catch (error) {
      if (!mounted) return;
      if (error.code == 'CONSENT_REQUIRED') {
        setState(() => _step = _Step.consent);
      } else {
        setState(() => _error = context.errorText(error));
      }
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  Future<void> _sendCode() async {
    if (!_form.currentState!.validate()) return;
    await _run(() async {
      await ref.read(authRepositoryProvider).requestCode(_phone.text);
      if (mounted) setState(() => _step = _Step.code);
    });
  }

  Future<void> _verify({Legal? accepted}) async {
    if (_step == _Step.code && !_form.currentState!.validate()) return;
    await _run(() async {
      await ref
          .read(authRepositoryProvider)
          .verify(
            _phone.text,
            _code.text,
            accepted: accepted,
            marketing: _marketing,
          );
      ref.invalidate(sessionProvider);
      await ref.read(sessionProvider.future);
      if (!mounted) return;
      final next = widget.next;
      if (next != null) {
        context.pushReplacement(next);
      } else {
        context.pop();
      }
    });
  }

  @override
  Widget build(BuildContext context) {
    final s = context.l10n;
    final legal = _step == _Step.consent ? ref.watch(legalProvider) : null;

    return Scaffold(
      appBar: AppBar(title: Text(s.signIn)),
      body: Narrow(
        child: Form(
          key: _form,
          child: ListView(
            padding: const EdgeInsets.all(24),
            children: [
              if (_step == _Step.phone) ...[
                Text(s.signInPrompt),
                const SizedBox(height: 20),
                TextFormField(
                  key: const Key('phone'),
                  controller: _phone,
                  keyboardType: TextInputType.phone,
                  autofillHints: const [AutofillHints.telephoneNumber],
                  decoration: InputDecoration(
                    labelText: s.phoneNumber,
                    hintText: s.phoneHint,
                  ),
                  validator: (v) =>
                      RegExp(
                        r'^(\+?27|0)[1-8]\d{8}$',
                      ).hasMatch((v ?? '').replaceAll(RegExp(r'[\s()-]'), ''))
                      ? null
                      : s.invalidPhone,
                  onFieldSubmitted: (_) => _sendCode(),
                ),
              ],
              if (_step == _Step.code) ...[
                Text(s.enterCode(_phone.text)),
                const SizedBox(height: 20),
                TextFormField(
                  key: const Key('code'),
                  controller: _code,
                  keyboardType: TextInputType.number,
                  autofillHints: const [AutofillHints.oneTimeCode],
                  maxLength: 6,
                  style: const TextStyle(fontSize: 24, letterSpacing: 8),
                  decoration: InputDecoration(labelText: s.code),
                  validator: (v) => RegExp(r'^\d{6}$').hasMatch(v ?? '')
                      ? null
                      : s.invalidCode,
                  onFieldSubmitted: (_) => _verify(),
                ),
                TextButton(
                  onPressed: () => setState(() {
                    _step = _Step.phone;
                    _code.clear();
                    _error = null;
                  }),
                  child: Text(s.changeNumber),
                ),
              ],
              if (_step == _Step.consent) ...[
                Text(
                  s.consentTitle,
                  style: Theme.of(context).textTheme.titleLarge,
                ),
                CheckboxListTile(
                  value: _terms,
                  onChanged: (v) => setState(() => _terms = v!),
                  title: Text(s.acceptTerms),
                  controlAffinity: ListTileControlAffinity.leading,
                ),
                TextButton(
                  onPressed: () => context.push('/legal/terms'),
                  child: Text(s.readTerms),
                ),
                CheckboxListTile(
                  value: _privacy,
                  onChanged: (v) => setState(() => _privacy = v!),
                  title: Text(s.acceptPrivacy),
                  controlAffinity: ListTileControlAffinity.leading,
                ),
                TextButton(
                  onPressed: () => context.push('/legal/privacy'),
                  child: Text(s.readPrivacy),
                ),
                CheckboxListTile(
                  value: _marketing,
                  onChanged: (v) => setState(() => _marketing = v!),
                  title: Text(s.acceptMarketing),
                  controlAffinity: ListTileControlAffinity.leading,
                ),
              ],
              const SizedBox(height: 20),
              if (_error != null) Notice(text: _error!),
              FilledButton(
                onPressed: _busy
                    ? null
                    : switch (_step) {
                        _Step.phone => _sendCode,
                        _Step.code => _verify,
                        _Step.consent =>
                          _terms && _privacy && legal?.value != null
                              ? () => _verify(accepted: legal!.value)
                              : null,
                      },
                child: Text(switch (_step) {
                  _Step.phone => s.sendCode,
                  _Step.code => s.verify,
                  _Step.consent => s.agreeAndContinue,
                }),
              ),
            ],
          ),
        ),
      ),
    );
  }
}
