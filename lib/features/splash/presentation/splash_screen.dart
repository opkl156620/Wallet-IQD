import 'dart:async';

import 'package:flutter/services.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';
import 'package:material_ui/material_ui.dart';

import '../../../app/app_routes.dart';
import '../../home/presentation/providers/home_providers.dart';
import 'splash_sheet.dart';

class SplashScreen extends ConsumerStatefulWidget {
  const SplashScreen({super.key});

  @override
  ConsumerState<SplashScreen> createState() => _SplashScreenState();
}

class _SplashScreenState extends ConsumerState<SplashScreen>
    with SingleTickerProviderStateMixin {
  late final AnimationController _opening = AnimationController(
    vsync: this,
    duration: const Duration(milliseconds: 1900),
  );

  @override
  void initState() {
    super.initState();
    // Load behind the splash so the card opens with its balance in place.
    ref.read(homeOverviewProvider);
    WidgetsBinding.instance.addPostFrameCallback((_) => unawaited(_play()));
  }

  Future<void> _play() async {
    if (!mounted) return;
    if (MediaQuery.disableAnimationsOf(context)) {
      _opening.value = 1;
      await Future<void>.delayed(const Duration(milliseconds: 600));
    } else {
      await _opening.forward();
    }
    if (mounted) context.go(AppRoutes.home);
  }

  @override
  void dispose() {
    _opening.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) => AnnotatedRegion<SystemUiOverlayStyle>(
    value: const SystemUiOverlayStyle(
      statusBarColor: Color(0x00000000),
      statusBarIconBrightness: Brightness.light,
      statusBarBrightness: Brightness.dark,
      systemNavigationBarColor: Color(0x00000000),
      systemNavigationBarIconBrightness: Brightness.light,
    ),
    child: Semantics(
      label: 'محفظة IQD',
      excludeSemantics: true,
      child: SplashSheet(opening: _opening, fold: kAlwaysDismissedAnimation),
    ),
  );
}
