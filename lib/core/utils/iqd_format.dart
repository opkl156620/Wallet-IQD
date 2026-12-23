/// The dinar sign as written after an amount.
const iqdSymbol = 'د.ع';

/// Groups thousands: 1250000 becomes 1,250,000.
///
/// Dinar prices carry no fils in daily use, so amounts are whole numbers.
String formatIqd(int amount) => amount.abs().toString().replaceAllMapped(
  RegExp(r'(\d)(?=(\d{3})+$)'),
  (match) => '${match[1]},',
);

/// Like [formatIqd] with a leading sign, for money moving in or out.
String formatSignedIqd(int amount) =>
    '${amount < 0 ? '\u2212' : '+'}${formatIqd(amount)}';
