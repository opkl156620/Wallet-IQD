import 'package:flutter/widgets.dart';

import '../../../../core/motion/intro_timeline.dart';
import '../../../../core/motion/reveals.dart';
import '../../../../core/theme/app_colors.dart';
import '../../../../core/theme/app_theme.dart';
import '../../../../core/widgets/pressable.dart';
import '../../domain/entities/contact.dart';
import 'gradient_avatar.dart';

class QuickTransfer extends StatelessWidget {
  const QuickTransfer({
    super.key,
    required this.intro,
    required this.contacts,
    required this.onContact,
  });

  final Animation<double> intro;
  final List<Contact> contacts;
  final ValueChanged<Contact> onContact;

  static const _palette = [
    AppColors.blue,
    AppColors.pink,
    AppColors.green,
    AppColors.amber,
  ];

  static const double _avatar = 48;

  @override
  Widget build(BuildContext context) {
    final nameHeight = MediaQuery.textScalerOf(context).scale(12.5) * 1.3;
    return PopReveal(
      progress: IntroTimeline.transferPanel.on(intro),
      from: .97,
      child: Container(
        height: 16 + _avatar + 7 + nameHeight + 16,
        clipBehavior: Clip.antiAlias,
        decoration: BoxDecoration(
          color: AppColors.panel,
          borderRadius: BorderRadius.circular(22),
        ),
        child: ListView.builder(
          scrollDirection: Axis.horizontal,
          padding: const EdgeInsets.symmetric(horizontal: 10),
          itemCount: contacts.length,
          itemBuilder: (context, i) => Pressable(
            label: 'تحويل إلى ${contacts[i].name}',
            onTap: () => onContact(contacts[i]),
            child: SizedBox(
              width: _avatar + 15,
              child: Column(
                children: [
                  const SizedBox(height: 16),
                  PopReveal(
                    progress: IntroTimeline.avatar.stagger(i, 45).on(intro),
                    child: GradientAvatar(
                      initial: contacts[i].initial,
                      colors: _palette[i % _palette.length],
                      size: _avatar,
                    ),
                  ),
                  const SizedBox(height: 7),
                  WipeReveal(
                    progress: IntroTimeline.avatarName.stagger(i, 45).on(intro),
                    child: Text(
                      contacts[i].name,
                      maxLines: 1,
                      style: AppText.caption,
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
