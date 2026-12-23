# KasiConnect mobile

Setup and commands are in the [root README](../README.md).

## Layout
- `lib/core/`: theme, router, Dio client and shared widgets
- `lib/features/<feature>/`: one folder per feature, with `presentation/`; add `data/` (repositories) and `domain/` when the feature needs them
- `lib/l10n/app_en.arb`: all user-facing strings
