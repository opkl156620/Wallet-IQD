import 'package:flutter/animation.dart';

/// One step of the home entrance, in reference milliseconds.
class Beat {
  const Beat(this.start, this.end);

  final int start;
  final int end;

  /// The same step, [index] places later in a stagger.
  Beat stagger(int index, int step) =>
      Beat(start + index * step, end + index * step);

  /// Maps the entrance clock to this step's own 0..1 progress.
  Animation<double> on(
    Animation<double> intro, [
    Curve curve = Curves.easeOutCubic,
  ]) => intro.drive(
    CurveTween(
      curve: Interval(
        start / IntroTimeline.length,
        end / IntroTimeline.length,
        curve: curve,
      ),
    ),
  );
}

/// The home entrance, transcribed frame by frame from the motion reference.
///
/// The order and the gaps between steps follow the recording. Steps that snap
/// in within a single recorded frame get a short ease so they read as motion.
/// The clock starts when the splash sheet has folded into the first card, which
/// replaces the first half second of the recording.
abstract final class IntroTimeline {
  /// Playback speed relative to the recording. 1.0 matches it exactly; 0.5
  /// keeps the rhythm without making people wait for their balance.
  static const double timeScale = .5;

  static const int length = 7700;

  static Duration get duration =>
      const Duration(milliseconds: length) * timeScale;

  static const greeting = Beat(0, 280);
  static const name = Beat(150, 430);
  static const bell = Beat(330, 600);

  static const unfold = Beat(250, 1100);
  static const rearCard = Beat(700, 1300);
  static const tagRing = Beat(800, 1080);
  static const tagLabel = Beat(1050, 1320);
  static const tagFill = Beat(1580, 1880);

  static const actionBar = Beat(2080, 2420);
  static const firstSplit = Beat(2420, 2760);
  static const secondSplit = Beat(2600, 2960);
  static const actionLabel = Beat(2700, 2920);

  static const transferTitle = Beat(3330, 3560);
  static const transferLink = Beat(3500, 3700);
  static const transferPanel = Beat(3670, 3960);
  static const avatar = Beat(4000, 4360);
  static const avatarName = Beat(4170, 4420);

  static const historyTitle = Beat(5000, 5230);
  static const historyLink = Beat(5170, 5370);
  static const filterTrack = Beat(5330, 5600);
  static const filterLabel = Beat(5400, 5620);
  static const filterThumb = Beat(6330, 6640);
  static const historyRow = Beat(6700, 7100);
}
