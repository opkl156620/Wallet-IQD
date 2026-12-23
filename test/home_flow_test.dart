import 'package:flutter/widgets.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:wallet_iqd/core/theme/app_theme.dart';
import 'package:wallet_iqd/features/home/presentation/screens/home_screen.dart';
import 'package:wallet_iqd/features/home/presentation/widgets/wallet_deck.dart';
import 'package:wallet_iqd/features/splash/presentation/splash_screen.dart';

import 'support/app_harness.dart';

void main() {
  setUpAll(loadAppFonts);

  /// Where the card showing [balance] sits. The rear card is drawn smaller.
  double cardWidth(WidgetTester tester, String balance) =>
      tester.getRect(find.text(balance)).height;

  testWidgets('splash hands over to an Arabic right-to-left home', (
    tester,
  ) async {
    await pumpWalletApp(tester);
    expect(find.byType(SplashScreen), findsOneWidget);
    expect(find.byType(HomeScreen), findsNothing);

    await settleHome(tester);
    expect(find.byType(SplashScreen), findsNothing);
    expect(find.byType(HomeScreen), findsOneWidget);

    final balance = find.text('1,250,000');
    expect(balance, findsOneWidget);
    expect(Directionality.of(tester.element(balance)), TextDirection.rtl);
    expect(
      tester.widget<Text>(balance).style!.fontFamily,
      AppTheme.fontFamily,
    );

    // Reading order runs from the right edge.
    final x = [
      for (final label in ['إرسال', 'استلام', 'شحن', 'سحب'])
        tester.getCenter(find.text(label)).dx,
    ];
    expect(x, orderedEquals([...x]..sort((a, b) => b.compareTo(a))));
  });

  testWidgets('swiping sends the front wallet to the back', (tester) async {
    await pumpWalletApp(tester);
    await settleHome(tester);
    expect(
      cardWidth(tester, '1,250,000'),
      greaterThan(cardWidth(tester, '480,000')),
    );

    await tester.drag(find.byType(WalletDeck), const Offset(-220, 0));
    await tester.pumpAndSettle();
    expect(
      cardWidth(tester, '480,000'),
      greaterThan(cardWidth(tester, '1,250,000')),
    );

    await tester.fling(find.byType(WalletDeck), const Offset(120, 0), 1200);
    await tester.pumpAndSettle();
    expect(
      cardWidth(tester, '1,250,000'),
      greaterThan(cardWidth(tester, '480,000')),
    );
  });

  testWidgets('a short drag springs back', (tester) async {
    await pumpWalletApp(tester);
    await settleHome(tester);
    final rest = tester.getRect(find.text('1,250,000'));
    await tester.timedDrag(
      find.byType(WalletDeck),
      const Offset(-50, 0),
      const Duration(milliseconds: 600),
    );
    await tester.pumpAndSettle();
    expect(tester.getRect(find.text('1,250,000')), rest);
  });

  testWidgets('the eye hides every balance', (tester) async {
    await pumpWalletApp(tester);
    await settleHome(tester);
    await tester.tap(find.bySemanticsLabel('إخفاء الرصيد').first);
    await tester.pumpAndSettle();
    expect(find.text('1,250,000'), findsNothing);
    expect(find.text('480,000'), findsNothing);
  });

  testWidgets('filters transactions', (tester) async {
    await pumpWalletApp(tester);
    await settleHome(tester);
    await tester.ensureVisible(find.text('الدخل'));
    await tester.pumpAndSettle();
    await tester.tap(find.text('الدخل'));
    await tester.pumpAndSettle();
    expect(find.text('الراتب'), findsOneWidget);
    expect(find.text('تسوق'), findsNothing);
  });

  testWidgets('the floating bar switches tabs and keeps home alive', (
    tester,
  ) async {
    await pumpWalletApp(tester);
    await settleHome(tester);
    await tester.tap(find.bySemanticsLabel('البطاقات'));
    await tester.pumpAndSettle();
    expect(find.text('قريباً'), findsOneWidget);

    await tester.tap(find.bySemanticsLabel('الرئيسية').last);
    await tester.pumpAndSettle();
    expect(find.text('1,250,000'), findsOneWidget);
  });

  testWidgets('fits a small phone with large text', (tester) async {
    await pumpWalletApp(tester, size: const Size(340, 640), textScale: 1.3);
    await settleHome(tester);
    expect(tester.takeException(), isNull);
  });
}
