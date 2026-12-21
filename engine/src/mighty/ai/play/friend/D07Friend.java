package mighty.ai.play.friend;

import java.util.List;
import mighty.ai.play.PlayDecision;
import mighty.ai.play.PlayFacts;
import mighty.ai.play.PlaySupport;
import mighty.game.Role;
import mighty.game.action.Action;
import mighty.game.action.StandardPlay;
import mighty.game.bidding.Bid;
import mighty.game.friend.CardFriend;
import mighty.game.observation.View;
import mighty.game.trick.PublicPlay;
import mighty.model.Joker;
import mighty.model.Trump;

/** Bounded Joker timing experiment; independent of the declarer's private plan. */
public final class D07Friend {
  public static final String FLAG = "mighty.experimental.friendJokerManagement";

  private D07Friend() {}

  public static PlayDecision adjust(
      View view, PlayFacts facts, List<Action> allowed, PlayDecision baseline) {
    if (!Boolean.getBoolean(FLAG) || view.role() != Role.FRIEND
        || !view.hand().contains(Joker.INSTANCE) || view.trick().isEmpty()
        || view.trickNumber().isFirst() || view.trickNumber().isLast()
        || facts.conditions().jokerCalled()) return baseline;
    var winner = facts.currentWinner().orElseThrow();
    var legal = facts.legalActions().stream().filter(allowed::contains).toList();
    var ordinary = legal.stream().filter(a -> a instanceof StandardPlay p && !p.call()).toList();

    if (baseline.action().card() == Joker.INSTANCE
        && winner.seat().equals(view.context().declarer()) && facts.isAllyTrickSecured()) {
      // An actual low-card handoff in the requested suit can warrant an explicit takeover.
      var opener = view.trick().get(0);
      boolean explicit = view.friendSelection().equals(new CardFriend(Joker.INSTANCE))
          && opener.seat().equals(view.context().declarer())
          && opener.action() instanceof StandardPlay lead && !lead.call()
          && (lead.card().points() == 0 || PlaySupport.announcedReturnSuit(view)
              .filter(lead.card().suit()::equals).isPresent());
      if (explicit) return baseline;
      var passing = facts.passingActions(ordinary);
      if (!passing.isEmpty()) return new PlayDecision(PlaySupport.cheapest(passing, view),
          "D07-B: preserve Joker on a secured declarer winner", true);
    }

    // On the last effective follow trick, do not waste a secure, meaningful capture.
    // A safe ally or ordinary capture, or a live Mighty behind, still blocks the override.
    int alreadyWon = view.context().captured(view.context().declarer())
        + view.context().captured(view.self());
    boolean securesContract = alreadyWon < view.contract().points()
        && alreadyWon + facts.trickPoints() >= view.contract().points();
    if (view.trickNumber().value() == 9 && !facts.allyWinning()
        && securesContract
        && facts.winningActions().stream().noneMatch(ordinary::contains)
        && baseline.action().card() != Joker.INSTANCE) {
      return legal.stream().filter(a -> a.card() == Joker.INSTANCE)
          .filter(facts.winningActions()::contains)
          .filter(a -> facts.isSecured(new PublicPlay(view.self(), a)))
          .findFirst().map(a -> new PlayDecision(a,
              "D07-B: secure the contract before Joker expires", true)).orElse(baseline);
    }
    return baseline;
  }
}
