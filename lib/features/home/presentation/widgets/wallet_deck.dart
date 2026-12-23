import 'dart:async';
import 'dart:math' as math;
import 'dart:ui' show lerpDouble;

import 'package:flutter/semantics.dart';
import 'package:flutter/services.dart';
import 'package:flutter/widgets.dart';

import '../../../../core/graphics/color_mesh.dart';
import '../../../../core/layout/deck_metrics.dart';
import '../../../../core/motion/intro_timeline.dart';
import '../../domain/entities/wallet.dart';
import 'wallet_card.dart';
import 'wallet_tag.dart';

/// The stacked wallets. Swiping sends the front card around to the back.
///
/// The page light is part of the gesture: [backdrop] blends towards the next
/// wallet's colours as the finger moves.
class WalletDeck extends StatefulWidget {
  const WalletDeck({
    super.key,
    required this.wallets,
    required this.front,
    required this.hidden,
    required this.intro,
    required this.backdrop,
    required this.onFrontChanged,
    required this.onToggleHidden,
  });

  final List<Wallet> wallets;
  final int front;
  final bool hidden;
  final Animation<double> intro;
  final ValueNotifier<ColorMesh> backdrop;
  final ValueChanged<int> onFrontChanged;
  final VoidCallback onToggleHidden;

  @override
  State<WalletDeck> createState() => _WalletDeckState();
}

