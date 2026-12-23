import 'dart:ui' show lerpDouble;

import 'package:material_ui/material_ui.dart';

import '../../../../core/motion/intro_timeline.dart';
import '../../../../core/motion/reveals.dart';
import '../../../../core/theme/app_colors.dart';
import '../../../../core/theme/app_theme.dart';
import '../../../../core/widgets/pressable.dart';

enum QuickAction {
  send('إرسال', Icons.arrow_upward_rounded),
  receive('استلام', Icons.arrow_downward_rounded),
  topUp('شحن', Icons.add_rounded),
  withdraw('سحب', Icons.payments_outlined);

  const QuickAction(this.label, this.icon);

  final String label;
  final IconData icon;
}

/// Four dark pills that enter as a single bar, split in two, then in four.
class QuickActionBar extends StatelessWidget {
  const QuickActionBar({
    super.key,
    required this.intro,
    required this.onAction,
  });

  final Animation<double> intro;
  final ValueChanged<QuickAction> onAction;

  static const double _height = 42;
  static const double _tile = 30;
  static const double _tileInset = 6;
  static const double _gap = 7;

  /// Space around the label inside a pill, besides the tile.
  static const double _padding = 14;

  /// When the seam after each pill opens.
  static const _seams = [
    IntroTimeline.secondSplit,
    IntroTimeline.firstSplit,
    IntroTimeline.secondSplit,
  ];

  static const _tiles = [
    IntroTimeline.actionBar,
    IntroTimeline.secondSplit,
    IntroTimeline.firstSplit,
    IntroTimeline.secondSplit,
  ];

  /// Shares the row by label length so short words do not waste space.
  List<double> _pillWidths(BuildContext context, double total) {
    final painter = TextPainter(
      textDirection: Directionality.of(context),
      textScaler: MediaQuery.textScalerOf(context),
    );
    final natural = [
      for (final action in QuickAction.values)
        (painter
                  ..text = TextSpan(text: action.label, style: AppText.pill)
                  ..layout())
                .width +
            _tile +
            _tileInset +
            _padding,
    ];
    painter.dispose();
    final free = total - _gap * (natural.length - 1);
    final spare = free - natural.fold(0.0, (sum, w) => sum + w);
    return [
      for (final width in natural)
        spare >= 0
            ? width + spare / natural.length
            : width * free / (free - spare),
    ];
  }

  @override
  Widget build(BuildContext context) {
    return SizedBox(
      // Taller than the pills so each one keeps a 48 px touch target.
      height: _height + 6,
      child: LayoutBuilder(
        builder: (context, constraints) {
          final widths = _pillWidths(context, constraints.maxWidth);
          return AnimatedBuilder(
            animation: intro,
            builder: (context, _) {
              final grown = IntroTimeline.actionBar.on(intro).value;
              if (grown == 0) return const SizedBox.expand();
              return ClipRRect(
                clipper: _GrowClipper(grown, Directionality.of(context)),
                child: Stack(children: _pills(widths)),
              );
            },
          );
        },
      ),
    );
  }

  List<Widget> _pills(List<double> widths) {
    final open = [
      for (final seam in _seams) seam.on(intro, Curves.easeInOutCubic).value,
    ];
    final pills = <Widget>[];
    var start = 0.0;
    for (var i = 0; i < widths.length; i++) {
      final before = i == 0 ? 1.0 : open[i - 1];
      final after = i == widths.length - 1 ? 1.0 : open[i];
      // A closed seam overlaps by a hair so no light leaks through the bar.
      double bridge(double seam) => seam >= 1 ? 0 : _gap / 2 * (1 - seam) + .5;
      final action = QuickAction.values[i];
      pills.add(
        PositionedDirectional(
          start: start - bridge(before),
          top: 0,
          bottom: 0,
          width: widths[i] + bridge(before) + bridge(after),
          child: Pressable(
            label: action.label,
            onTap: () => onAction(action),
            child: Center(
              child: Container(
                height: _height,
                decoration: BoxDecoration(
                  color: AppColors.ink,
                  borderRadius: BorderRadiusDirectional.horizontal(
                    start: Radius.circular(_height / 2 * before),
                    end: Radius.circular(_height / 2 * after),
                  ),
                ),
                padding: const EdgeInsetsDirectional.only(start: _tileInset),
                child: Row(
                  children: [
                    PopReveal(
                      progress: _tiles[i].on(intro),
                      child: Container(
                        width: _tile,
                        height: _tile,
                        decoration: BoxDecoration(
                          color: AppColors.tile,
                          borderRadius: BorderRadius.circular(11),
                        ),
                        child: Icon(
                          action.icon,
                          size: 19,
                          color: AppColors.text,
                        ),
                      ),
                    ),
                    Expanded(
                      child: Padding(
                        padding: const EdgeInsetsDirectional.only(
                          start: 5,
                          end: 8,
                        ),
                        child: FittedBox(
                          fit: BoxFit.scaleDown,
                          child: WipeReveal(
                            progress: IntroTimeline.actionLabel
                                .stagger(i, 90)
                                .on(intro),
                            child: Text(action.label, style: AppText.pill),
                          ),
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
      start += widths[i] + _gap;
    }
    return pills;
  }
}

/// Lets the bar extend from its reading start.
class _GrowClipper extends CustomClipper<RRect> {
  const _GrowClipper(this.progress, this.direction);

  final double progress;
  final TextDirection direction;

  @override
  RRect getClip(Size size) {
    final full = Offset.zero & size;
    if (progress >= 1) return RRect.fromRectXY(full.inflate(8), 0, 0);
    const height = QuickActionBar._height;
    final width = lerpDouble(height, size.width, progress)!;
    return RRect.fromRectAndRadius(
      Rect.fromLTWH(
        direction == TextDirection.rtl ? size.width - width : 0,
        (size.height - height) / 2,
        width,
        height,
      ),
      const Radius.circular(height / 2),
    );
  }

  @override
  bool shouldReclip(_GrowClipper old) => old.progress != progress;
}
