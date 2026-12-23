import 'package:flutter/widgets.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';

import '../core/motion/entrance_scope.dart';
import '../features/home/presentation/screens/home_screen.dart';
import '../features/shell/presentation/app_shell.dart';
import '../features/shell/presentation/floating_nav_bar.dart';
import '../features/shell/presentation/soon_screen.dart';
import '../features/splash/presentation/splash_screen.dart';
import '../features/splash/presentation/splash_sheet.dart';
import 'app_routes.dart';

final appRouterProvider = Provider<GoRouter>((ref) {
  final router = GoRouter(
    initialLocation: AppRoutes.splash,
    routes: [
      GoRoute(
        path: AppRoutes.splash,
        pageBuilder: (context, state) => NoTransitionPage<void>(
          key: state.pageKey,
          child: const SplashScreen(),
        ),
      ),
      StatefulShellRoute.indexedStack(
        pageBuilder: (context, state, shell) => CustomTransitionPage<void>(
          key: state.pageKey,
          transitionDuration: MediaQuery.disableAnimationsOf(context)
              ? Duration.zero
              : const Duration(milliseconds: 820),
          transitionsBuilder: (context, animation, _, child) => EntranceScope(
            handoff: animation,
            child: SplashHandoff(animation: animation, child: child),
          ),
          child: AppShell(shell: shell),
        ),
        branches: [
          _tab(AppRoutes.home, const HomeScreen()),
          _tab(AppRoutes.cards, const SoonScreen(tab: NavTab.cards)),
          _tab(AppRoutes.insights, const SoonScreen(tab: NavTab.insights)),
          _tab(AppRoutes.profile, const SoonScreen(tab: NavTab.profile)),
        ],
      ),
    ],
  );
  ref.onDispose(router.dispose);
  return router;
});

StatefulShellBranch _tab(String path, Widget screen) => StatefulShellBranch(
  routes: [
    GoRoute(
      path: path,
      pageBuilder: (context, state) =>
          NoTransitionPage<void>(key: state.pageKey, child: screen),
    ),
  ],
);
