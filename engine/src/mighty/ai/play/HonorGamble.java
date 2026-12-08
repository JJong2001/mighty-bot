package mighty.ai.play;

import java.util.List;
import java.util.Optional;
import mighty.game.Role;
import mighty.game.action.Action;
import mighty.game.observation.View;
import mighty.game.rule.Rules;
import mighty.game.trick.PublicPlay;
import mighty.model.Rank;
import mighty.model.StandardCard;
import mighty.model.Trump;

final class HonorGamble {

  private HonorGamble() {}

  static PlayDecision compareOpeningResponse(
      View view, PlayFacts facts, List<Action> legal, PlayDecision mighty, RulePlayPolicy policy) {
    return HonorGambleTrial.compareOpeningHonors(
        view, facts, mighty, openingHonorCandidates(view, facts, legal), policy);
  }

  static List<Action> openingHonorCandidates(View view, PlayFacts facts, List<Action> legal) {
    return ordinaryAttempts(view, facts, legal, true);
  }

  static boolean openingAceReturn(View view, PlayFacts facts, Action action) {
    var trump = view.contract().trump();
    return action.card() instanceof StandardCard ace
        && ace.rank() == Rank.ACE
        && ace.suit() == facts.conditions().leadSuit()
        && trump != Trump.NO_TRUMP
        && !trump.matches(ace.suit())
        && view.trick().get(0).action().card().points() > 0
        && !facts.cards().trumps().own().isEmpty();
  }

  /** 절대 순위 대신 미공개 상위와 합법적인 뒷자리 위협으로 후보를 비교합니다. */
  private static List<Action> ordinaryAttempts(
      View view, PlayFacts facts, List<Action> legal, boolean openingResponse) {
    var resources = facts.resources();
    return PlaySupport.ordinary(facts.winningActions(), view).stream()
        .filter(legal::contains)
        .filter(a -> ((StandardCard) a.card()).suit() == facts.conditions().leadSuit())
        .filter(a -> !a.card().equals(Rules.mighty(view.contract().trump())))
        .filter(
            a -> {
              var relation = outlook(view, facts, a);
              return facts.isSecured(new PublicPlay(view.self(), a))
                  || relation.upperAlreadyActed() > 0
                  || relation.clearsOnFollow()
                  // 사이드 A는 일반 상위가 없으므로 간 위험만 따로 비교합니다.
                  || (openingResponse && openingAceReturn(view, facts, a));
            })
        .sorted(
            java.util.Comparator.comparingInt((Action a) -> outlook(view, facts, a).upperBehind())
                .thenComparingInt(a -> resources.preservationCost(a.card())))
        .toList();
  }

  static PlayDecision choose(
      View view, PlayFacts facts, List<Action> legal, PlayDecision usual, RulePlayPolicy policy) {
    // 내 일반 수를 낸 뒤 아군 승리가 확보된다면 더 비싼 수로 아군의 상위까지 앞지를 이유가 없습니다.
    if (usual.action().card() instanceof StandardCard ordinary
        && !ordinary.equals(Rules.mighty(view.contract().trump()))
        && facts.winningActions().contains(usual.action())
        && facts.board().planAfter(view, usual.action()).leadProspect()
            == BoardInference.LeadProspect.OWN_SIDE) return usual;
    var candidate = candidate(view, facts, legal);
    if (candidate.isEmpty()) return usual;
    if (preserveDeclarerDuck(view, facts, usual.action(), candidate.get())) {
      return usual;
    }
    if (!facts.winningActions().contains(usual.action())
        && facts.isSecured(new PublicPlay(view.self(), candidate.get()))) {
      return new PlayDecision(
          candidate.get(), "상위의 가능한 보유 자리와 행동 순서상 이번 일반 승리를 확보하고 특수카드는 남깁니다.", true);
    }
    if (candidate.get().equals(usual.action())) {
      return usual;
    }
    return HonorGambleTrial.compare(view, facts, usual, candidate.get(), policy);
  }

  private static boolean preserveDeclarerDuck(
      View view, PlayFacts facts, Action usual, Action gamble) {
    var contractTrump = view.contract().trump();
    var declarer = view.context().declarer();
    var remaining = facts.remainingSeats();
    if (view.role() != Role.FRIEND
        || contractTrump == Trump.NO_TRUMP
        || contractTrump.matches(facts.conditions().leadSuit())
        || facts.teams().isAlly(view.trick().get(0).seat())
        || facts.trickPoints() != 0
        || usual.card().points() > 0
        || facts.winningActions().contains(usual)
        || gamble.card().points() == 0
        || !remaining.contains(declarer)
        || remaining.stream().filter(seat -> !facts.teams().isAlly(seat)).count() < 2
        || outlook(view, facts, gamble).upperBehind() == 0) {
      return false;
    }
    // 기루가 손패의 주력으로 추정되면 물패 구에 점수를 얹어 주공의 간을 강요하지 않습니다.
    var trumps = facts.cards().trumps();
    double retainedTrumps = trumps.expectedCount(declarer, facts);
    return retainedTrumps > trumps.remainingHand(declarer) - retainedTrumps;
  }

  public record AttemptOutlook(int upperAlreadyActed, int upperBehind, boolean clearsOnFollow) {}

  static AttemptOutlook outlook(View view, PlayFacts facts, Action action) {
    if (!(action.card() instanceof StandardCard card)) return new AttemptOutlook(0, 0, false);
    var higher =
        facts.cards().outsideCards(card.suit()).stream()
            .filter(
                c ->
                    !c.equals(Rules.mighty(view.contract().trump()))
                        && c.rank().value() > card.rank().value())
            .toList();
    var acted =
        view.trick().stream().map(PublicPlay::seat).collect(java.util.stream.Collectors.toSet());
    int before =
        (int)
            higher.stream()
                .filter(
                    c -> facts.locations().possibleHolders(c).stream().anyMatch(acted::contains))
                .count();
    int behind =
        (int)
            higher.stream()
                .filter(
                    c ->
                        facts.locations().possibleHolders(c).stream()
                            .anyMatch(
                                seat ->
                                    facts.remainingSeats().contains(seat)
                                        && facts.locations().mayPlay(seat, c, facts.conditions())))
                .count();
    boolean clears =
        !higher.isEmpty()
            && higher.stream()
                .allMatch(
                    c -> {
                      var holders = facts.locations().possibleHolders(c);
                      return !holders.isEmpty()
                          && holders.stream()
                              .allMatch(
                                  seat ->
                                      facts.remainingSeats().contains(seat)
                                          && facts
                                                  .locations()
                                                  .countRange(seat, card.suit())
                                                  .maximum()
                                              == 1);
                    });
    return new AttemptOutlook(before, behind, clears);
  }

  static Optional<Action> candidate(View view, PlayFacts facts, List<Action> legal) {
    if (view.trick().isEmpty() || facts.allyWinning() || view.role() == Role.UNDETERMINED)
      return Optional.empty();
    return ordinaryAttempts(view, facts, legal, false).stream()
        .filter(a -> !facts.isSuitTop(a.card()))
        .findFirst();
  }

  static boolean improvesHardContract(int samples, int usualWins, int gambleWins, int netGain) {
    // 기준 성공률의 절대 문턱 대신 같은 배분에서 성공 수와 정산 개선을 함께 확인합니다.
    return samples >= 16 && gambleWins >= usualWins + 2 && netGain > 0;
  }
}
