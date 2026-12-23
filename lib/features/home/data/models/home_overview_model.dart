import '../../domain/entities/contact.dart';
import '../../domain/entities/home_overview.dart';
import '../../domain/entities/wallet.dart';
import '../../domain/entities/wallet_transaction.dart';

typedef Json = Map<String, Object?>;

/// Turns the raw home payload into domain entities.
abstract final class HomeOverviewModel {
  static HomeOverview fromJson(Json json) => HomeOverview(
    userName: json['user_name']! as String,
    hasUnreadAlerts: json['has_unread_alerts']! as bool,
    wallets: _list(json['wallets'], _wallet),
    contacts: _list(json['contacts'], _contact),
    transactions: _list(json['transactions'], _transaction),
  );

  static List<T> _list<T>(Object? value, T Function(Json) parse) => [
    for (final item in value! as List<Object?>) parse(item! as Json),
  ];

  static Wallet _wallet(Json json) => Wallet(
    id: json['id']! as String,
    kind: WalletKind.values.byName(json['kind']! as String),
    name: json['name']! as String,
    holder: json['holder']! as String,
    lastFour: json['last_four']! as String,
    expiry: json['expiry']! as String,
    balance: json['balance']! as int,
  );

  static Contact _contact(Json json) =>
      Contact(id: json['id']! as String, name: json['name']! as String);

  static WalletTransaction _transaction(Json json) => WalletTransaction(
    id: json['id']! as String,
    title: json['title']! as String,
    category: TransactionCategory.values.byName(json['category']! as String),
    amount: json['amount']! as int,
    date: DateTime.parse(json['date']! as String),
  );
}
