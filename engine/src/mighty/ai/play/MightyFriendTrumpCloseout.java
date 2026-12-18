package mighty.ai.play;

import java.util.List;
import java.util.Optional;
import mighty.game.Role;
import mighty.game.action.Action;
import mighty.game.friend.CardFriend;
import mighty.game.observation.View;
import mighty.game.rule.Rules;
import mighty.game.trick.PublicPlay;
import mighty.model.Joker;
import mighty.model.StandardCard;
import mighty.model.Trump;

/** Spend the called Mighty when its cover converts the declarer's last side card into a trump run. */
final class MightyFriendTrumpCloseout {

  private MightyFriendTrumpCloseout() {}

  static Optional<PlayDecision> choose(View view, PlayFacts facts, List<Action> legal) {
    if (view.role() != Role.FRIEND || view.trick().isEmpty() || view.contract().trump() == Trump.NO_TRUMP
        || view.trickNumber().isLast() || facts.allyWinning()) return Optional.empty();

    var trump = view.contract().trump();
    var mighty = Rules.mighty(trump);
    var declarer = view.context().declarer();
    if (!view.friendSelection().equals(new CardFriend(mighty))
        || !facts.remainingSeats().contains(declarer)
        || trump.matches(facts.conditions().leadSuit())
        || !view.publicCardHistory().hasBeenPlayed(Joker.INSTANCE)) return Optional.empty();

    var mightyWin = facts.winningActions().stream()
        .filter(legal::contains).filter(a -> a.card().equals(mighty)).findFirst();
    if (mightyWin.isEmpty()) return Optional.empty();
    if (PlaySupport.ordinary(facts.winningActions(), view).stream()
        .filter(legal::contains)
        .anyMatch(action -> facts.isSecured(new PublicPlay(view.self(), action)))) {
      // An ordinary card can secure the same discard window without using Mighty.
      return Optional.empty();
    }

    var declarerResources = facts.locations().remainingResources(declarer);
    if (declarerResources.trumps().minimum() == 0 || declarerResources.nonTrumps().maximum() > 1)
      return Optional.empty();

    var outside = facts.cards().trumps().outside();
    int lowestDeclarer = outside.stream()
        .filter(c -> facts.locations().possibleHolders(c).contains(declarer))
        .mapToInt(c -> c.rank().value()).min().orElse(0);
    if (lowestDeclarer == 0) return Optional.empty();
    boolean outsideCanOvertake = outside.stream()
        .filter(c -> c.rank().value() >= lowestDeclarer)
        .anyMatch(c -> facts.locations().possibleHolders(c).stream()
            .anyMatch(seat -> !facts.teams().isAlly(seat)));
    // Every ordinary return in our hand must allow the declarer to take the lead.
    boolean ownCanBlockReturn = view.hand().stream()
        .filter(c -> c instanceof StandardCard card && trump.matches(card.suit()) && !c.equals(mighty))
        .map(StandardCard.class::cast)
        .anyMatch(c -> c.rank().value() >= lowestDeclarer);
    if (outsideCanOvertake || ownCanBlockReturn) return Optional.empty();

    return mightyWin.map(a -> new PlayDecision(a,
        "마이티로 야당 선을 끊어 주공의 마지막 사이드를 처리하고, 반환 뒤 남은 기루 승구로 끝냅니다.", true));
  }
}
