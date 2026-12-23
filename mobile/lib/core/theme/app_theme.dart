import 'package:material_ui/material_ui.dart';

abstract final class AppTheme {
  static const forestGreen = Color(0xFF1F5D3A);
  static const warmWhite = Color(0xFFFBF8F1);
  static const amber = Color(0xFFF2A900);
  static const ink = Color(0xFF1C1B17);

  static ThemeData light() {
    final colors = ColorScheme.fromSeed(seedColor: forestGreen).copyWith(
      primary: forestGreen,
      onPrimary: Colors.white,
      secondary: amber,
      onSecondary: ink,
      surface: warmWhite,
      onSurface: ink,
    );

    return ThemeData(
      colorScheme: colors,
      scaffoldBackgroundColor: warmWhite,
      materialTapTargetSize: MaterialTapTargetSize.padded,
      cardTheme: CardThemeData(
        shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(16)),
      ),
      filledButtonTheme: FilledButtonThemeData(
        style: FilledButton.styleFrom(minimumSize: const Size(48, 48)),
      ),
    );
  }
}
