import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../data/datasources/home_data_source.dart';
import '../../data/datasources/mock_home_data_source.dart';
import '../../data/repositories/home_repository_impl.dart';
import '../../domain/entities/home_overview.dart';
import '../../domain/entities/wallet_transaction.dart';
import '../../domain/repositories/home_repository.dart';
import '../../domain/usecases/filter_transactions.dart';
import '../../domain/usecases/get_home_overview.dart';

/// The clock behind greetings and day groups. Tests replace it.
final nowProvider = Provider<DateTime Function()>((ref) => DateTime.now);

final homeDataSourceProvider = Provider<HomeDataSource>(
  (ref) => MockHomeDataSource(now: ref.watch(nowProvider)),
);

final homeRepositoryProvider = Provider<HomeRepository>(
  (ref) => HomeRepositoryImpl(ref.watch(homeDataSourceProvider)),
);

final homeOverviewProvider = FutureProvider<HomeOverview>(
  (ref) => GetHomeOverview(ref.watch(homeRepositoryProvider)).call(),
);

/// Whether balances are masked with dots.
final balanceHiddenProvider = NotifierProvider<BalanceHidden, bool>(
  BalanceHidden.new,
);

class BalanceHidden extends Notifier<bool> {
  @override
  bool build() => false;

  void toggle() => state = !state;
}

/// Which wallet is at the front of the deck.
final frontWalletProvider = NotifierProvider<FrontWallet, int>(FrontWallet.new);

class FrontWallet extends Notifier<int> {
  @override
  int build() => 0;

  void show(int index) => state = index;
}

final transactionFilterProvider =
    NotifierProvider<SelectedTransactionFilter, TransactionFilter>(
      SelectedTransactionFilter.new,
    );

class SelectedTransactionFilter extends Notifier<TransactionFilter> {
  @override
  TransactionFilter build() => TransactionFilter.all;

  void select(TransactionFilter filter) => state = filter;
}

final visibleTransactionsProvider = Provider<List<WalletTransaction>>((ref) {
  final overview = ref.watch(homeOverviewProvider).value;
  if (overview == null) return const [];
  return const FilterTransactions()(
    overview.transactions,
    ref.watch(transactionFilterProvider),
  );
});
