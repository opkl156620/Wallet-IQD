import 'package:flutter/widgets.dart';

import '../../../../core/theme/app_theme.dart';

/// A round avatar lit from the upper left, like the wallet surfaces.
class GradientAvatar extends StatelessWidget {
  const GradientAvatar({
    super.key,
    required this.initial,
    required this.colors,
    required this.size,
  });

  final String initial;
  final List<Color> colors;
  final double size;

  @override
  Widget build(BuildContext context) => Container(
    width: size,
    height: size,
    alignment: Alignment.center,
    decoration: BoxDecoration(
      shape: BoxShape.circle,
      gradient: LinearGradient(
        begin: Alignment.topLeft,
        end: Alignment.bottomRight,
        colors: colors,
        stops: const [.05, .85],
      ),
    ),
    child: ExcludeSemantics(
      child: Text(
        initial,
        textScaler: TextScaler.noScaling,
        style: AppText.body.copyWith(
          fontSize: size * .42,
          fontWeight: FontWeight.w700,
          color: const Color(0xFFFFFFFF),
        ),
      ),
    ),
  );
}
