enum WalletKind { main, savings }

class Wallet {
  const Wallet({
    required this.id,
    required this.kind,
    required this.name,
    required this.holder,
    required this.lastFour,
    required this.expiry,
    required this.balance,
  });

  final String id;
  final WalletKind kind;
  final String name;
  final String holder;
  final String lastFour;
  final String expiry;

  /// Whole Iraqi dinars.
  final int balance;
}
