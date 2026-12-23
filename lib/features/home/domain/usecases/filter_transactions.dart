import '../entities/wallet_transaction.dart';

enum TransactionFilter { all, spending, income }

class FilterTransactions {
  const FilterTransactions();

  /// Returns the matching transactions, newest first.
  List<WalletTransaction> call(
    List<WalletTransaction> transactions,
    TransactionFilter filter,
  ) {
    return transactions
        .where(
          (t) => switch (filter) {
            TransactionFilter.all => true,
            TransactionFilter.spending => !t.isIncome,
            TransactionFilter.income => t.isIncome,
          },
        )
        .toList()
      ..sort((a, b) => b.date.compareTo(a.date));
  }
}
