import 'package:flutter/widgets.dart';

/// Exposes the splash-to-home handoff so a screen can hold its own entrance
/// until the splash sheet has finished folding away.
class EntranceScope extends InheritedWidget {
  const EntranceScope({
    super.key,
    required this.handoff,
    required super.child,
  });

  final Animation<double> handoff;

  static Animation<double> of(BuildContext context) =>
      context.dependOnInheritedWidgetOfExactType<EntranceScope>()?.handoff ??
      kAlwaysCompleteAnimation;

  @override
  bool updateShouldNotify(EntranceScope old) => old.handoff != handoff;
}
