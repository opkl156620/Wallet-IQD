import 'package:material_ui/material_ui.dart';

import '../../../core/theme/app_colors.dart';
import '../../../core/theme/app_theme.dart';
import '../../../core/theme/wallet_skin.dart';
import '../../../core/widgets/backdrop.dart';
import 'floating_nav_bar.dart';

/// Stands in for the tabs that arrive after Phase 1.
class SoonScreen extends StatelessWidget {
  const SoonScreen({super.key, required this.tab});

  final NavTab tab;

  @override
  Widget build(BuildContext context) {
    return Stack(
      fit: StackFit.expand,
      children: [
        Backdrop.still(WalletSkin.green.backdrop),
        Padding(
          padding: EdgeInsets.only(bottom: FloatingNavBar.clearance(context)),
          child: Column(
            mainAxisAlignment: MainAxisAlignment.center,
            children: [
              Container(
                width: 64,
                height: 64,
                decoration: BoxDecoration(
                  color: AppColors.ink,
                  borderRadius: BorderRadius.circular(21),
                ),
                child: Icon(tab.icon, size: 28, color: AppColors.onInk),
              ),
              const SizedBox(height: 18),
              Text(tab.label, style: AppText.section.copyWith(fontSize: 21)),
              const SizedBox(height: 4),
              Text('قريباً', style: AppText.caption.copyWith(fontSize: 15)),
            ],
          ),
        ),
      ],
    );
  }
}
