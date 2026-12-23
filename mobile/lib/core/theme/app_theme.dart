import 'package:material_ui/material_ui.dart';

abstract final class AppTheme {
  static const forestGreen = Color(0xFF1F5D3A);
  static const deepGreen = Color(0xFF123D26);
  static const warmWhite = Color(0xFFFBF8F1);
  static const amber = Color(0xFFF2A900);
  static const ink = Color(0xFF1C1B17);

  static ThemeData light() {
    final colors = ColorScheme.fromSeed(seedColor: forestGreen).copyWith(
      primary: forestGreen,
      onPrimary: Colors.white,
      secondary: amber,
      onSecondary: ink,
      secondaryContainer: const Color(0xFFFFE8AD),
      onSecondaryContainer: ink,
      surface: warmWhite,
      onSurface: ink,
    );
    final rounded = RoundedRectangleBorder(
      borderRadius: BorderRadius.circular(14),
    );
    final border = OutlineInputBorder(
      borderRadius: BorderRadius.circular(14),
      borderSide: BorderSide(color: colors.outlineVariant),
    );

    return ThemeData(
      colorScheme: colors,
      scaffoldBackgroundColor: warmWhite,
      materialTapTargetSize: MaterialTapTargetSize.padded,
      appBarTheme: const AppBarTheme(
        backgroundColor: warmWhite,
        surfaceTintColor: Colors.transparent,
        titleTextStyle: TextStyle(
          color: ink,
          fontSize: 22,
          fontWeight: FontWeight.w700,
        ),
      ),
      cardTheme: CardThemeData(
        color: Colors.white,
        elevation: 1.5,
        shadowColor: Colors.black26,
        clipBehavior: Clip.antiAlias,
        margin: EdgeInsets.zero,
        shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(20)),
      ),
      inputDecorationTheme: InputDecorationTheme(
        filled: true,
        fillColor: Colors.white,
        border: border,
        enabledBorder: border,
      ),
      filledButtonTheme: FilledButtonThemeData(
        style: FilledButton.styleFrom(
          minimumSize: const Size(48, 52),
          shape: rounded,
        ),
      ),
      outlinedButtonTheme: OutlinedButtonThemeData(
        style: OutlinedButton.styleFrom(
          minimumSize: const Size(48, 48),
          shape: rounded,
        ),
      ),
      navigationBarTheme: NavigationBarThemeData(
        backgroundColor: Colors.white,
        indicatorColor: colors.secondaryContainer,
      ),
    );
  }
}
