import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';

import '../../../../core/graphics/color_mesh.dart';
import '../../../../core/layout/deck_metrics.dart';
import '../../../../core/motion/entrance_scope.dart';
import '../../../../core/motion/intro_timeline.dart';
import '../../../../core/theme/wallet_skin.dart';
import '../../../../core/widgets/backdrop.dart';
import '../../../shell/presentation/floating_nav_bar.dart';
import '../../../shell/presentation/soon_notice.dart';
import '../../domain/entities/home_overview.dart';
import '../providers/home_providers.dart';
import '../widgets/home_header.dart';
import '../widgets/quick_action_bar.dart';
import '../widgets/quick_transfer.dart';
import '../widgets/section_header.dart';
import '../widgets/transaction_filter_bar.dart';
import '../widgets/transaction_list.dart';
import '../widgets/wallet_deck.dart';

class HomeScreen extends ConsumerStatefulWidget {
  const HomeScreen({super.key});

  @override
  ConsumerState<HomeScreen> createState() => _HomeScreenState();
}

class _HomeScreenState extends ConsumerState<HomeScreen>
    with SingleTickerProviderStateMixin {
  late final AnimationController _intro = AnimationController(
    vsync: this,
    duration: IntroTimeline.duration,
  );

  final _backdrop = ValueNotifier<ColorMesh>(WalletSkin.green.backdrop);

  Animation<double>? _handoff;

  @override
  void didChangeDependencies() {
    super.didChangeDependencies();
    final handoff = EntranceScope.of(context);
    if (handoff == _handoff) return;
    _handoff?.removeStatusListener(_onHandoff);
    _handoff = handoff..addStatusListener(_onHandoff);
    _onHandoff(handoff.status);
  }

  /// Starts the entrance once the splash sheet has folded into the card.
  void _onHandoff(AnimationStatus status) {
    if (status != AnimationStatus.completed) return;
    // A new route reports itself complete for one frame while the navigator
    // measures it, so only trust the status once that frame is over.
    WidgetsBinding.instance.addPostFrameCallback((_) {
      if (!mounted || !_handoff!.isCompleted || !_intro.isDismissed) return;
      if (MediaQuery.disableAnimationsOf(context)) {
        _intro.value = 1;
      } else {
        _intro.forward();
      }
    });
  }

  @override
  void dispose() {
    _handoff?.removeStatusListener(_onHandoff);
    _intro.dispose();
    _backdrop.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    return Stack(
      fit: StackFit.expand,
      children: [
        Backdrop(mesh: _backdrop),
        switch (ref.watch(homeOverviewProvider)) {
          AsyncValue(:final value?) => _content(value),
          AsyncValue(hasError: true) => _LoadError(
            onRetry: () => ref.invalidate(homeOverviewProvider),
          ),
          _ => const SizedBox.shrink(),
        },
        StatusBarScrim(mesh: _backdrop),
      ],
    );
  }

  Widget _content(HomeOverview overview) {
    final now = ref.watch(nowProvider)();
    final insets = MediaQuery.paddingOf(context);
    final filter = ref.watch(transactionFilterProvider);

    return SingleChildScrollView(
      child: Center(
        child: Container(
          width: DeckMetrics.contentWidth(MediaQuery.sizeOf(context).width),
          padding: EdgeInsets.fromLTRB(
            DeckMetrics.margin,
            insets.top + DeckMetrics.headerTop,
            DeckMetrics.margin,
            FloatingNavBar.clearance(context) + 16,
          ),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.stretch,
            children: [
              Padding(
                padding: const EdgeInsets.symmetric(horizontal: 3),
                child: HomeHeader(
                  intro: _intro,
                  greeting: now.hour < 12 ? 'صباح الخير' : 'مساء الخير',
                  userName: overview.userName,
                  hasUnreadAlerts: overview.hasUnreadAlerts,
                  onAlerts: () => showSoonNotice(context, 'الإشعارات'),
                ),
              ),
              const SizedBox(height: DeckMetrics.headerGap),
              WalletDeck(
                wallets: overview.wallets,
                front: ref.watch(frontWalletProvider),
                hidden: ref.watch(balanceHiddenProvider),
                intro: _intro,
                backdrop: _backdrop,
                onFrontChanged: ref.read(frontWalletProvider.notifier).show,
                onToggleHidden: ref.read(balanceHiddenProvider.notifier).toggle,
              ),
              const SizedBox(height: 14),
              QuickActionBar(
                intro: _intro,
                onAction: (action) => showSoonNotice(context, action.label),
              ),
              const SizedBox(height: 14),
              SectionHeader(
                intro: _intro,
                title: 'تحويل سريع',
                titleBeat: IntroTimeline.transferTitle,
                link: 'عرض الكل',
                linkBeat: IntroTimeline.transferLink,
                onLink: () => showSoonNotice(context, 'جهات الاتصال'),
              ),
              QuickTransfer(
                intro: _intro,
                contacts: overview.contacts,
                onContact: (contact) =>
                    showSoonNotice(context, 'التحويل إلى ${contact.name}'),
              ),
              const SizedBox(height: 14),
              SectionHeader(
                intro: _intro,
                title: 'المعاملات',
                titleBeat: IntroTimeline.historyTitle,
                link: 'عرض الكل',
                linkBeat: IntroTimeline.historyLink,
                onLink: () => showSoonNotice(context, 'سجل المعاملات'),
              ),
              TransactionFilterBar(
                intro: _intro,
                selected: filter,
                onSelected: ref.read(transactionFilterProvider.notifier).select,
              ),
              AnimatedSize(
                duration: const Duration(milliseconds: 320),
                curve: Curves.easeOutCubic,
                alignment: Alignment.topCenter,
                clipBehavior: Clip.none,
                child: AnimatedSwitcher(
                  duration: const Duration(milliseconds: 240),
                  layoutBuilder: (current, previous) => Stack(
                    alignment: Alignment.topCenter,
                    children: [
                      // Outgoing rows must not hold the old height.
                      for (final child in previous)
                        Positioned(top: 0, left: 0, right: 0, child: child),
                      ?current,
                    ],
                  ),
                  child: TransactionList(
                    key: ValueKey(filter),
                    intro: _intro,
                    transactions: ref.watch(visibleTransactionsProvider),
                    now: now,
                  ),
                ),
              ),
            ],
          ),
        ),
      ),
    );
  }
}

class _LoadError extends StatelessWidget {
  const _LoadError({required this.onRetry});

  final VoidCallback onRetry;

  @override
  Widget build(BuildContext context) => Center(
    child: Column(
      mainAxisSize: MainAxisSize.min,
      children: [
        const Text('تعذّر تحميل المحفظة'),
        const SizedBox(height: 12),
        FilledButton(onPressed: onRetry, child: const Text('إعادة المحاولة')),
      ],
    ),
  );
}