class _WalletDeckState extends State<WalletDeck>
    with SingleTickerProviderStateMixin {
  /// 0: at rest. 0.5: the front card is fully out to the side and changes
  /// depth. 1: it has settled at the back.
  late final AnimationController _shuffle = AnimationController(vsync: this)
    ..addListener(_blendBackdrop);

  /// How far out the card travels, as a fraction of its width.
  static const double _reach = 1.12;

  late int _front = widget.front;
  double _drag = 0;
  double _side = 1;
  double _width = 1;
  bool _settling = false;

  int get _next => (_front + 1) % widget.wallets.length;
  bool get _canShuffle => widget.wallets.length > 1;

  @override
  void didUpdateWidget(WalletDeck old) {
    super.didUpdateWidget(old);
    if (!_settling && widget.front != _front) {
      _front = widget.front;
      _blendBackdrop();
    }
  }

  @override
  void dispose() {
    _shuffle.dispose();
    super.dispose();
  }

  /// The rear card's journey to the front, 0..1.
  double get _promotion => Curves.easeInOutCubic.transform(
    (_shuffle.value / .72).clamp(0.0, 1.0),
  );

  void _blendBackdrop() {
    if (!_canShuffle) return;
    widget.backdrop.value = ColorMesh.lerp(
      widget.wallets[_front].kind.skin.backdrop,
      widget.wallets[_next].kind.skin.backdrop,
      _promotion,
    );
  }

  /// Picks up a card that is still springing back.
  void _onDragStart(DragStartDetails details) {
    if (_settling) return;
    _drag = _side * _width * _reach * math.sin(math.pi * _shuffle.value);
    _shuffle.stop();
  }

  void _onDragUpdate(DragUpdateDetails details) {
    if (_settling || !_canShuffle) return;
    _drag += details.delta.dx;
    if (_drag != 0) _side = _drag.sign;
    // Inverse of the travel curve, so the card stays under the finger.
    final travel = (_drag.abs() / (_width * _reach)).clamp(0.0, 1.0);
    _shuffle.value = math.asin(travel) / math.pi;
  }

  void _onDragEnd(DragEndDetails details) {
    if (_settling || !_canShuffle) return;
    final velocity = details.velocity.pixelsPerSecond.dx;
    final flungOut = velocity.abs() > 550 && velocity.sign == _side;
    final pulledFar = _drag.abs() > _width * .28 && velocity * _side > -300;
    if (flungOut || pulledFar) {
      _advance();
    } else {
      _shuffle.animateTo(
        0,
        duration: const Duration(milliseconds: 380),
        curve: Curves.easeOutCubic,
      );
    }
    _drag = 0;
  }

  void _onDragCancel() {
    if (_settling) return;
    _drag = 0;
    _shuffle.animateTo(0, duration: const Duration(milliseconds: 240));
  }

  Future<void> _advance() async {
    if (_settling || !_canShuffle) return;
    _settling = true;
    unawaited(HapticFeedback.lightImpact());
    final fromRest = _shuffle.value == 0;
    await _shuffle.animateTo(
      1,
      duration: Duration(milliseconds: fromRest ? 740 : 680),
      // After a drag the card is already moving, so it only needs to slow down.
      curve: fromRest
          ? Curves.easeInOutCubic
          : const Cubic(.3, .55, .35, 1),
    );
    if (!mounted) return;
    _front = _next;
    _settling = false;
    _shuffle.value = 0;
    widget.onFrontChanged(_front);
  }

  @override
  Widget build(BuildContext context) {
    return LayoutBuilder(
      builder: (context, constraints) {
        _width = constraints.maxWidth;
        final cardHeight = DeckMetrics.cardHeight(_width);
        return Semantics(
          container: true,
          customSemanticsActions: {
            if (_canShuffle)
              const CustomSemanticsAction(label: 'المحفظة التالية'): _advance,
          },
          child: GestureDetector(
            onHorizontalDragStart: _onDragStart,
            onHorizontalDragUpdate: _onDragUpdate,
            onHorizontalDragEnd: _onDragEnd,
            onHorizontalDragCancel: _onDragCancel,
            child: SizedBox(
              height: DeckMetrics.peek + cardHeight,
              child: AnimatedBuilder(
                animation: Listenable.merge([_shuffle, widget.intro]),
                builder: (context, _) => _buildStack(cardHeight),
              ),
            ),
          ),
        );
      },
    );
  }

  Widget _buildStack(double cardHeight) {
    final t = _shuffle.value;
    final front = _place(_front, _leavingPose(t), cardHeight, true);
    if (!_canShuffle) return Stack(clipBehavior: Clip.none, children: [front]);

    final rear = _place(_next, _arrivingPose(), cardHeight, false);
    return Stack(
      clipBehavior: Clip.none,
      // Depth changes while the leaving card is out of the way.
      children: t < .5 ? [rear, front] : [front, rear],
    );
  }

  _Pose _leavingPose(double t) {
    final swing = math.sin(math.pi * t);
    final tuck = Curves.easeInOut.transform(((t - .5) / .5).clamp(0.0, 1.0));
    return _Pose(
      dx: _side * _width * _reach * swing,
      dy: -DeckMetrics.peek * tuck,
      angle: _side * .055 * swing,
      scale: lerpDouble(1, DeckMetrics.rearScale, tuck)!,
      opacity: 1,
      tag: t < .5
          ? _TagPhase(
              ring: IntroTimeline.tagRing.on(widget.intro).value,
              label: IntroTimeline.tagLabel.on(widget.intro).value,
              fill: IntroTimeline.tagFill
                  .on(widget.intro, Curves.easeInOut)
                  .value,
            )
          : const _TagPhase(ring: 0, label: 0, fill: 0),
    );
  }

  _Pose _arrivingPose() {
    final intro = IntroTimeline.rearCard.on(widget.intro).value;
    final p = _promotion;
    double phase(double from, double to) =>
        ((p - from) / (to - from)).clamp(0.0, 1.0);
    return _Pose(
      dx: 0,
      dy: -DeckMetrics.peek * intro * (1 - p),
      angle: 0,
      scale: lerpDouble(DeckMetrics.rearScale, 1, p)!,
      opacity: (intro * 3).clamp(0.0, 1.0),
      tag: _TagPhase(
        ring: phase(.55, .8),
        label: phase(.65, .85),
        fill: phase(.75, 1),
      ),
    );
  }

  Widget _place(int index, _Pose pose, double cardHeight, bool isFront) {
    final wallet = widget.wallets[index];
    final page = widget.backdrop.value.colorAt(.1, .14);
    return Positioned(
      key: ValueKey(wallet.id),
      top: DeckMetrics.peek,
      left: 0,
      right: 0,
      height: cardHeight,
      child: Transform.translate(
        offset: Offset(pose.dx, pose.dy),
        child: Transform.rotate(
          angle: pose.angle,
          child: Transform.scale(
            scale: pose.scale,
            alignment: Alignment.topCenter,
            child: Opacity(
              opacity: pose.opacity,
              child: Stack(
                clipBehavior: Clip.none,
                children: [
                  Positioned.fill(
                    child: GestureDetector(
                      behavior: HitTestBehavior.opaque,
                      onTap: isFront ? null : _advance,
                      child: ExcludeSemantics(
                        excluding: !isFront,
                        child: IgnorePointer(
                          ignoring: !isFront,
                          // Lets the card move without repainting its mesh.
                          child: RepaintBoundary(
                            child: WalletCard(
                              wallet: wallet,
                              hidden: widget.hidden,
                              onToggleHidden: widget.onToggleHidden,
                              unfold: isFront
                                  ? IntroTimeline.unfold.on(widget.intro)
                                  : kAlwaysCompleteAnimation,
                            ),
                          ),
                        ),
                      ),
                    ),
                  ),
                  PositionedDirectional(
                    top: -6,
                    end: -3,
                    child: ExcludeSemantics(
                      excluding: !isFront,
                      child: WalletTag(
                        name: wallet.name,
                        ringColor: Color.lerp(
                          page,
                          const Color(0xFFFFFFFF),
                          .35,
                        )!,
                        ring: pose.tag.ring,
                        label: pose.tag.label,
                        fill: pose.tag.fill,
                      ),
                    ),
                  ),
                ],
              ),
            ),
          ),
        ),
      ),
    );
  }
}

class _Pose {
  const _Pose({
    required this.dx,
    required this.dy,
    required this.angle,
    required this.scale,
    required this.opacity,
    required this.tag,
  });

  final double dx;
  final double dy;
  final double angle;
  final double scale;
  final double opacity;
  final _TagPhase tag;
}

class _TagPhase {
  const _TagPhase({
    required this.ring,
    required this.label,
    required this.fill,
  });

  final double ring;
  final double label;
  final double fill;
}
