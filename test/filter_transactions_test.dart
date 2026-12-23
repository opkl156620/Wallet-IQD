import 'package:flutter_test/flutter_test.dart';
import 'package:wallet_iqd/features/home/domain/entities/wallet_transaction.dart';
import 'package:wallet_iqd/features/home/domain/usecases/filter_transactions.dart';

void main() {
  WalletTransaction transaction(String id, int amount, int day) =>
      WalletTransaction(
        id: id,
        title: id,
        category: TransactionCategory.transfer,
        amount: amount,
        date: DateTime(2026, 12, day),
      );

  final all = [
    transaction('old-spend', -10, 1),
    transaction('income', 50, 2),
    transaction('new-spend', -20, 3),
  ];

  List<String> ids(TransactionFilter filter) =>
      const FilterTransactions()(all, filter).map((t) => t.id).toList();

  test('orders newest first and splits by direction', () {
    expect(ids(TransactionFilter.all), ['new-spend', 'income', 'old-spend']);
    expect(ids(TransactionFilter.spending), ['new-spend', 'old-spend']);
    expect(ids(TransactionFilter.income), ['income']);
  });
}
