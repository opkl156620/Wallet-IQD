import 'package:flutter_test/flutter_test.dart';
import 'package:material_ui/material_ui.dart';
import 'package:wallet_iqd/core/theme/app_theme.dart';
import 'package:wallet_iqd/features/home/presentation/screens/home_screen.dart';
import 'package:wallet_iqd/features/home/presentation/widgets/wallet_deck.dart';
import 'package:wallet_iqd/features/splash/presentation/splash_screen.dart';
import 'package:wallet_iqd/features/splash/presentation/splash_sheet.dart';

import 'support/app_harness.dart';

void main() {
  setUpAll(loadAppFonts);

  /// The rear card is drawn smaller, so its balance is shorter on screen.
  double balanceHeight(WidgetTester tester, String balance) =>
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
    expect(x[0], greaterThan(x[1]));
    expect(x[1], greaterThan(x[2]));
    expect(x[2], greaterThan(x[3]));
  });

  testWidgets('home waits for the splash to fold before it enters', (
    tester,
  ) async {
    await pumpWalletApp(tester);
    await tester.pump();
    while (find.byType(HomeScreen).evaluate().isEmpty) {
      await tester.pump(const Duration(milliseconds: 50));
    }
    double bellOpacity() => tester
        .widget<FadeTransition>(
          find
              .ancestor(
                of: find.byIcon(Icons.notifications_none_rounded),
                matching: find.byType(FadeTransition),
              )
              .first,
        )
        .opacity
        .value;

    await tester.pump(const Duration(milliseconds: 600));
    expect(find.byType(SplashSheet), findsOneWidget);
    expect(bellOpacity(), 0);

    await tester.pumpAndSettle();
    expect(find.byType(SplashSheet), findsNothing);
    expect(bellOpacity(), 1);
  });

  testWidgets('swiping sends the front wallet to the back', (tester) async {
    await pumpWalletApp(tester);
    await settleHome(tester);
    expect(
      balanceHeight(tester, '1,250,000'),
      greaterThan(balanceHeight(tester, '480,000')),
    );

    await tester.drag(find.byType(WalletDeck), const Offset(-220, 0));
    await tester.pumpAndSettle();
    expect(
      balanceHeight(tester, '480,000'),
      greaterThan(balanceHeight(tester, '1,250,000')),
    );

    await tester.fling(find.byType(WalletDeck), const Offset(120, 0), 1200);
    await tester.pumpAndSettle();
    expect(
      balanceHeight(tester, '1,250,000'),
      greaterThan(balanceHeight(tester, '480,000')),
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
    await tester.tap(find.text('1,250,000'));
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
    await tester.tap(find.byIcon(Icons.credit_card_rounded));
    await tester.pumpAndSettle();
    expect(find.text('قريباً'), findsOneWidget);

    await tester.tap(find.byIcon(Icons.home_rounded));
    await tester.pumpAndSettle();
    expect(find.text('1,250,000'), findsOneWidget);
  });

  testWidgets('fits a small phone with large text', (tester) async {
    await pumpWalletApp(tester, size: const Size(340, 640), textScale: 1.3);
    await settleHome(tester);
    expect(tester.takeException(), isNull);
  });
}
