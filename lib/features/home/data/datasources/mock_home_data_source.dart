import 'home_data_source.dart';

/// Phase 1 data. Nothing here talks to a network.
class MockHomeDataSource implements HomeDataSource {
  const MockHomeDataSource({this.now = DateTime.now});

  final DateTime Function() now;

  @override
  Future<Map<String, Object?>> fetchOverview() async {
    await Future<void>.delayed(const Duration(milliseconds: 250));
    final today = now();
    String ago(Duration age) => today.subtract(age).toIso8601String();

    return {
      'user_name': 'يعقوب',
      'has_unread_alerts': true,
      'wallets': [
        {
          'id': 'w-main',
          'kind': 'main',
          'name': 'الرئيسية',
          'holder': 'يعقوب',
          'last_four': '7306',
          'expiry': '03/30',
          'balance': 1250000,
        },
        {
          'id': 'w-savings',
          'kind': 'savings',
          'name': 'التوفير',
          'holder': 'يعقوب',
          'last_four': '4821',
          'expiry': '08/29',
          'balance': 480000,
        },
      ],
      'contacts': [
        {'id': 'c-1', 'name': 'مريم'},
        {'id': 'c-2', 'name': 'زينب'},
        {'id': 'c-3', 'name': 'علي'},
        {'id': 'c-4', 'name': 'عمر'},
        {'id': 'c-5', 'name': 'نور'},
        {'id': 'c-6', 'name': 'حسين'},
        {'id': 'c-7', 'name': 'سارة'},
      ],
      'transactions': [
        {
          'id': 't-1',
          'title': 'تسوق',
          'category': 'shopping',
          'amount': -125000,
          'date': ago(const Duration(minutes: 35)),
        },
        {
          'id': 't-2',
          'title': 'تحويل من مريم',
          'category': 'transfer',
          'amount': 50000,
          'date': ago(const Duration(hours: 2, minutes: 10)),
        },
        {
          'id': 't-3',
          'title': 'مقهى',
          'category': 'cafe',
          'amount': -6500,
          'date': ago(const Duration(hours: 3, minutes: 5)),
        },
        {
          'id': 't-4',
          'title': 'الراتب',
          'category': 'salary',
          'amount': 850000,
          'date': ago(const Duration(days: 1, hours: 1)),
        },
        {
          'id': 't-5',
          'title': 'فاتورة الكهرباء',
          'category': 'utilities',
          'amount': -42000,
          'date': ago(const Duration(days: 1, hours: 3, minutes: 20)),
        },
      ],
    };
  }
}
