import 'package:material_ui/material_ui.dart';

abstract final class AppTheme {
  static const forestGreen = Color(0xFF155B3D);
  static const deepGreen = Color(0xFF10442F);
  static const warmWhite = Color(0xFFFAF8F0);
  static const amber = Color(0xFFF5B400);
  static const ink = Color(0xFF20251F);
  static const secondaryText = Color(0xFF626A62);
  static const border = Color(0xFFEAE8DF);
  static const success = Color(0xFF238653);
  static const error = Color(0xFFC7473D);

  static ThemeData light() {
    final colors = ColorScheme.fromSeed(seedColor: forestGreen).copyWith(
      primary: forestGreen,
      onPrimary: Colors.white,
      secondary: amber,
      onSecondary: ink,
      secondaryContainer: const Color(0xFFFFE8AD),
      onSecondaryContainer: ink,
      tertiary: const Color(0xFF2C8C77),
      onTertiary: Colors.white,
      surface: warmWhite,
      onSurface: ink,
      error: error,
    );
    final text = Typography.material2021().black.apply(
      bodyColor: ink,
      displayColor: ink,
    );
    final rounded = RoundedRectangleBorder(
      borderRadius: BorderRadius.circular(14),
    );
    final border = OutlineInputBorder(
      borderRadius: BorderRadius.circular(14),
      borderSide: const BorderSide(color: AppTheme.border),
    );

    return ThemeData(
      colorScheme: colors,
      textTheme: text.copyWith(
        headlineSmall: text.headlineSmall?.copyWith(
          fontSize: 28,
          height: 1.15,
          fontWeight: FontWeight.w800,
        ),
        titleLarge: text.titleLarge?.copyWith(
          fontSize: 20,
          height: 1.25,
          fontWeight: FontWeight.w700,
        ),
        titleMedium: text.titleMedium?.copyWith(
          fontSize: 16,
          height: 1.3,
          fontWeight: FontWeight.w700,
        ),
        bodyMedium: text.bodyMedium?.copyWith(
          fontSize: 14,
          height: 1.4,
          color: secondaryText,
        ),
      ),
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
        elevation: 1,
        shadowColor: const Color(0x2210442F),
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
        elevation: 8,
        labelTextStyle: WidgetStateProperty.resolveWith((states) {
          final selected = states.contains(WidgetState.selected);
          return TextStyle(
            color: selected ? forestGreen : secondaryText,
            fontWeight: selected ? FontWeight.w700 : FontWeight.w500,
          );
        }),
      ),
    );
  }
}
