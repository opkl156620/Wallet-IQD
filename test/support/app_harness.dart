import 'dart:convert';

import 'package:flutter/services.dart';
import 'package:flutter/widgets.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:wallet_iqd/app/wallet_app.dart';
import 'package:wallet_iqd/features/home/presentation/providers/home_providers.dart';

/// Tuesday evening, so today's mock transactions stay within the same day.
final testNow = DateTime(2026, 12, 22, 18, 30);

/// Loads the bundled fonts; widget tests otherwise render placeholder boxes.
Future<void> loadAppFonts() async {
  final manifest =
      jsonDecode(await rootBundle.loadString('FontManifest.json'))
          as List<Object?>;
  for (final entry in manifest.cast<Map<String, Object?>>()) {
    final loader = FontLoader(entry['family']! as String);
    for (final font
        in (entry['fonts']! as List<Object?>).cast<Map<String, Object?>>()) {
      loader.addFont(rootBundle.load(font['asset']! as String));
    }
    await loader.load();
  }
}

/// Starts the app on a phone-sized view.
Future<void> pumpWalletApp(
  WidgetTester tester, {
  Size size = const Size(392, 850),
  double textScale = 1,
}) async {
  tester.view
    ..devicePixelRatio = 3
    ..physicalSize = size * 3
    ..padding = const FakeViewPadding(top: 90, bottom: 72)
    ..viewPadding = const FakeViewPadding(top: 90, bottom: 72);
  tester.platformDispatcher.textScaleFactorTestValue = textScale;
  addTearDown(tester.view.reset);
  addTearDown(tester.platformDispatcher.clearAllTestValues);
  await tester.pumpWidget(
    ProviderScope(
      overrides: [nowProvider.overrideWithValue(() => testNow)],
      child: const WalletApp(),
    ),
  );
}

/// Plays the splash and the full home entrance.
Future<void> settleHome(WidgetTester tester) async {
  await tester.pump();
  await tester.pumpAndSettle();
}
