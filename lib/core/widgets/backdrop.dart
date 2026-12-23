import 'dart:ui' as ui;

import 'package:flutter/foundation.dart';
import 'package:flutter/widgets.dart';

import '../graphics/color_mesh.dart';

/// The soft page light, repainted as [mesh] shifts between wallets.
class Backdrop extends StatelessWidget {
  const Backdrop({super.key, required this.mesh});

  /// A backdrop that never changes.
  Backdrop.still(ColorMesh mesh, {super.key}) : mesh = _StillMesh(mesh);

  final ValueListenable<ColorMesh> mesh;

  @override
  Widget build(BuildContext context) => RepaintBoundary(
    child: CustomPaint(size: Size.infinite, painter: _BackdropPainter(mesh)),
  );
}

/// The same light over the status bar only, so scrolled content melts away
/// before it reaches the system icons.
class StatusBarScrim extends StatelessWidget {
  const StatusBarScrim({super.key, required this.mesh});

  final ValueListenable<ColorMesh> mesh;

  static const double _fade = 14;

  @override
  Widget build(BuildContext context) {
    final inset = MediaQuery.paddingOf(context).top;
    return IgnorePointer(
      child: CustomPaint(
        size: Size.infinite,
        painter: _BackdropPainter(mesh, solid: inset, fade: _fade),
      ),
    );
  }
}

class _BackdropPainter extends CustomPainter {
  _BackdropPainter(this.mesh, {this.solid, this.fade = 0})
    : super(repaint: mesh);

  final ValueListenable<ColorMesh> mesh;

  /// When set, paints only this many pixels from the top plus [fade].
  final double? solid;
  final double fade;

  @override
  void paint(Canvas canvas, Size size) {
    final solid = this.solid;
    final ui.Vertices vertices;
    if (solid == null) {
      vertices = mesh.value.tessellate();
    } else {
      final edge = solid / size.height;
      final end = (solid + fade) / size.height;
      vertices = mesh.value.tessellate(
        bottom: end,
        opacity: (v) => v <= edge ? 1 : ((end - v) / (end - edge)).clamp(0, 1),
      );
    }
    drawMesh(canvas, vertices, Offset.zero & size);
    vertices.dispose();
  }

  @override
  bool shouldRepaint(_BackdropPainter old) =>
      old.mesh != mesh || old.solid != solid || old.fade != fade;
}

class _StillMesh extends ValueListenable<ColorMesh> {
  const _StillMesh(this.value);

  @override
  final ColorMesh value;

  @override
  void addListener(VoidCallback listener) {}

  @override
  void removeListener(VoidCallback listener) {}

  @override
  bool operator ==(Object other) => other is _StillMesh && other.value == value;

  @override
  int get hashCode => value.hashCode;
}
