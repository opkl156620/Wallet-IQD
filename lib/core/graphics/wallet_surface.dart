import 'dart:ui' as ui;

import 'package:flutter/widgets.dart';

import '../layout/deck_metrics.dart';
import '../theme/wallet_skin.dart';
import 'color_mesh.dart';

/// Paints the wallet material: glow, colour mesh, hairline waves, rim light.
///
/// [rect] is the full card. [clip] is the part currently visible, which lets
/// the splash sheet and the unfolding card share one continuous surface.
/// [light] blooms the mesh out of the flat base colour, and [wave] draws the
/// hairlines from start to end inside [waveRect], or the whole card.
void paintWalletSurface(
  Canvas canvas, {
  required WalletSkin skin,
  required Rect rect,
  required RRect clip,
  double light = 1,
  double wave = 1,
  double glow = 1,
  Rect? waveRect,
}) {
  if (clip.height <= 0 || clip.width <= 0) return;

  if (glow > 0) {
    canvas.drawRRect(
      clip.shift(const Offset(0, 12)).deflate(8),
      Paint()
        ..color = skin.deep.withValues(alpha: .30 * glow)
        ..maskFilter = const MaskFilter.blur(BlurStyle.normal, 16),
    );
  }

  canvas
    ..save()
    ..clipRRect(clip);
  drawMesh(canvas, _surfaceVertices(skin), rect);
  if (light < 1) {
    canvas.drawRect(
      rect,
      Paint()..color = skin.base.withValues(alpha: 1 - light),
    );
  }
  if (wave > 0) _paintWaves(canvas, waveRect ?? rect, wave);
  canvas.restore();

  if (glow > 0) _paintRim(canvas, clip, glow);
}

final _verticesCache = Expando<ui.Vertices>();

ui.Vertices _surfaceVertices(WalletSkin skin) =>
    _verticesCache[skin] ??= skin.surface.tessellate();

/// The upper hairline, traced from the design reference in card fractions.
const _wavePoints = [
  Offset(0, .565),
  Offset(.09, .505),
  Offset(.185, .490),
  Offset(.31, .513),
  Offset(.45, .562),
  Offset(.60, .589),
  Offset(.73, .565),
  Offset(.86, .488),
  Offset(1, .335),
];

const _waveCount = 3;
const _waveSpacing = .051;

void _paintWaves(Canvas canvas, Rect rect, double progress) {
  final paint = Paint()
    ..style = PaintingStyle.stroke
    ..strokeWidth = 1.1
    ..strokeCap = StrokeCap.round
    ..shader = const LinearGradient(
      colors: [Color(0x1FFFFFFF), Color(0x52FFFFFF), Color(0x6BFFFFFF)],
      stops: [0, .4, 1],
    ).createShader(rect);

  for (var line = 0; line < _waveCount; line++) {
    Offset at(int i) {
      final p = _wavePoints[i.clamp(0, _wavePoints.length - 1)];
      // The three lines converge towards the trailing edge.
      final gather = 1 - .3 * ((p.dx - .7) / .3).clamp(0.0, 1.0);
      return Offset(
        rect.left + p.dx * rect.width,
        rect.top + (p.dy + _waveSpacing * line * gather) * rect.height,
      );
    }

    final path = Path()..moveTo(at(0).dx, at(0).dy);
    for (var i = 0; i < _wavePoints.length - 1; i++) {
      final c1 = at(i) + (at(i + 1) - at(i - 1)) / 6;
      final c2 = at(i + 1) - (at(i + 2) - at(i)) / 6;
      final end = at(i + 1);
      path.cubicTo(c1.dx, c1.dy, c2.dx, c2.dy, end.dx, end.dy);
    }

    if (progress >= 1) {
      canvas.drawPath(path, paint);
    } else {
      final metric = path.computeMetrics().first;
      canvas.drawPath(metric.extractPath(0, metric.length * progress), paint);
    }
  }
}

void _paintRim(Canvas canvas, RRect clip, double strength) {
  canvas.drawRRect(
    clip.deflate(.6),
    Paint()
      ..style = PaintingStyle.stroke
      ..strokeWidth = 1.2
      ..shader = LinearGradient(
        begin: Alignment.topLeft,
        end: Alignment.bottomRight,
        colors: [
          const Color(0xFFFFFFFF).withValues(alpha: .38 * strength),
          const Color(0xFFFFFFFF).withValues(alpha: .04 * strength),
          const Color(0xFFFFFFFF).withValues(alpha: .30 * strength),
        ],
        stops: const [0, .5, 1],
      ).createShader(clip.outerRect),
  );
}

/// A card surface that can be folded down to a strip at its top edge.
class WalletSurfacePainter extends CustomPainter {
  const WalletSurfacePainter({required this.skin, this.unfold = 1});

  final WalletSkin skin;

  /// 0 shows only the top strip, 1 shows the whole card.
  final double unfold;

  static RRect clipFor(Size size, double unfold) => RRect.fromRectAndRadius(
    Rect.fromLTWH(
      0,
      0,
      size.width,
      ui.lerpDouble(DeckMetrics.strip, size.height, unfold)!,
    ),
    const Radius.circular(DeckMetrics.radius),
  );

  @override
  void paint(Canvas canvas, Size size) => paintWalletSurface(
    canvas,
    skin: skin,
    rect: Offset.zero & size,
    clip: clipFor(size, unfold),
  );

  @override
  bool shouldRepaint(WalletSurfacePainter old) =>
      old.skin != skin || old.unfold != unfold;
}
