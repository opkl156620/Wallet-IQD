import 'package:flutter/painting.dart';

/// Neutral and accent colours sampled from the design reference.
abstract final class AppColors {
  static const ink = Color(0xFF111A24);
  static const inkRaised = Color(0xFF1B2632);

  static const text = Color(0xFF2B3338);
  static const textMuted = Color(0xFF5C655F);

  static const onInk = Color(0xFFF4F6F1);
  static const onInkMuted = Color(0xFF8A939B);

  /// Icon tiles inside dark pills.
  static const tile = Color(0xFFF0F2EC);

  /// Translucent panels let the page light through.
  static const panel = Color(0x66FBFBEF);
  static const track = Color(0x14283A34);
  static const thumb = Color(0xFFECEEDD);

  static const positive = Color(0xFF00805F);
  static const alert = Color(0xFFD2374A);

  /// Avatar and category gradients, light corner first.
  static const blue = [Color(0xFFB4C4EA), Color(0xFF5479F0)];
  static const pink = [Color(0xFFEBB0BC), Color(0xFFE25C8B)];
  static const green = [Color(0xFF9BE2BE), Color(0xFF0BC998)];
  static const amber = [Color(0xFFE8C883), Color(0xFFE6981F)];
}
