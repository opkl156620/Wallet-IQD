import 'dart:math' as math;
import 'dart:typed_data';
import 'dart:ui' as ui;

import 'package:flutter/foundation.dart';
import 'package:flutter/painting.dart';

/// A mesh gradient: a grid of colours blended with a Catmull-Rom surface.
///
/// The surface passes exactly through every control colour, so each entry in
/// [colors] is a colour you will actually see at that grid position. Colours
/// are listed row by row, from the top-left corner.
@immutable
class ColorMesh {
  const ColorMesh({
    required this.columns,
    required this.rows,
    required this.colors,
  });

  /// Blends two meshes that share the same grid.
  factory ColorMesh.lerp(ColorMesh a, ColorMesh b, double t) {
    assert(a.columns == b.columns && a.rows == b.rows);
    if (t <= 0) return a;
    if (t >= 1) return b;
    return ColorMesh(
      columns: a.columns,
      rows: a.rows,
      colors: [
        for (var i = 0; i < a.colors.length; i++)
          Color.lerp(a.colors[i], b.colors[i], t)!,
      ],
    );
  }

  final int columns;
  final int rows;
  final List<Color> colors;

  /// The colour at ([u], [v]), both in 0..1 from the top-left corner.
  Color colorAt(double u, double v) {
    assert(colors.length == columns * rows);
    final (column, columnWeights) = _spline(u, columns);
    final (row, rowWeights) = _spline(v, rows);
    var r = 0.0, g = 0.0, b = 0.0;
    for (var j = 0; j < 4; j++) {
      final y = (row - 1 + j).clamp(0, rows - 1);
      for (var i = 0; i < 4; i++) {
        final x = (column - 1 + i).clamp(0, columns - 1);
        final weight = rowWeights[j] * columnWeights[i];
        final color = colors[y * columns + x];
        r += color.r * weight;
        g += color.g * weight;
        b += color.b * weight;
      }
    }
    return Color.from(
      alpha: 1,
      red: r.clamp(0.0, 1.0),
      green: g.clamp(0.0, 1.0),
      blue: b.clamp(0.0, 1.0),
    );
  }

  /// Tessellates the mesh into unit-square vertices, down to [bottom].
  ///
  /// [opacity] receives the vertical position and lets the band fade out.
  ui.Vertices tessellate({
    double bottom = 1,
    double Function(double v)? opacity,
  }) {
    final cellsX = (columns - 1) * 4;
    // A fading band is short, so it needs its own density to stay smooth.
    final cellsY = opacity != null ? 12 : (rows - 1) * 5;
    final positions = Float32List((cellsX + 1) * (cellsY + 1) * 2);
    final argb = Int32List((cellsX + 1) * (cellsY + 1));
    var n = 0;
    for (var y = 0; y <= cellsY; y++) {
      final v = bottom * y / cellsY;
      final alpha = opacity?.call(v) ?? 1;
      for (var x = 0; x <= cellsX; x++, n++) {
        final u = x / cellsX;
        positions[n * 2] = u;
        positions[n * 2 + 1] = v;
        argb[n] = colorAt(u, v).withValues(alpha: alpha).toARGB32();
      }
    }

    final indices = Uint16List(cellsX * cellsY * 6);
    var k = 0;
    for (var y = 0; y < cellsY; y++) {
      for (var x = 0; x < cellsX; x++) {
        final a = y * (cellsX + 1) + x;
        final c = a + cellsX + 1;
        for (final index in [a, a + 1, c, a + 1, c + 1, c]) {
          indices[k++] = index;
        }
      }
    }
    return ui.Vertices.raw(
      ui.VertexMode.triangles,
      positions,
      colors: argb,
      indices: indices,
    );
  }

  static (int, List<double>) _spline(double t, int count) {
    final s = t.clamp(0.0, 1.0) * (count - 1);
    final i = math.min(s.floor(), count - 2);
    final f = s - i;
    final f2 = f * f;
    final f3 = f2 * f;
    return (
      i,
      [
        (-f + 2 * f2 - f3) / 2,
        (2 - 5 * f2 + 3 * f3) / 2,
        (f + 4 * f2 - 3 * f3) / 2,
        (f3 - f2) / 2,
      ],
    );
  }
}

/// Draws unit-square [vertices] stretched over [rect].
void drawMesh(Canvas canvas, ui.Vertices vertices, Rect rect) {
  canvas
    ..save()
    ..translate(rect.left, rect.top)
    ..scale(rect.width, rect.height)
    // BlendMode.dst keeps the vertex colours and ignores the paint.
    ..drawVertices(vertices, BlendMode.dst, Paint())
    ..restore();
}
