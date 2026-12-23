import 'package:material_ui/material_ui.dart';

import '../../../../core/graphics/wallet_surface.dart';
import '../../../../core/layout/deck_metrics.dart';
import '../../../../core/theme/app_theme.dart';
import '../../../../core/theme/wallet_skin.dart';
import '../../../../core/utils/iqd_format.dart';
import '../../../../core/widgets/brand_lockup.dart';
import '../../../../core/widgets/pressable.dart';
import '../../domain/entities/wallet.dart';

extension WalletKindSkin on WalletKind {
  WalletSkin get skin => switch (this) {
    WalletKind.main => WalletSkin.green,
    WalletKind.savings => WalletSkin.blue,
  };
}

class WalletCard extends StatelessWidget {
  const WalletCard({
    super.key,
    required this.wallet,
    required this.hidden,
    required this.onToggleHidden,
    this.unfold = kAlwaysCompleteAnimation,
  });

  final Wallet wallet;
  final bool hidden;
  final VoidCallback onToggleHidden;

  /// Opens the card downwards from its top strip.
  final Animation<double> unfold;

  @override
  Widget build(BuildContext context) {
    final skin = wallet.kind.skin;
    return AnimatedBuilder(
      animation: unfold,
      builder: (context, child) => CustomPaint(
        painter: WalletSurfacePainter(skin: skin, unfold: unfold.value),
        child: ClipRRect(clipper: _UnfoldClipper(unfold.value), child: child),
      ),
      child: RepaintBoundary(
        child: _CardContent(
          wallet: wallet,
          skin: skin,
          hidden: hidden,
          onToggleHidden: onToggleHidden,
        ),
      ),
    );
  }
}

class _UnfoldClipper extends CustomClipper<RRect> {
  const _UnfoldClipper(this.unfold);

  final double unfold;

  @override
  RRect getClip(Size size) => WalletSurfacePainter.clipFor(size, unfold);

  @override
  bool shouldReclip(_UnfoldClipper old) => old.unfold != unfold;
}

class _CardContent extends StatelessWidget {
  const _CardContent({
    required this.wallet,
    required this.skin,
    required this.hidden,
    required this.onToggleHidden,
  });

  final Wallet wallet;
  final WalletSkin skin;
  final bool hidden;
  final VoidCallback onToggleHidden;

  static const _white = Color(0xFFFFFFFF);

  @override
  Widget build(BuildContext context) {
    // A soft halo of the wallet's own deep tone keeps white text readable
    // where the mesh is brightest, without adding a visible scrim.
    final halo = [
      Shadow(color: skin.deep.withValues(alpha: .5), blurRadius: 14),
      Shadow(color: skin.deep.withValues(alpha: .18), blurRadius: 3),
    ];
    final small = AppText.caption.copyWith(
      color: _white,
      fontWeight: FontWeight.w500,
      shadows: halo,
    );

    return Padding(
      padding: const EdgeInsets.fromLTRB(
        DeckMetrics.inset,
        DeckMetrics.inset,
        DeckMetrics.inset,
        13,
      ),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          const Row(
            children: [
              Icon(
                Icons.contactless_outlined,
                size: DeckMetrics.contactless,
                color: _white,
              ),
              SizedBox(width: DeckMetrics.brandGap),
              BrandLockup(markSize: DeckMetrics.brandMark),
            ],
          ),
          const Spacer(),
          // The whole block toggles, which gives the small eye a real target.
          Pressable(
            label: hidden
                ? 'الرصيد مخفي'
                : 'الرصيد ${formatIqd(wallet.balance)} دينار عراقي',
            hint: hidden ? 'إظهار الرصيد' : 'إخفاء الرصيد',
            onTap: onToggleHidden,
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Row(
                  mainAxisSize: MainAxisSize.min,
                  children: [
                    Text('الرصيد المتاح', style: small.copyWith(fontSize: 13)),
                    const SizedBox(width: 9),
                    Icon(
                      hidden
                          ? Icons.visibility_off_rounded
                          : Icons.visibility_rounded,
                      size: 17,
                      color: _white,
                      shadows: halo,
                    ),
                  ],
                ),
                _Balance(amount: wallet.balance, hidden: hidden, halo: halo),
              ],
            ),
          ),
          const SizedBox(height: 5),
          Row(
            children: [
              Text(wallet.holder, style: small.copyWith(fontSize: 13.5)),
              const SizedBox(width: 18),
              Text(wallet.expiry, style: small.copyWith(letterSpacing: .6)),
              const SizedBox(width: 18),
              Text(
                '••••  ${wallet.lastFour}',
                textDirection: TextDirection.ltr,
                semanticsLabel: 'تنتهي بالأرقام ${wallet.lastFour}',
                style: small.copyWith(letterSpacing: .8),
              ),
            ],
          ),
        ],
      ),
    );
  }
}

class _Balance extends StatelessWidget {
  const _Balance({
    required this.amount,
    required this.hidden,
    required this.halo,
  });

  final int amount;
  final bool hidden;
  final List<Shadow> halo;

  @override
  Widget build(BuildContext context) {
    final style = AppText.balance.copyWith(shadows: halo);
    final symbol = Text(
      iqdSymbol,
      style: style.copyWith(fontSize: 19, fontWeight: FontWeight.w500),
    );
    final height = MediaQuery.textScalerOf(context).scale(35) * 1.15;

    return SizedBox(
        height: height,
        child: AnimatedSwitcher(
          duration: const Duration(milliseconds: 260),
          switchInCurve: Curves.easeOutCubic,
          switchOutCurve: Curves.easeInCubic,
          layoutBuilder: (current, previous) => Stack(
            alignment: AlignmentDirectional.centerStart,
            children: [...previous, ?current],
          ),
          child: hidden
              ? Row(
                  key: const ValueKey('hidden'),
                  mainAxisSize: MainAxisSize.min,
                  children: [
                    for (var i = 0; i < 6; i++)
                      Padding(
                        padding: const EdgeInsetsDirectional.only(end: 10),
                        child: DecoratedBox(
                          decoration: BoxDecoration(
                            color: const Color(0xFFFFFFFF),
                            shape: BoxShape.circle,
                            boxShadow: [
                              BoxShadow(color: halo.first.color, blurRadius: 8),
                            ],
                          ),
                          child: const SizedBox.square(dimension: 9),
                        ),
                      ),
                    const SizedBox(width: 2),
                    symbol,
                  ],
                )
              : FittedBox(
                  key: const ValueKey('shown'),
                  fit: BoxFit.scaleDown,
                  child: Row(
                    mainAxisSize: MainAxisSize.min,
                    crossAxisAlignment: CrossAxisAlignment.baseline,
                    textBaseline: TextBaseline.alphabetic,
                    children: [
                      Text(formatIqd(amount), style: style),
                      const SizedBox(width: 7),
                      symbol,
                    ],
                  ),
                ),
        ),
    );
  }
}
