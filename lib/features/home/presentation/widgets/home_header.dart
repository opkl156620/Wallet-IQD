import 'package:material_ui/material_ui.dart';

import '../../../../core/layout/deck_metrics.dart';
import '../../../../core/motion/intro_timeline.dart';
import '../../../../core/motion/reveals.dart';
import '../../../../core/theme/app_colors.dart';
import '../../../../core/theme/app_theme.dart';
import '../../../../core/widgets/pressable.dart';
import 'gradient_avatar.dart';

class HomeHeader extends StatelessWidget {
  const HomeHeader({
    super.key,
    required this.intro,
    required this.greeting,
    required this.userName,
    required this.hasUnreadAlerts,
    required this.onAlerts,
  });

  final Animation<double> intro;
  final String greeting;
  final String userName;
  final bool hasUnreadAlerts;
  final VoidCallback onAlerts;

  @override
  Widget build(BuildContext context) {
    return SizedBox(
      height: DeckMetrics.headerHeight,
      child: Row(
        children: [
          GradientAvatar(
            initial: userName.isEmpty ? '' : userName.substring(0, 1),
            colors: AppColors.blue,
            size: 40,
          ),
          const SizedBox(width: 11),
          Expanded(
            child: FittedBox(
              fit: BoxFit.scaleDown,
              alignment: AlignmentDirectional.centerStart,
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  WipeReveal(
                    progress: IntroTimeline.greeting.on(intro),
                    child: Text(greeting, style: AppText.greeting),
                  ),
                  WipeReveal(
                    progress: IntroTimeline.name.on(intro),
                    child: Text(
                      userName,
                      style: AppText.name.copyWith(height: 1.2),
                    ),
                  ),
                ],
              ),
            ),
          ),
          PopReveal(
            progress: IntroTimeline.bell.on(intro),
            child: Pressable(
              label: hasUnreadAlerts ? 'الإشعارات، يوجد جديد' : 'الإشعارات',
              onTap: onAlerts,
              child: Container(
                width: 44,
                height: 44,
                alignment: Alignment.center,
                decoration: const BoxDecoration(
                  shape: BoxShape.circle,
                  color: AppColors.panel,
                ),
                child: Stack(
                  clipBehavior: Clip.none,
                  children: [
                    const Icon(
                      Icons.notifications_none_rounded,
                      size: 23,
                      color: AppColors.text,
                    ),
                    if (hasUnreadAlerts)
                      const PositionedDirectional(
                        top: 1,
                        end: 2,
                        child: DecoratedBox(
                          decoration: BoxDecoration(
                            color: AppColors.alert,
                            shape: BoxShape.circle,
                          ),
                          child: SizedBox.square(dimension: 7),
                        ),
                      ),
                  ],
                ),
              ),
            ),
          ),
        ],
      ),
    );
  }
}
