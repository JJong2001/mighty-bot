package mighty.ai.play;

import java.util.List;
import java.util.Optional;
import mighty.game.Role;
import mighty.game.action.Action;
import mighty.game.friend.CardFriend;
import mighty.game.observation.View;
import mighty.game.rule.Rules;
import mighty.game.trick.PublicPlay;
import mighty.model.StandardCard;

final class HonorGamble {

  private HonorGamble() {}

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
    if (!facts.winningActions().contains(usual.action())
        && facts.isSecured(new PublicPlay(view.self(), candidate.get()))) {
      return new PlayDecision(
          candidate.get(), "상위의 가능한 보유 자리와 행동 순서상 이번 일반 승리를 확보하고 특수카드는 남깁니다.", true);
    }
    PlayDecision control = usual;
    if (openingMightyFriend(view)) {
      if (facts.winningActions().contains(usual.action())
          && facts.isSecured(new PublicPlay(view.self(), usual.action()))
          && !usual.action().card().equals(Rules.mighty(view.contract().trump()))) {
        return usual;
      }
      control = mightyResponse(view, legal);
    } else if (candidate.get().equals(usual.action())) {
      return usual;
    }
    return HonorGambleTrial.compare(view, facts, control, candidate.get(), policy);
  }

  private static boolean openingMightyFriend(View view) {
    return view.role() == Role.FRIEND
        && view.trickNumber().isFirst()
        && view.trick().get(0).action().card() instanceof StandardCard lead
        && lead.points() == 0
        && view.friendSelection() instanceof CardFriend friend
        && friend.card().equals(Rules.mighty(view.contract().trump()))
        && view.hand().contains(friend.card());
  }

  private static PlayDecision mightyResponse(View view, List<Action> legal) {
    var mighty = Rules.mighty(view.contract().trump());
    return new PlayDecision(
        legal.stream().filter(a -> a.card().equals(mighty)).findFirst().orElseThrow(),
        "초구를 마이티로 받아 확실하게 선을 잡습니다.");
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
                            .anyMatch(facts.remainingSeats()::contains))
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
    var resources = new CardResources(view, facts);
    return PlaySupport.ordinary(facts.winningActions(), view).stream()
        .filter(legal::contains)
        .filter(a -> !a.card().equals(Rules.mighty(view.contract().trump())))
        .filter(a -> ((StandardCard) a.card()).suit() == facts.conditions().leadSuit())
        .filter(a -> !facts.isSuitTop(a.card()))
        .min(
            java.util.Comparator.comparingInt((Action a) -> outlook(view, facts, a).upperBehind())
                .thenComparingInt(a -> resources.preservationCost(a.card())));
  }

  static boolean improvesHardContract(int samples, int usualWins, int gambleWins, int netGain) {
    // 기준 성공률의 절대 문턱 대신 같은 배분에서 성공 수와 정산 개선을 함께 확인합니다.
    return samples >= 16 && gambleWins >= usualWins + 2 && netGain > 0;
  }
}
