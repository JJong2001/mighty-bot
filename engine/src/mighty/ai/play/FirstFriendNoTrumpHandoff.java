package mighty.ai.play;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import mighty.game.Role;
import mighty.game.action.Action;
import mighty.game.action.StandardPlay;
import mighty.game.friend.SpecialFriend;
import mighty.game.observation.View;
import mighty.game.rule.Rules;
import mighty.model.Joker;
import mighty.model.StandardCard;
import mighty.model.Suit;
import mighty.model.Trump;

/** Let the opening friend cash an established side winner before returning the announced run. */
final class FirstFriendNoTrumpHandoff {

  private FirstFriendNoTrumpHandoff() {}

  static Optional<PlayDecision> choose(View view, PlayFacts facts, List<Action> legal) {
    if (view.role() != Role.DECLARER || view.contract().trump() != Trump.NO_TRUMP
        || view.friendSelection() != SpecialFriend.FIRST_TRICK || view.trick().isEmpty()
        || !view.hand().contains(Joker.INSTANCE)) return Optional.empty();

    var history = view.context().history();
    if (history.isEmpty() || history.size() > 2) return Optional.empty();
    var friend = facts.teams().friendSeat();
    if (friend.isEmpty() || !view.trick().get(0).seat().equals(friend.get())
        || !history.get(0).leader().equals(view.self())
        || history.stream().anyMatch(trick -> !trick.winner().equals(friend.get()))) {
      return Optional.empty();
    }
    var mighty = Rules.mighty(Trump.NO_TRUMP);
    if (!view.hand().contains(mighty)) return Optional.empty();
    Optional<Suit> announced = PlaySupport.announcedReturnSuit(view);
    if (announced.isEmpty()) return Optional.empty();
    Suit main = announced.get();
    var holding = view.hand().stream()
        .filter(StandardCard.class::isInstance).map(StandardCard.class::cast)
        .filter(card -> card.suit() == main && !card.equals(mighty)).toList();
    if (holding.size() < 4 || facts.cards().isVoid(friend.get(), main)) return Optional.empty();

    int high = holding.stream().mapToInt(card -> card.rank().value()).max().orElseThrow();
    var joker = legal.stream().filter(a -> a.card() instanceof Joker)
        .filter(facts.winningActions()::contains).findFirst();
    if (joker.isEmpty()) return Optional.empty();
    var winner = facts.currentWinner().orElseThrow();
    if (facts.conditions().leadSuit() != main) {
      if (!winner.seat().equals(friend.get()) || !facts.isSecured(winner)
          || facts.cards().outsideCards(main).stream().noneMatch(c -> c.rank().value() > high)
          || facts.locations().countRange(friend.get(), main).maximum() == 0) {
        return Optional.empty();
      }
      return facts.passingActions(PlaySupport.ordinary(legal, view)).stream()
          .filter(a -> a instanceof StandardPlay p && !p.call() && p.card().suit() != main)
          .min(Comparator.comparingInt(a -> ((StandardCard) a.card()).rank().value()))
          .map(a -> new PlayDecision(a, "확보된 사이드 구는 초구 프렌드에게 맡기고 조커는 공개한 주력의 반환에 남깁니다.", true));
    }

    // Use Joker rather than Mighty when the return actually draws higher ordinary cards.
    long drawn = view.trick().stream().map(p -> p.action().card())
        .filter(StandardCard.class::isInstance).map(StandardCard.class::cast)
        .filter(c -> c.suit() == main && c.rank().value() > high).count();
    boolean ordinaryCover = facts.winningActions().stream()
        .anyMatch(a -> a.card() instanceof StandardCard c && holding.contains(c));
    if (ordinaryCover || drawn == 0 || (drawn == 1 && facts.allyWinning())) return Optional.empty();
    return joker.map(a -> new PlayDecision(a, "주력 반환에서 조커로 외부 상위를 빼고 마이티는 선 회수에 남깁니다.", true));
  }
}
