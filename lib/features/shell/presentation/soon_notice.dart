import 'package:material_ui/material_ui.dart';

import 'floating_nav_bar.dart';

/// Tells people that [feature] is not part of this build yet.
void showSoonNotice(BuildContext context, String feature) {
  ScaffoldMessenger.of(context)
    ..hideCurrentSnackBar()
    ..showSnackBar(
      SnackBar(
        duration: const Duration(milliseconds: 1800),
        margin: EdgeInsets.fromLTRB(
          26,
          0,
          26,
          FloatingNavBar.clearance(context) -
              MediaQuery.paddingOf(context).bottom,
        ),
        content: Text('$feature، قريباً', textAlign: TextAlign.center),
      ),
    );
}
