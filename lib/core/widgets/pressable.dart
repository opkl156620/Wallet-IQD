import 'package:flutter/services.dart';
import 'package:flutter/widgets.dart';

/// A tappable surface that dips slightly under the finger.
class Pressable extends StatefulWidget {
  const Pressable({
    super.key,
    required this.onTap,
    required this.child,
    this.label,
    this.hint,
    this.selected,
  });

  final VoidCallback onTap;
  final Widget child;

  /// Replaces the child's semantics when set.
  final String? label;

  /// What a tap does, when [label] describes the content instead.
  final String? hint;
  final bool? selected;

  @override
  State<Pressable> createState() => _PressableState();
}

class _PressableState extends State<Pressable> {
  bool _down = false;

  void _setDown(bool value) {
    if (_down != value) setState(() => _down = value);
  }

  @override
  Widget build(BuildContext context) {
    return Semantics(
      button: true,
      label: widget.label,
      hint: widget.hint,
      selected: widget.selected,
      excludeSemantics: widget.label != null,
      onTap: widget.label != null ? widget.onTap : null,
      child: GestureDetector(
        behavior: HitTestBehavior.opaque,
        onTapDown: (_) => _setDown(true),
        onTapUp: (_) => _setDown(false),
        onTapCancel: () => _setDown(false),
        onTap: () {
          HapticFeedback.selectionClick();
          widget.onTap();
        },
        child: AnimatedScale(
          scale: _down ? .95 : 1,
          duration: Duration(milliseconds: _down ? 90 : 240),
          curve: Curves.easeOutCubic,
          child: widget.child,
        ),
      ),
    );
  }
}
