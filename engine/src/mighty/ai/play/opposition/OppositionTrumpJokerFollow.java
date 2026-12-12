package mighty.ai.play.opposition;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import mighty.ai.play.PlayDecision;
import mighty.ai.play.PlayFacts;
import mighty.game.action.Action;
import mighty.game.action.JokerLead;
import mighty.game.observation.View;
import mighty.game.rule.Rules;
import mighty.model.Rank;
import mighty.model.StandardCard;

/** 동료 조커가 기루를 잡았을 때 지금 실을 점수와 남길 기루 승구를 비교합니다. */
final class OppositionTrumpJokerFollow {
  private OppositionTrumpJokerFollow() {}

  enum Survival {
    EXPOSED,
    DISTRIBUTION_DEPENDENT,
    COVERED
  }

  record Outlook(StandardCard highest, int cover, List<StandardCard> outsideHigher,
      double exposureWeight, Survival survival) {
    int retainedControl() {
      return highest == null || survival == Survival.EXPOSED ? 0 : highest.rank().value();
    }
  }

  static Optional<PlayDecision> choose(View view, PlayFacts facts, List<Action> legal) {
    var trump = view.contract().trump();
    var winner = facts.currentWinner().orElseThrow();
    if (!(winner.action() instanceof JokerLead lead) || !trump.matches(lead.declaredSuit())
        || !facts.allyWinning() || !facts.isSecured(winner)) return Optional.empty();

    var candidates = legal.stream()
        .filter(action -> action.card() instanceof StandardCard card && trump.matches(card.suit()))
        .toList();
    if (candidates.isEmpty()) return Optional.empty();
    if (candidates.size() == 1) {
      boolean keptAce = candidates.get(0).card() instanceof StandardCard card
          && card.rank() != Rank.ACE
          && facts.legalActions().stream().anyMatch(action ->
              action.card() instanceof StandardCard ace && trump.matches(ace.suit())
                  && ace.rank() == Rank.ACE);
      return Optional.of(new PlayDecision(candidates.get(0), keptAce
          ? "다른 기루로 따르고 다음 주공 기루를 잡을 A를 남깁니다."
          : "합법인 기루가 한 장이라 그대로 따릅니다.", true));
    }
    var best = candidates.stream()
        .map(action -> new Choice(action, after(view, facts, (StandardCard) action.card())))
        .max(Comparator.comparingInt((Choice c) -> c.outlook().retainedControl())
            .thenComparing(c -> c.outlook().survival())
            .thenComparingInt(c -> c.action().card().points())
            .thenComparingInt(c -> -((StandardCard) c.action().card()).rank().value()))
        .orElseThrow();
    return Optional.of(new PlayDecision(best.action(),
        best.outlook().retainedControl() != 0
            ? "동료 조커에 따른 뒤에도 버틸 수 있는 기루 승구를 남깁니다."
            : "낮게 따라도 외부 상위에 점수 기루가 잡힐 가능성이 커 확보된 조커 구에 점수를 싣습니다.",
        true));
  }

  static Outlook after(View view, PlayFacts facts, StandardCard spent) {
    var ownership = facts.cards().trumps();
    var remaining = ownership.own().stream().filter(card -> !card.equals(spent)).toList();
    var top = remaining.stream().max(Comparator.comparingInt(card -> card.rank().value()));
    if (top.isEmpty()) return new Outlook(null, 0, List.of(), 1, Survival.EXPOSED);
    var highest = top.get();
    int cover = remaining.size() - 1;
    var higher = ownership.outside().stream()
        .filter(card -> card.rank().value() > highest.rank().value())
        .filter(card -> !facts.locations().possibleHolders(card).isEmpty()).toList();
    if (cover >= higher.size()) return new Outlook(highest, cover, higher, 0, Survival.COVERED);

    var declarer = view.context().declarer();
    boolean declarerDrawsTrump = view.context().history().stream().anyMatch(trick ->
        trick.leader().equals(declarer) && view.contract().trump().matches(
            Rules.conditionsFor(view.contract().trump(), trick.number(),
                trick.cards().get(0).action()).leadSuit()))
        || ownership.likelyLastSide(declarer, facts);
    // 가능한 상위는 모두 받침 비교에 넣습니다. 노출 추정에는 여당의 기루 운영만 가중합니다.
    // 슬롯 제약과 공개 기루 행동으로 보정한 보유 가중치이며, 결합 배분 확률은 아닙니다.
    double[] pressure = new double[higher.size() + 1];
    pressure[0] = 1;
    int considered = 0;
    for (var card : higher) {
      var holders = ownership.ownerProbabilities(card, facts);
      double threat = holders.entrySet().stream()
          .filter(entry -> !facts.teams().isAlly(entry.getKey()))
          .filter(entry -> declarerDrawsTrump || !entry.getKey().equals(declarer)
              || higher.size() > 1)
          .mapToDouble(java.util.Map.Entry::getValue).sum();
      for (int count = ++considered; count > 0; count--) {
        pressure[count] = pressure[count] * (1 - threat) + pressure[count - 1] * threat;
      }
      pressure[0] *= 1 - threat;
    }
    double exposure = 0;
    for (int count = cover + 1; count < pressure.length; count++) exposure += pressure[count];
    return new Outlook(highest, cover, higher, exposure,
        exposure > 1 - exposure ? Survival.EXPOSED : Survival.DISTRIBUTION_DEPENDENT);
  }

  private record Choice(Action action, Outlook outlook) {}
}
