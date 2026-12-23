enum TransactionCategory { shopping, transfer, cafe, salary, utilities }

class WalletTransaction {
  const WalletTransaction({
    required this.id,
    required this.title,
    required this.category,
    required this.amount,
    required this.date,
  });

  final String id;
  final String title;
  final TransactionCategory category;

  /// Whole Iraqi dinars. Negative when money leaves the wallet.
  final int amount;
  final DateTime date;

  bool get isIncome => amount > 0;
}
