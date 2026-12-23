import 'package:flutter/widgets.dart';

import '../../../../core/theme/app_colors.dart';
import '../../../../core/theme/app_theme.dart';

/// The wallet's name on a dark tab notched into the corner of its card.
///
/// It arrives in three steps: the ring is cut out, the name shows inside it,
/// then the tab fills.
class WalletTag extends StatelessWidget {
  const WalletTag({
    super.key,
    required this.name,
    required this.ringColor,
    required this.ring,
    required this.label,
    required this.fill,
  });

  final String name;

  /// Matches the page behind the card so the ring reads as a cut-out.
  final Color ringColor;

  final double ring;
  final double label;
  final double fill;

  @override
  Widget build(BuildContext context) {
    return Opacity(
      opacity: ring.clamp(0, 1),
      child: Transform.scale(
        scale: .86 + .14 * ring,
        child: CustomPaint(
          painter: _TagPainter(ringColor: ringColor, fill: fill),
          child: Padding(
            padding: const EdgeInsets.symmetric(horizontal: 18, vertical: 11.5),
            child: Opacity(
              opacity: label.clamp(0, 1),
              child: Text(
                name,
                style: AppText.tag.copyWith(
                  height: 1.25,
                  color: Color.lerp(AppColors.text, AppColors.onInk, fill),
                ),
              ),
            ),
          ),
        ),
      ),
    );
  }
}

class _TagPainter extends CustomPainter {
  const _TagPainter({required this.ringColor, required this.fill});

  final Color ringColor;
  final double fill;

  static const double _ringWidth = 3.5;
  static const double _radius = 15;

  @override
  void paint(Canvas canvas, Size size) {
    final outer = RRect.fromRectAndRadius(
      Offset.zero & size,
      const Radius.circular(_radius + _ringWidth),
    );
    final inner = outer.deflate(_ringWidth);
    canvas.drawDRRect(outer, inner, Paint()..color = ringColor);

    // First floods with the page light, then settles to ink.
    final flood = (fill * 2).clamp(0.0, 1.0);
    if (flood <= 0) return;
    final ink = (fill * 2 - 1).clamp(0.0, 1.0);
    canvas.drawRRect(
      inner.inflate(.5),
      Paint()
        ..color = Color.lerp(
          ringColor,
          AppColors.ink,
          ink,
        )!.withValues(alpha: flood),
    );
  }

  @override
  bool shouldRepaint(_TagPainter old) =>
      old.ringColor != ringColor || old.fill != fill;
}
