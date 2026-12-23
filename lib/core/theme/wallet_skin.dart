import 'package:flutter/painting.dart';

import '../graphics/color_mesh.dart';

/// The visual identity of a wallet: its card surface and the page light that
/// surrounds it.
///
/// Every mesh colour below was fitted to the design reference with a
/// least-squares solve (mean error under 2/255 per channel), so treat these
/// grids as measured data rather than hand-picked swatches. The corner that the
/// name tag covers was read from the card behind it instead.
class WalletSkin {
  const WalletSkin({
    required this.surface,
    required this.base,
    required this.deep,
    required this.backdrop,
  });

  /// Card surface, 10 x 7 control colours.
  final ColorMesh surface;

  /// Average surface colour. Also the native Android splash colour for green.
  final Color base;

  /// The saturated pool in the lower corner; tints shadows and text halos.
  final Color deep;

  /// Page background behind this wallet, 3 x 4 control colours.
  final ColorMesh backdrop;

  static const green = WalletSkin(
    surface: _greenSurface,
    base: Color(0xFF3CC1A3),
    deep: Color(0xFF008C70),
    backdrop: _warmBackdrop,
  );

  static const blue = WalletSkin(
    surface: _blueSurface,
    base: Color(0xFF7399F3),
    deep: Color(0xFF1D3FBF),
    backdrop: _mintBackdrop,
  );
}

// dart format off
const _greenSurface = ColorMesh(
  columns: 10,
  rows: 7,
  colors: [
    Color(0xFF82D4B6), Color(0xFF72D0B0), Color(0xFF66CEAD), Color(0xFF5ECCA9), Color(0xFF53C9A7), Color(0xFF43C5A2), Color(0xFF31C29F), Color(0xFF22C09E), Color(0xFF24C19C), Color(0xFF1FC099),
    Color(0xFF76D6B5), Color(0xFF67D0AE), Color(0xFF5ECFAC), Color(0xFF56CDA8), Color(0xFF4CCBA6), Color(0xFF3BC6A1), Color(0xFF27C29E), Color(0xFF3AC4A4), Color(0xFF4CC8A8), Color(0xFF48C7A7),
    Color(0xFF70D6B5), Color(0xFF5FD4AF), Color(0xFF54D3AC), Color(0xFF52D0A9), Color(0xFF55D0AB), Color(0xFF42C9A6), Color(0xFF3AC5A4), Color(0xFF6ACCB0), Color(0xFF74D0B3), Color(0xFF6CCCB2),
    Color(0xFF7CD7B7), Color(0xFF7CD7B8), Color(0xFF76D5B6), Color(0xFF68D2B1), Color(0xFF69D2B0), Color(0xFF61CDAD), Color(0xFF56C6A9), Color(0xFF3CC1A3), Color(0xFF33C1A3), Color(0xFF34C3A6),
    Color(0xFFA3D4BC), Color(0xFFACD6BE), Color(0xFFA6D7C0), Color(0xFF9ED5BE), Color(0xFF8FD1B9), Color(0xFF7FC9B0), Color(0xFF2DB89A), Color(0xFF00B28D), Color(0xFF00B48E), Color(0xFF00B691),
    Color(0xFF9DCCB4), Color(0xFF90C7AF), Color(0xFF81C7AC), Color(0xFF84C7AD), Color(0xFF83C7AE), Color(0xFF50BAA0), Color(0xFF01AD8B), Color(0xFF03AE8B), Color(0xFF02AE8A), Color(0xFF01AF8C),
    Color(0xFF6EBCA0), Color(0xFF4BB594), Color(0xFF37B390), Color(0xFF2FB291), Color(0xFF2CB191), Color(0xFF09AA8A), Color(0xFF01A383), Color(0xFF00A988), Color(0xFF00AA89), Color(0xFF00A988),
  ],
);

const _blueSurface = ColorMesh(
  columns: 10,
  rows: 7,
  colors: [
    Color(0xFFC6C3DE), Color(0xFFC2BCDB), Color(0xFFB7B5DC), Color(0xFF9FACE7), Color(0xFF82A2F2), Color(0xFF6F97F0), Color(0xFF648BEC), Color(0xFF607DE7), Color(0xFF5C76E8), Color(0xFF5770E7),
    Color(0xFFC7C2E3), Color(0xFFC5BBDE), Color(0xFFBDB4DD), Color(0xFFA1AAE8), Color(0xFF7FA0F3), Color(0xFF6E93EF), Color(0xFF6286ED), Color(0xFF7B8BE7), Color(0xFF938BDC), Color(0xFF9487DA),
    Color(0xFFBFBFE6), Color(0xFFC0B9E4), Color(0xFFB6B2E6), Color(0xFF9BABEE), Color(0xFF86A7F5), Color(0xFF7399F3), Color(0xFF768FEF), Color(0xFFB39FDE), Color(0xFFC7A0D5), Color(0xFFC197D2),
    Color(0xFFB4BEE7), Color(0xFFB7BCE5), Color(0xFFAFB5E5), Color(0xFF97ACEF), Color(0xFF8EAEF4), Color(0xFF88A8F3), Color(0xFF8D98EA), Color(0xFF8385E2), Color(0xFF7F7EE2), Color(0xFF847DE1),
    Color(0xFFC1CDDB), Color(0xFFCCD1D4), Color(0xFFD1CCD5), Color(0xFFC2C0D5), Color(0xFFB5B8D9), Color(0xFFA8ADDA), Color(0xFF687FE3), Color(0xFF3861EB), Color(0xFF315CEE), Color(0xFF335CED),
    Color(0xFFBBCAD4), Color(0xFFB0BDCB), Color(0xFFA9B4CF), Color(0xFFB0B3CB), Color(0xFFB5B0CE), Color(0xFF848FD8), Color(0xFF3E64E1), Color(0xFF2E5AE9), Color(0xFF2A56E8), Color(0xFF2853EB),
    Color(0xFF90AAD2), Color(0xFF6C90DD), Color(0xFF5B83E5), Color(0xFF597FE5), Color(0xFF597BE4), Color(0xFF4567DC), Color(0xFF375BD6), Color(0xFF2D57E2), Color(0xFF2753E5), Color(0xFF254FE7),
  ],
);

const _warmBackdrop = ColorMesh(
  columns: 3,
  rows: 4,
  colors: [
    Color(0xFFD3D2CC), Color(0xFFCCCAC6), Color(0xFFCECDCA),
    Color(0xFFD9DDD2), Color(0xFFE0E4D9), Color(0xFFDADAD8),
    Color(0xFFDEE1D3), Color(0xFFDFE0D6), Color(0xFFDADAD6),
    Color(0xFFDEDDD0), Color(0xFFD8D9CF), Color(0xFFD2D6CD),
  ],
);

const _mintBackdrop = ColorMesh(
  columns: 3,
  rows: 4,
  colors: [
    Color(0xFFD2DECC), Color(0xFFCAD6C3), Color(0xFFC9D4C4),
    Color(0xFFD8E4D3), Color(0xFFDAE6D3), Color(0xFFD1DDCF),
    Color(0xFFDDE5CD), Color(0xFFD4E1CB), Color(0xFFCCD8CA),
    Color(0xFFD6DFC6), Color(0xFFCDDAC4), Color(0xFFC8D4C6),
  ],
);
// dart format on
