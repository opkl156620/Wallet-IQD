import 'dart:math' as math;

import 'package:flutter/widgets.dart';

/// Geometry shared by the splash sheet and the home card deck.
///
/// Both read the same numbers so the splash can fold into the exact place where
/// the first card is about to open.
abstract final class DeckMetrics {
  /// Side gutter around the deck, actions and panels.
  static const double margin = 12;

  static const double headerTop = 10;
  static const double headerHeight = 44;
  static const double headerGap = 14;

  /// How far the rear card shows above the front one.
  static const double peek = 27;
  static const double rearScale = .9;

  static const double aspect = 1.55;
  static const double radius = 24;

  /// Height of a folded card: just tall enough for the brand line.
  static const double strip = 56;

  /// Inner padding of a card, and the size of the brand mark on it.
  static const double inset = 18;
  static const double brandMark = 18;
  static const double contactless = 20;
  static const double brandGap = 9;

  /// Wide screens keep a phone-sized column.
  static const double maxContentWidth = 480;

  static double contentWidth(double screenWidth) =>
      math.min(screenWidth, maxContentWidth);

  static double cardHeight(double cardWidth) => cardWidth / aspect;

  /// Where the front card rests on screen.
  static Rect frontCard(Size screen, double topInset) {
    final content = contentWidth(screen.width);
    final width = content - margin * 2;
    return Rect.fromLTWH(
      (screen.width - width) / 2,
      topInset + headerTop + headerHeight + headerGap + peek,
      width,
      cardHeight(width),
    );
  }
}
