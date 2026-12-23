import 'package:flutter/widgets.dart';

import '../../../../core/motion/intro_timeline.dart';
import '../../../../core/motion/reveals.dart';
import '../../../../core/theme/app_theme.dart';
import '../../../../core/widgets/pressable.dart';

class SectionHeader extends StatelessWidget {
  const SectionHeader({
    super.key,
    required this.intro,
    required this.title,
    required this.titleBeat,
    required this.link,
    required this.linkBeat,
    required this.onLink,
  });

  final Animation<double> intro;
  final String title;
  final Beat titleBeat;
  final String link;
  final Beat linkBeat;
  final VoidCallback onLink;

  @override
  Widget build(BuildContext context) => Padding(
    padding: const EdgeInsetsDirectional.only(start: 5),
    child: Row(
      children: [
        Expanded(
          child: Align(
            alignment: AlignmentDirectional.centerStart,
            child: WipeReveal(
              progress: titleBeat.on(intro),
              child: Semantics(
                header: true,
                child: Text(title, style: AppText.section),
              ),
            ),
          ),
        ),
        Pressable(
          onTap: onLink,
          child: Padding(
            // Grows the tap target without moving the text off the margin.
            padding: const EdgeInsetsDirectional.fromSTEB(16, 14, 5, 14),
            child: WipeReveal(
              progress: linkBeat.on(intro),
              child: Text(link, style: AppText.link),
            ),
          ),
        ),
      ],
    ),
  );
}
