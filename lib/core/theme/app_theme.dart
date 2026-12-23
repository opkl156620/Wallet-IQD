import 'package:material_ui/material_ui.dart';

import 'app_colors.dart';

abstract final class AppTheme {
  static const fontFamily = 'Tajawal';

  static ThemeData light() {
    final base = ThemeData(
      fontFamily: fontFamily,
      colorScheme: ColorScheme.fromSeed(
        seedColor: const Color(0xFF00A988),
        surface: const Color(0xFFDFE4D8),
        onSurface: AppColors.text,
      ),
    );
    return base.copyWith(
      splashFactory: NoSplash.splashFactory,
      highlightColor: Colors.transparent,
      snackBarTheme: const SnackBarThemeData(
        backgroundColor: AppColors.ink,
        behavior: SnackBarBehavior.floating,
        elevation: 0,
        shape: RoundedRectangleBorder(
          borderRadius: BorderRadius.all(Radius.circular(16)),
        ),
        contentTextStyle: TextStyle(
          fontFamily: fontFamily,
          fontSize: 14,
          fontWeight: FontWeight.w500,
          color: AppColors.onInk,
        ),
      ),
    );
  }
}

/// Text styles used across the app.
///
/// Tajawal sits high in its line box, so every style spreads the leading evenly
/// to keep Arabic text optically centred next to icons.
abstract final class AppText {
  static const _base = TextStyle(
    fontFamily: AppTheme.fontFamily,
    leadingDistribution: TextLeadingDistribution.even,
    color: AppColors.text,
    height: 1.3,
  );

  static final greeting = _base.copyWith(
    fontSize: 12.5,
    color: AppColors.textMuted,
  );
  static final name = _base.copyWith(
    fontSize: 17,
    fontWeight: FontWeight.w500,
  );
  static final section = _base.copyWith(
    fontSize: 17,
    fontWeight: FontWeight.w500,
  );
  static final link = _base.copyWith(
    fontSize: 13,
    color: AppColors.textMuted,
    decoration: TextDecoration.underline,
    decorationColor: AppColors.textMuted.withValues(alpha: .5),
  );
  static final pill = _base.copyWith(
    fontSize: 14,
    fontWeight: FontWeight.w700,
    color: AppColors.onInk,
  );
  static final tag = _base.copyWith(
    fontSize: 13.5,
    fontWeight: FontWeight.w700,
    color: AppColors.onInk,
  );
  static final body = _base.copyWith(
    fontSize: 15,
    fontWeight: FontWeight.w500,
  );
  static final caption = _base.copyWith(
    fontSize: 12.5,
    color: AppColors.textMuted,
  );
  static final balance = _base.copyWith(
    fontSize: 35,
    height: 1.15,
    fontWeight: FontWeight.w500,
    color: const Color(0xFFFFFFFF),
  );
}
