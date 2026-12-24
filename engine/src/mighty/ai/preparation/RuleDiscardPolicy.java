package mighty.ai.preparation;

import java.util.*;
import mighty.game.observation.DiscardView;
import mighty.model.Card;
import mighty.model.Suit;
import mighty.model.Trump;

/** 버리기 후보 생성과 제한 탐색의 비교를 연결합니다. 공약 비교는 PreparationPlanner가 담당합니다. */
public final class RuleDiscardPolicy implements DiscardPolicy {

  private final DiscardCandidates candidates = new DiscardCandidates();
  private final DiscardCandidateComparison comparison = new DiscardCandidateComparison();

  @Override
  public List<Card> choose(DiscardView view) {
    var ranked = candidates.ranked(view);
    var choice = select(view, ranked, 1).get(0);
    var trump = view.contract().trump();
    if (trump == Trump.NO_TRUMP) return choice;
    var guard = TrumpDiscardGuard.from(trump, Arrays.stream(Suit.values())
        .map(s -> DiscardLine.analyze(s, trump, view.hand(), List.of())).toList());
    if (guard.allows(choice)) return choice;
    return ranked.stream().map(DiscardCandidate::cards)
        .filter(guard::allows).findFirst().orElseThrow();
  }

  List<List<Card>> ranked(DiscardView view, int limit) {
    Objects.requireNonNull(view);
    return select(view, candidates.ranked(view), limit);
  }

  private List<List<Card>> select(DiscardView view, List<DiscardCandidate> ranked, int limit) {
    // 같은 저공약의 별도 운영이 가능한 경우에만 받침과 개발패를 보존합니다.
    var tumble = mighty.ai.planning.TumbleNoTrumpPlan.find(
        mighty.ai.bidding.BiddingHand.from(view.hand()), List.of(), view.contract());
    if (tumble.isPresent()) {
      var preserving =
          ranked.stream()
              .filter(
                  candidate -> {
                    var kept = new ArrayList<>(view.hand());
                    kept.removeAll(candidate.cards());
                    return mighty.ai.planning.TumbleNoTrumpPlan.find(
                            mighty.ai.bidding.BiddingHand.from(kept),
                            candidate.cards(),
                            view.contract())
                        .isPresent();
                  })
              .toList();
      if (!preserving.isEmpty()) {
        // 같은 호출을 유지할 수 있으면 프렌드 A 아래로 돌릴 받침을 먼저 남긴다.
        var primary = tumble.get().friend().suit();
        return preserving.stream()
            .sorted(Comparator.comparingLong(candidate -> candidate.cards().stream()
                .filter(c -> c instanceof mighty.model.StandardCard card && card.suit() == primary)
                .count()))
            .limit(limit).map(DiscardCandidate::cards).toList();
      }
    }
    // 전체 열거에서는 시뮬레이션을 생략했던 기존 탐색 범위를 유지합니다.
    if (limit < ranked.size()) {
      comparison.refine(view, ranked);
    }
    return ranked.stream().limit(limit).map(DiscardCandidate::cards).toList();
  }
}
