import 'package:flutter/services.dart';
import 'package:go_router/go_router.dart';
import 'package:material_ui/material_ui.dart';

import 'floating_nav_bar.dart';

/// Hosts the tabs and keeps the navigation bar floating above them.
class AppShell extends StatelessWidget {
  const AppShell({super.key, required this.shell});

  final StatefulNavigationShell shell;

  @override
  Widget build(BuildContext context) {
    return AnnotatedRegion<SystemUiOverlayStyle>(
      value: const SystemUiOverlayStyle(
        statusBarColor: Color(0x00000000),
        statusBarIconBrightness: Brightness.dark,
        statusBarBrightness: Brightness.light,
        systemNavigationBarColor: Color(0x00000000),
        systemNavigationBarIconBrightness: Brightness.dark,
      ),
      child: Scaffold(
        body: Stack(
          fit: StackFit.expand,
          children: [
            shell,
            Align(
              alignment: Alignment.bottomCenter,
              child: FloatingNavBar(
                current: NavTab.values[shell.currentIndex],
                onSelected: (tab) => shell.goBranch(
                  tab.index,
                  initialLocation: tab.index == shell.currentIndex,
                ),
              ),
            ),
          ],
        ),
      ),
    );
  }
}
