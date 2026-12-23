package mighty.ai.play;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import mighty.game.Role;
import mighty.game.action.Action;
import mighty.game.action.StandardPlay;
import mighty.game.friend.CardFriend;
import mighty.game.observation.DeclarerInfo;
import mighty.game.observation.View;
import mighty.game.rule.Rules;
import mighty.model.Card;
import mighty.model.Joker;
import mighty.model.Rank;
import mighty.model.StandardCard;
import mighty.model.Trump;

/** The chosen opening suit and its ordinary top run are not new operating plans. */
public final class NoTrumpOpeningHonorSignal {
  public static final String OPTION = "mighty.experimental.noTrumpOpeningHonorSignal";

  private NoTrumpOpeningHonorSignal() {}

  static PlayDecision prefer(View view, List<Action> legal, PlayDecision base) {
    if (!applies(view) || !view.trickNumber().isFirst() || !view.trick().isEmpty()
        || !(base.action() instanceof StandardPlay lead) || lead.call()) return base;
    return encoded(view, view.hand(), lead.card())
        .map(card -> new StandardPlay(card, false))
        .filter(action -> !action.equals(base.action()) && legal.contains(action))
        .map(action -> new PlayDecision(action,
            "같은 문양의 연속 일반 탑에서 프렌드 종류에 맞는 초구 서열을 알립니다.",
            true, base.purpose()))
        .orElse(base);
  }

  /** Only recognize a replacement this policy could have made, not any winner in the suit. */
  public static boolean matches(View view, StandardCard intended, Card actual) {
    if (intended.equals(actual)) return true;
    if (!applies(view) || !(actual instanceof StandardCard played)
        || intended.suit() != played.suit()) return false;
    var original = new ArrayList<>(view.hand());
    view.context().history().forEach(trick -> trick.cards().stream()
        .filter(play -> play.seat().equals(view.self()))
        .forEach(play -> original.add(play.action().card())));
    return encoded(view, original, intended).filter(played::equals).isPresent();
  }

  private static boolean applies(View view) {
    return mighty.ai.PersonalStrategyDefaults.enabled(OPTION) && view.role() == Role.DECLARER
        && view.contract().trump() == Trump.NO_TRUMP
        && view.friendSelection() instanceof CardFriend named
        && (named.card() == Joker.INSTANCE || named.card().equals(Rules.mighty(Trump.NO_TRUMP)));
  }

  private static Optional<StandardCard> encoded(View view, List<Card> hand, StandardCard current) {
    var mighty = Rules.mighty(Trump.NO_TRUMP);
    if (current.equals(mighty) || current.points() == 0) return Optional.empty();
    var run = new ArrayList<StandardCard>();
    var ranks = Rank.values();
    for (int i = ranks.length - 1; i >= 0; i--) {
      var card = new StandardCard(current.suit(), ranks[i]);
      if (card.equals(mighty)) continue;
      if (!hand.contains(card) || card.points() != current.points()) break;
      run.add(card);
    }
    if (run.size() < 2 || !run.contains(current)) return Optional.empty();
    // An opening signal cannot also spend the card reserved for a prepared entry or sweep.
    var second = view.privateInfo() instanceof DeclarerInfo info ? info.secondLead() : Optional.<StandardCard>empty();
    if (((CardFriend) view.friendSelection()).card() == Joker.INSTANCE) {
      for (int i = run.size() - 1; i >= 0; i--) {
        var candidate = run.get(i);
        if (second.filter(candidate::equals).isEmpty()) return Optional.of(candidate);
      }
    }
    return run.stream().filter(card -> second.filter(card::equals).isEmpty()).findFirst();
  }
}
