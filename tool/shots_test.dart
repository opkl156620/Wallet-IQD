import 'dart:io';
import 'dart:ui' as ui;

import 'package:flutter/rendering.dart';
import 'package:flutter/widgets.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:wallet_iqd/app/wallet_app.dart';
import 'package:wallet_iqd/features/home/presentation/providers/home_providers.dart';
import 'package:wallet_iqd/features/home/presentation/widgets/wallet_deck.dart';

import '../test/support/app_harness.dart';

final _key = GlobalKey();

Future<void> shot(WidgetTester tester, String name) async {
  final boundary =
      _key.currentContext!.findRenderObject()! as RenderRepaintBoundary;
  await tester.runAsync(() async {
    final image = await boundary.toImage(pixelRatio: 2);
    final data = await image.toByteData(format: ui.ImageByteFormat.png);
    final file = File('out/shots/$name.png')..createSync(recursive: true);
    file.writeAsBytesSync(data!.buffer.asUint8List());
    image.dispose();
  });
}

Future<void> start(WidgetTester tester, Size size) async {
  tester.view
    ..devicePixelRatio = 3
    ..physicalSize = size * 3
    ..padding = const FakeViewPadding(top: 90, bottom: 72)
    ..viewPadding = const FakeViewPadding(top: 90, bottom: 72);
  addTearDown(tester.view.reset);
  await tester.pumpWidget(
    RepaintBoundary(
      key: _key,
      child: ProviderScope(
        overrides: [nowProvider.overrideWithValue(() => testNow)],
        child: const WalletApp(),
      ),
    ),
  );
}

void main() {
  setUpAll(loadAppFonts);

  testWidgets('timeline', (tester) async {
    debugDisableShadows = false;
    await start(tester, const Size(392, 850));
    await tester.pump();
    var t = 0;
    for (var i = 0; i <= 90; i++) {
      await shot(tester, 'tl_${t.toString().padLeft(5, '0')}');
      await tester.pump(const Duration(milliseconds: 80));
      t += 80;
    }
    await tester.pumpAndSettle();
    await shot(tester, 'home_green');

    final center = tester.getCenter(find.byType(WalletDeck));
    final gesture = await tester.startGesture(center);
    await gesture.moveBy(const Offset(-24, 0));
    for (var i = 1; i <= 4; i++) {
      await gesture.moveBy(const Offset(-40, 0));
      await tester.pump(const Duration(milliseconds: 16));
      await shot(tester, 'sw_0$i');
    }
    await gesture.up();
    for (var i = 5; i <= 12; i++) {
      await tester.pump(const Duration(milliseconds: 70));
      await shot(tester, 'sw_${i.toString().padLeft(2, '0')}');
    }
    await tester.pumpAndSettle();
    await shot(tester, 'home_blue');
    await tester.tap(find.bySemanticsLabel('إخفاء الرصيد').first);
    await tester.pumpAndSettle();
    await tester.tap(find.bySemanticsLabel('إرسال'));
    await tester.pump(const Duration(milliseconds: 600));
    await shot(tester, 'home_hidden_notice');
    await tester.pump(const Duration(seconds: 3));
    await tester.pumpAndSettle();
    await tester.drag(
      find.byType(SingleChildScrollView),
      const Offset(0, -900),
    );
    await tester.pumpAndSettle();
    await shot(tester, 'home_scrolled');
    await tester.tap(find.bySemanticsLabel('البطاقات'));
    await tester.pumpAndSettle();
    await shot(tester, 'tab_cards');
    debugDisableShadows = true;
  });

  testWidgets('small', (tester) async {
    debugDisableShadows = false;
    await start(tester, const Size(360, 720));
    await tester.pump();
    await tester.pumpAndSettle();
    await shot(tester, 'small');
    debugDisableShadows = true;
  });
}
