package mighty.ai.preparation;

import java.util.*;
import mighty.ai.evaluation.PreparedRoundEvaluator;
import mighty.game.*;
import mighty.game.bidding.Bid;
import mighty.game.bidding.PublicBid;
import mighty.game.observation.*;
import mighty.model.Card;

/** 제한된 후보 탐색에서 탑 보존과 문양 개발을 기존 방식으로 한 번 비교합니다. */
final class DiscardCandidateComparison {

  private final PreparedRoundEvaluator expectedScores = new PreparedRoundEvaluator();
  private final RuleFriendPolicy friends = new RuleFriendPolicy();

  void refine(DiscardView view, List<DiscardCandidate> candidates) {
    var first = candidates.get(0);
    var base = first.assessment();
    for (int index = 1; index < candidates.size(); index++) {
      var alternative = candidates.get(index);
      var other = alternative.assessment();
      if (!base.sameControls(other)) {
        continue;
      }
      boolean preservesTops =
          other.topCards() > base.topCards() && other.development() < base.development();
      boolean developsInstead =
          other.topCards() < base.topCards()
              && other.development() > base.development()
              && base.score() - other.score() <= RetainedHandEvaluator.TOP_RUN_VALUE;
      if (!preservesTops && !developsInstead) {
        continue;
      }
      // 같은 특수카드·기루 자원에서 탑 보존과 문양 개발이 맞설 때만 동일한 배분으로 비교합니다.
      var firstScore = estimate(view, first.cards());
      var otherScore = estimate(view, alternative.cards());
      int comparison =
          Comparator.comparingDouble(PreparedRoundEvaluator.Score::mean)
              .thenComparingInt(PreparedRoundEvaluator.Score::wins)
              .compare(otherScore, firstScore);
      var winner = comparison > 0 || comparison == 0 && preservesTops ? alternative : first;
      candidates.remove(winner == first ? alternative : first);
      if (winner != first) {
        candidates.remove(winner);
        candidates.add(0, winner);
      }
      break;
    }
  }

  static FriendView friendView(
      DiscardView view, Bid contract, List<Bid> history, List<Card> kept, List<Card> discarded) {
    return new FriendView(view.self(), contract, kept, discarded, history, view.auction());
  }

  private PreparedRoundEvaluator.Score estimate(DiscardView view, List<Card> discarded) {
    var kept = new ArrayList<>(view.hand());
    kept.removeAll(discarded);
    var selection =
        friends.chooseBaseline(friendView(view, view.contract(), List.of(view.contract()), kept, discarded));
    var plan = new PreparationPlan(view.contract(), discarded, selection, "");
    return expectedScores.evaluate(
        view.contract(), view.hand(), plan, relativeAuction(view.self(), view.auction()));
  }

  static List<PublicBid> relativeAuction(Seat self, List<PublicBid> history) {
    // 평가 대국은 주공을 0번에 둡니다. 오마 공개 입찰도 같은 자리 순서로 옮깁니다.
    int seats = GameMode.PLAYING_PLAYER_COUNT;
    var frame = mighty.game.round.ChipEvaluation.current();
    if (frame != null && frame.numbering().isEmpty()) {
      var active = frame.table().active();
      int start = active.indexOf(self);
      if (start < 0 || active.size() != seats) return List.of();
      // 육마의 휴식자는 이번 가상 대국의 어느 자리에도 대응하지 않는다.
      return history.stream().filter(b -> active.contains(b.seat()))
          .map(b -> new PublicBid(
              new Seat(Math.floorMod(active.indexOf(b.seat()) - start, seats)), b.action()))
          .toList();
    }
    return self.index() < seats && history.stream().allMatch(b -> b.seat().index() < seats)
            ? history.stream()
                .map(
                    b ->
                        new PublicBid(
                            new Seat(Math.floorMod(b.seat().index() - self.index(), seats)), b.action()))
                .toList()
            : List.<PublicBid>of();
  }
}
