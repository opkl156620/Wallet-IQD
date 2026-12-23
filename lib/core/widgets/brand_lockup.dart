import 'package:flutter/widgets.dart';

import '../graphics/wallet_mark.dart';
import '../theme/app_theme.dart';

/// The mark followed by the wordmark, in reading order.
class BrandLockup extends StatelessWidget {
  const BrandLockup({
    super.key,
    required this.markSize,
    this.wordmark = 1,
    this.color = const Color(0xFFFFFFFF),
  });

  static const name = 'محفظة IQD';

  final double markSize;

  /// How much of the wordmark is revealed, from its reading start.
  final double wordmark;

  final Color color;

  @override
  Widget build(BuildContext context) {
    return Row(
      mainAxisSize: MainAxisSize.min,
      children: [
        WalletMark(size: markSize, color: color),
        ClipRect(
          child: Align(
            alignment: AlignmentDirectional.centerStart,
            widthFactor: wordmark,
            child: Padding(
              padding: EdgeInsetsDirectional.only(
                start: markSize * .38,
                // Tajawal sits high; this centres it on the mark.
                top: markSize * .1,
              ),
              child: Text(
                name,
                maxLines: 1,
                softWrap: false,
                textScaler: TextScaler.noScaling,
                style: TextStyle(
                  fontFamily: AppTheme.fontFamily,
                  fontSize: markSize * .84,
                  height: 1.35,
                  fontWeight: FontWeight.w500,
                  color: color,
                  decoration: TextDecoration.none,
                ),
              ),
            ),
          ),
        ),
      ],
    );
  }
}
