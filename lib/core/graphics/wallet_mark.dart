import 'package:flutter/widgets.dart';

/// The Wallet-IQD mark: a card with the wave cut through it, and a second
/// card behind it.
///
/// Drawn on a 48-unit grid. `ic_launcher_foreground.xml` and `splash_mark.xml` in
/// the Android resources hold the same paths; keep them in step.
class WalletMark extends StatelessWidget {
  const WalletMark({super.key, required this.size, required this.color});

  final double size;
  final Color color;

  @override
  Widget build(BuildContext context) =>
      CustomPaint(size: Size.square(size), painter: _MarkPainter(color));
}

class _MarkPainter extends CustomPainter {
  const _MarkPainter(this.color);

  final Color color;

  static final Path _path = Path()
    // Rear card.
    ..moveTo(12, 14.5)
    ..cubicTo(12, 11.5, 14.5, 9, 17.5, 9)
    ..lineTo(37.5, 9)
    ..cubicTo(41.1, 9, 44, 11.9, 44, 15.5)
    ..lineTo(44, 26.5)
    ..cubicTo(44, 29.5, 41.5, 32, 38.5, 32)
    ..lineTo(38.5, 23.5)
    ..cubicTo(38.5, 18.5, 34.5, 14.5, 29.5, 14.5)
    ..close()
    // Front card, above the wave.
    ..moveTo(4, 23.5)
    ..cubicTo(4, 19.9, 6.9, 17, 10.5, 17)
    ..lineTo(29.5, 17)
    ..cubicTo(33.1, 17, 36, 19.9, 36, 23.5)
    ..lineTo(36, 24.5)
    ..cubicTo(31, 30, 26.5, 31, 21, 29)
    ..cubicTo(15, 26.8, 10.5, 24.8, 4, 28)
    ..close()
    // Front card, below the wave.
    ..moveTo(4, 31.3)
    ..cubicTo(10.5, 28, 15, 30, 21, 32.3)
    ..cubicTo(26.5, 34.3, 31, 33, 36, 28)
    ..lineTo(36, 33.5)
    ..cubicTo(36, 37.1, 33.1, 40, 29.5, 40)
    ..lineTo(10.5, 40)
    ..cubicTo(6.9, 40, 4, 37.1, 4, 33.5)
    ..close();

  @override
  void paint(Canvas canvas, Size size) {
    canvas
      ..save()
      ..scale(size.width / 48, size.height / 48)
      ..drawPath(_path, Paint()..color = color)
      ..restore();
  }

  @override
  bool shouldRepaint(_MarkPainter old) => old.color != color;
}
