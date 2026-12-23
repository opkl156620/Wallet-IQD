import 'contact.dart';
import 'wallet.dart';
import 'wallet_transaction.dart';

/// Everything the home screen shows on first load.
class HomeOverview {
  const HomeOverview({
    required this.userName,
    required this.hasUnreadAlerts,
    required this.wallets,
    required this.contacts,
    required this.transactions,
  });

  final String userName;
  final bool hasUnreadAlerts;
  final List<Wallet> wallets;
  final List<Contact> contacts;
  final List<WalletTransaction> transactions;
}
