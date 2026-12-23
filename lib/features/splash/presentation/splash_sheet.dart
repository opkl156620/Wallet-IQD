import 'dart:ui' show lerpDouble;

import 'package:material_ui/material_ui.dart';

import '../../../core/graphics/wallet_surface.dart';
import '../../../core/layout/deck_metrics.dart';
import '../../../core/theme/wallet_skin.dart';
import '../../../core/widgets/brand_lockup.dart';

/// The splash visual: the first wallet card, grown to fill the screen.
///
/// [opening] lights the surface and writes the name. [fold] then shrinks the
/// sheet into the top strip of the home card, brand included, so the card can
/// open from exactly where the splash ended.
class SplashSheet extends StatelessWidget {
  const SplashSheet({super.key, required this.opening, required this.fold});

  final Animation<double> opening;
  final Animation<double> fold;

  /// Must match the mark in the system splash (`splash_mark.xml`).
  static const double systemMark = 72;

  static const double _mark = 44;

  double _step(double from, double to, Curve curve) =>
      Interval(from, to, curve: curve).transform(opening.value);

  @override
  Widget build(BuildContext context) {
    final topInset = MediaQuery.paddingOf(context).top;
    return LayoutBuilder(
      builder: (context, constraints) => AnimatedBuilder(
        animation: Listenable.merge([opening, fold]),
        builder: (context, _) => _build(constraints.biggest, topInset),
      ),
    );
  }

  Widget _build(Size screen, double topInset) {
    final f = fold.value;
    final card = DeckMetrics.frontCard(screen, topInset);
    final full = Offset.zero & screen;
    final strip = Rect.fromLTWH(
      card.left,
      card.top,
      card.width,
      DeckMetrics.strip,
    );

    final written = _step(.24, .56, Curves.easeInOutCubic);
    final scale =
        lerpDouble(systemMark / _mark, 1, written)! *
        lerpDouble(1, DeckMetrics.brandMark / _mark, f)!;

    // On the card, the brand follows the contactless symbol at the right edge.
    final symbol = Offset(
      card.right - DeckMetrics.inset - DeckMetrics.contactless / 2,
      card.top + DeckMetrics.inset + DeckMetrics.brandMark * .84 * 1.35 / 2,
    );
    final brandEdge = Offset(
      symbol.dx - DeckMetrics.contactless / 2 - DeckMetrics.brandGap,
      symbol.dy,
    );
    final anchor = Offset.lerp(full.center, brandEdge, f)!;
    final anchorX = lerpDouble(.5, 1, f)!;

    return Stack(
      children: [
        Positioned.fill(
          child: CustomPaint(
            painter: _SheetPainter(
              rect: Rect.lerp(full, card, f)!,
              waveRect: Rect.lerp(
                // Keeps the hairlines clear of the brand on a tall screen.
                Rect.fromLTWH(
                  0,
                  screen.height * .46,
                  screen.width,
                  screen.height * .5,
                ),
                card,
                f,
              )!,
              clip: RRect.fromRectAndRadius(
                Rect.lerp(full, strip, f)!,
                Radius.circular(DeckMetrics.radius * (f * 6).clamp(0, 1)),
              ),
              light: _step(0, .42, Curves.easeOutCubic),
              wave: _step(.08, .78, Curves.easeInOutCubic),
              glow: f,
            ),
          ),
        ),
        Positioned(
          left: anchor.dx,
          top: anchor.dy,
          child: FractionalTranslation(
            translation: Offset(-anchorX, -.5),
            child: Transform.scale(
              scale: scale,
              alignment: Alignment(anchorX * 2 - 1, 0),
              child: BrandLockup(markSize: _mark, wordmark: written),
            ),
          ),
        ),
        Positioned(
          left: symbol.dx - DeckMetrics.contactless / 2,
          top: symbol.dy - DeckMetrics.contactless / 2,
          child: Opacity(
            opacity: ((f - .7) / .3).clamp(0, 1),
            child: const Icon(
              Icons.contactless_outlined,
              size: DeckMetrics.contactless,
              color: Color(0xFFFFFFFF),
            ),
          ),
        ),
      ],
    );
  }
}

class _SheetPainter extends CustomPainter {
  const _SheetPainter({
    required this.rect,
    required this.waveRect,
    required this.clip,
    required this.light,
    required this.wave,
    required this.glow,
  });

  final Rect rect;
  final Rect waveRect;
  final RRect clip;
  final double light;
  final double wave;
  final double glow;

  @override
  void paint(Canvas canvas, Size size) => paintWalletSurface(
    canvas,
    skin: WalletSkin.green,
    rect: rect,
    waveRect: waveRect,
    clip: clip,
    light: light,
    wave: wave,
    glow: glow,
  );

  @override
  bool shouldRepaint(_SheetPainter old) =>
      old.rect != rect ||
      old.waveRect != waveRect ||
      old.clip != clip ||
      old.light != light ||
      old.wave != wave ||
      old.glow != glow;
}

/// Plays the fold on top of the arriving home shell.
class SplashHandoff extends StatelessWidget {
  const SplashHandoff({
    super.key,
    required this.animation,
    required this.child,
  });

  final Animation<double> animation;
  final Widget child;

  @override
  Widget build(BuildContext context) => Stack(
    fit: StackFit.expand,
    children: [
      child,
      AnimatedBuilder(
        animation: animation,
        builder: (context, sheet) =>
            animation.isCompleted ? const SizedBox.shrink() : sheet!,
        child: IgnorePointer(
          child: SplashSheet(
            opening: kAlwaysCompleteAnimation,
            fold: animation.drive(CurveTween(curve: Curves.easeInOutCubic)),
          ),
        ),
      ),
    ],
  );
}
