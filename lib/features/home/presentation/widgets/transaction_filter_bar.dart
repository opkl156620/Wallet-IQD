import 'package:flutter/widgets.dart';

import '../../../../core/motion/intro_timeline.dart';
import '../../../../core/motion/reveals.dart';
import '../../../../core/theme/app_colors.dart';
import '../../../../core/theme/app_theme.dart';
import '../../domain/usecases/filter_transactions.dart';

class TransactionFilterBar extends StatelessWidget {
  const TransactionFilterBar({
    super.key,
    required this.intro,
    required this.selected,
    required this.onSelected,
  });

  final Animation<double> intro;
  final TransactionFilter selected;
  final ValueChanged<TransactionFilter> onSelected;

  static const Map<TransactionFilter, String> _labels = {
    TransactionFilter.all: 'الكل',
    TransactionFilter.spending: 'المصروفات',
    TransactionFilter.income: 'الدخل',
  };

  @override
  Widget build(BuildContext context) {
    return PopReveal(
      progress: IntroTimeline.filterTrack.on(intro),
      from: .97,
      child: Container(
        height: 46,
        padding: const EdgeInsets.all(3),
        decoration: BoxDecoration(
          color: AppColors.track,
          borderRadius: BorderRadius.circular(23),
        ),
        child: Stack(
          children: [
            AnimatedAlign(
              duration: const Duration(milliseconds: 360),
              curve: Curves.easeOutCubic,
              alignment: AlignmentDirectional(selected.index - 1.0, 0),
              child: FractionallySizedBox(
                widthFactor: 1 / _labels.length,
                heightFactor: 1,
                child: PopReveal(
                  progress: IntroTimeline.filterThumb.on(intro),
                  from: .85,
                  child: DecoratedBox(
                    decoration: BoxDecoration(
                      color: AppColors.thumb,
                      borderRadius: BorderRadius.circular(20),
                      boxShadow: const [
                        BoxShadow(
                          color: Color(0x1F1E2A22),
                          blurRadius: 8,
                          offset: Offset(0, 2),
                        ),
                      ],
                    ),
                  ),
                ),
              ),
            ),
            Positioned.fill(
              child: Row(
                children: [
                  for (final MapEntry(key: filter, value: label)
                      in _labels.entries)
                    Expanded(child: _segment(filter, label)),
                ],
              ),
            ),
          ],
        ),
      ),
    );
  }

  Widget _segment(TransactionFilter filter, String label) {
    final isSelected = filter == selected;
    return Semantics(
      button: true,
      selected: isSelected,
      child: GestureDetector(
        behavior: HitTestBehavior.opaque,
        onTap: () => onSelected(filter),
        child: Center(
          child: WipeReveal(
            progress: IntroTimeline.filterLabel
                .stagger(filter.index, 220)
                .on(intro),
            child: AnimatedDefaultTextStyle(
              duration: const Duration(milliseconds: 220),
              style: AppText.body.copyWith(
                fontSize: 14,
                color: isSelected ? AppColors.text : AppColors.textMuted,
              ),
              child: Text(label, maxLines: 1),
            ),
          ),
        ),
      ),
    );
  }
}
