import 'package:flutter_test/flutter_test.dart';
import 'package:wallet_iqd/core/utils/iqd_format.dart';

void main() {
  test('groups thousands', () {
    expect(formatIqd(0), '0');
    expect(formatIqd(950), '950');
    expect(formatIqd(6500), '6,500');
    expect(formatIqd(1250000), '1,250,000');
  });

  test('signs money moving in and out', () {
    expect(formatSignedIqd(50000), '+50,000');
    expect(formatSignedIqd(-125000), '\u2212125,000');
  });
}
