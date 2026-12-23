import 'dart:math' as math;

import 'package:material_ui/material_ui.dart';

import '../../../core/layout/deck_metrics.dart';
import '../../../core/theme/app_colors.dart';
import '../../../core/widgets/pressable.dart';

enum NavTab {
  home('الرئيسية', Icons.home_rounded),
  cards('البطاقات', Icons.credit_card_rounded),
  insights('الإحصائيات', Icons.insert_chart_rounded),
  profile('حسابي', Icons.person_rounded);

  const NavTab(this.label, this.icon);

  final String label;
  final IconData icon;
}

/// The dark pill that floats over every tab.
class FloatingNavBar extends StatelessWidget {
  const FloatingNavBar({
    super.key,
    required this.current,
    required this.onSelected,
  });

  final NavTab current;
  final ValueChanged<NavTab> onSelected;

  static const double _height = 60;
  static const double _side = 26;
  static const double _bottom = 14;

  /// Distance from the screen edge to the top of the bar.
  static double clearance(BuildContext context) =>
      _height + _bottom + MediaQuery.paddingOf(context).bottom;

  @override
  Widget build(BuildContext context) {
    final screen = MediaQuery.sizeOf(context).width;
    final width = DeckMetrics.contentWidth(screen) - _side * 2;
    final slot = width / NavTab.values.length;
    const dot = 5.0;

    return Padding(
      padding: EdgeInsets.only(
        bottom: _bottom + math.max(0, MediaQuery.paddingOf(context).bottom),
      ),
      child: Container(
        width: width,
        height: _height,
        decoration: BoxDecoration(
          borderRadius: BorderRadius.circular(21),
          gradient: const LinearGradient(
            begin: Alignment.topCenter,
            end: Alignment.bottomCenter,
            colors: [AppColors.inkRaised, AppColors.ink],
          ),
          boxShadow: const [
            BoxShadow(
              color: Color(0x3D111A24),
              blurRadius: 24,
              offset: Offset(0, 10),
            ),
          ],
        ),
        child: Stack(
          children: [
            AnimatedPositionedDirectional(
              duration: const Duration(milliseconds: 380),
              curve: Curves.easeOutCubic,
              start: slot * current.index + (slot - dot) / 2,
              bottom: 11,
              child: const DecoratedBox(
                decoration: BoxDecoration(
                  color: AppColors.onInk,
                  shape: BoxShape.circle,
                ),
                child: SizedBox.square(dimension: dot),
              ),
            ),
            Positioned.fill(
              child: Row(
                children: [
                  for (final tab in NavTab.values)
                    Expanded(
                      child: Pressable(
                        label: tab.label,
                        selected: tab == current,
                        onTap: () => onSelected(tab),
                        child: _NavIcon(tab.icon, active: tab == current),
                      ),
                    ),
                ],
              ),
            ),
          ],
        ),
      ),
    );
  }
}

class _NavIcon extends StatelessWidget {
  const _NavIcon(this.icon, {required this.active});

  final IconData icon;
  final bool active;

  @override
  Widget build(BuildContext context) => TweenAnimationBuilder<double>(
    tween: Tween(end: active ? 1 : 0),
    duration: const Duration(milliseconds: 300),
    curve: Curves.easeOutCubic,
    builder: (context, t, _) => Center(
      child: Transform.translate(
        // Makes room for the dot under the active icon.
        offset: Offset(0, -4 * t),
        child: Icon(
          icon,
          size: 25 + 2 * t,
          color: Color.lerp(AppColors.onInkMuted, AppColors.onInk, t),
        ),
      ),
    ),
  );
}
