import 'package:flutter/widgets.dart';

/// Uncovers [child] from its reading start, like text being typed.
///
/// Clipping keeps Arabic letters joined. Revealing one character at a time
/// would reshape the word on every step.
class WipeReveal extends StatelessWidget {
  const WipeReveal({super.key, required this.progress, required this.child});

  final Animation<double> progress;
  final Widget child;

  @override
  Widget build(BuildContext context) => ClipRect(
    clipper: _WipeClipper(progress, Directionality.of(context)),
    child: child,
  );
}

class _WipeClipper extends CustomClipper<Rect> {
  _WipeClipper(this.progress, this.direction) : super(reclip: progress);

  final Animation<double> progress;
  final TextDirection direction;

  /// Room for marks and descenders that paint outside the line box.
  static const double _bleed = 8;

  @override
  Rect getClip(Size size) {
    final t = progress.value;
    if (t <= 0) return Rect.zero;
    final full = (Offset.zero & size).inflate(_bleed);
    if (t >= 1) return full;
    final width = full.width * t;
    return direction == TextDirection.rtl
        ? Rect.fromLTRB(full.right - width, full.top, full.right, full.bottom)
        : Rect.fromLTWH(full.left, full.top, width, full.height);
  }

  @override
  bool shouldReclip(_WipeClipper old) =>
      old.progress != progress || old.direction != direction;
}

/// Fades [child] in while it grows from [from] to full size.
class PopReveal extends StatelessWidget {
  const PopReveal({
    super.key,
    required this.progress,
    required this.child,
    this.from = .72,
  });

  final Animation<double> progress;
  final Widget child;
  final double from;

  @override
  Widget build(BuildContext context) => FadeTransition(
    opacity: progress,
    child: ScaleTransition(
      scale: progress.drive(
        Tween(
          begin: from,
          end: 1.0,
        ).chain(CurveTween(curve: Curves.easeOutBack)),
      ),
      child: child,
    ),
  );
}

/// Fades [child] in while it settles upwards by [distance].
class RiseReveal extends StatelessWidget {
  const RiseReveal({
    super.key,
    required this.progress,
    required this.child,
    this.distance = 14,
  });

  final Animation<double> progress;
  final Widget child;
  final double distance;

  @override
  Widget build(BuildContext context) => FadeTransition(
    opacity: progress,
    child: AnimatedBuilder(
      animation: progress,
      builder: (context, child) => Transform.translate(
        offset: Offset(0, distance * (1 - progress.value)),
        child: child,
      ),
      child: child,
    ),
  );
}
