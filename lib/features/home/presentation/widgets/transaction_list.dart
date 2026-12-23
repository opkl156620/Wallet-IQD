import 'package:material_ui/material_ui.dart';

import '../../../../core/motion/intro_timeline.dart';
import '../../../../core/motion/reveals.dart';
import '../../../../core/theme/app_colors.dart';
import '../../../../core/theme/app_theme.dart';
import '../../../../core/utils/iqd_format.dart';
import '../../domain/entities/wallet_transaction.dart';

/// Transactions grouped by day, on translucent panels.
class TransactionList extends StatelessWidget {
  const TransactionList({
    super.key,
    required this.intro,
    required this.transactions,
    required this.now,
  });

  final Animation<double> intro;
  final List<WalletTransaction> transactions;
  final DateTime now;

  String _dayLabel(DateTime date) {
    final days = DateTime.utc(
      now.year,
      now.month,
      now.day,
    ).difference(DateTime.utc(date.year, date.month, date.day)).inDays;
    return switch (days) {
      <= 0 => 'اليوم',
      1 => 'أمس',
      _ => 'سابقاً',
    };
  }

  @override
  Widget build(BuildContext context) {
    final groups = <String, List<WalletTransaction>>{};
    for (final transaction in transactions) {
      groups.putIfAbsent(_dayLabel(transaction.date), () => []).add(transaction);
    }

    var index = 0;
    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        for (final MapEntry(key: day, value: items) in groups.entries) ...[
          Padding(
            padding: const EdgeInsetsDirectional.fromSTEB(5, 16, 5, 8),
            child: WipeReveal(
              progress: IntroTimeline.historyRow
                  .stagger(index, 120)
                  .on(intro),
              child: Text(day, style: AppText.caption),
            ),
          ),
          RiseReveal(
            progress: IntroTimeline.historyRow
                .stagger(index, 120)
                .on(intro),
            child: DecoratedBox(
              decoration: BoxDecoration(
                color: AppColors.panel,
                borderRadius: BorderRadius.circular(22),
              ),
              child: Padding(
                padding: const EdgeInsets.symmetric(vertical: 5),
                child: Column(
                  children: [
                    for (final item in items)
                      RiseReveal(
                        progress: IntroTimeline.historyRow
                            .stagger(index++, 120)
                            .on(intro),
                        child: _TransactionRow(item),
                      ),
                  ],
                ),
              ),
            ),
          ),
        ],
      ],
    );
  }
}

class _TransactionRow extends StatelessWidget {
  const _TransactionRow(this.transaction);

  final WalletTransaction transaction;

  static String _time(DateTime date) {
    final hour = date.hour % 12 == 0 ? 12 : date.hour % 12;
    final minute = date.minute.toString().padLeft(2, '0');
    return '$hour:$minute ${date.hour < 12 ? 'ص' : 'م'}';
  }

  static (IconData, Color) _look(TransactionCategory category) =>
      switch (category) {
        TransactionCategory.shopping => (
          Icons.shopping_bag_rounded,
          AppColors.blue.last,
        ),
        TransactionCategory.transfer => (
          Icons.south_west_rounded,
          const Color(0xFF00A67F),
        ),
        TransactionCategory.cafe => (
          Icons.local_cafe_rounded,
          AppColors.pink.last,
        ),
        TransactionCategory.salary => (
          Icons.payments_rounded,
          const Color(0xFF00A67F),
        ),
        TransactionCategory.utilities => (
          Icons.bolt_rounded,
          AppColors.amber.last,
        ),
      };

  @override
  Widget build(BuildContext context) {
    final (icon, color) = _look(transaction.category);
    final amountColor = transaction.isIncome
        ? AppColors.positive
        : AppColors.text;
    return MergeSemantics(
      child: Padding(
        padding: const EdgeInsets.symmetric(horizontal: 14, vertical: 9),
        child: Row(
          children: [
            Container(
              width: 40,
              height: 40,
              decoration: BoxDecoration(color: color, shape: BoxShape.circle),
              child: Icon(icon, size: 20, color: const Color(0xFFFFFFFF)),
            ),
            const SizedBox(width: 12),
            Expanded(
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Text(
                    transaction.title,
                    maxLines: 1,
                    overflow: TextOverflow.ellipsis,
                    style: AppText.body,
                  ),
                  Text(_time(transaction.date), style: AppText.caption),
                ],
              ),
            ),
            const SizedBox(width: 10),
            Text(
              formatSignedIqd(transaction.amount),
              textDirection: TextDirection.ltr,
              style: AppText.body.copyWith(color: amountColor),
            ),
            const SizedBox(width: 4),
            Text(
              iqdSymbol,
              style: AppText.caption.copyWith(color: amountColor),
            ),
          ],
        ),
      ),
    );
  }
}
