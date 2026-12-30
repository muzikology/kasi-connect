import 'package:material_ui/material_ui.dart';

abstract final class AppTheme {
  static const forestGreen = Color(0xFF12664D);
  static const deepGreen = Color(0xFF073B2D);
  static const warmWhite = Color(0xFFF8F7F1);
  static const amber = Color(0xFFFFC447);
  static const ink = Color(0xFF17241E);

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
        elevation: 2,
        shadowColor: const Color(0x331A4535),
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
            color: selected ? forestGreen : const Color(0xFF5C6861),
            fontWeight: selected ? FontWeight.w700 : FontWeight.w500,
          );
        }),
      ),
    );
  }
}
