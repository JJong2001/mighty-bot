package mighty.ai.evaluation;

import java.util.List;
import java.util.Optional;
import mighty.game.round.RoundResult;
import mighty.game.rule.Rules;
import mighty.game.trick.PublicTrick;
import mighty.model.Trump;

/** Observes completed simulated tricks only; it never supplies information to the player policy. */
public final class FriendTrumpEntryAudit {
  private static final int LAST_EARLY_TRICK = 4;

  private FriendTrumpEntryAudit() {}

  public enum Stage {
    NO_EARLY_FRIEND_LEAD,
    FRIEND_LED_OTHER,
    TRUMP_RETURN_NO_DECLARER_ENTRY,
    TRUMP_RETURN_OTHER_DECLARER_ENTRY,
    MIGHTY_ENTRY_NO_FOLLOWUP,
    MIGHTY_ENTRY_FOLLOWUP_LOST,
    MIGHTY_ENTRY_FOLLOWUP_WON
  }

  public static Optional<Stage> observe(RoundResult result, List<PublicTrick> tricks) {
    var trump = result.contract().trump();
    if (trump == Trump.NO_TRUMP || result.friend().isEmpty()
        || tricks.isEmpty()) return Optional.empty();
    var friend = result.friend().orElseThrow();
    var self = result.declarer();
    for (int i = 1; i < Math.min(LAST_EARLY_TRICK, tricks.size()); i++) {
      var trick = tricks.get(i);
      if (!trick.leader().equals(friend)) continue;
      var leadSuit = Rules.conditionsFor(trump, trick.number(), trick.cards().get(0).action()).leadSuit();
      if (!trump.matches(leadSuit)) return Optional.of(Stage.FRIEND_LED_OTHER);
      if (!trick.winner().equals(self)) return Optional.of(Stage.TRUMP_RETURN_NO_DECLARER_ENTRY);
      boolean mighty = trick.cards().stream().anyMatch(play -> play.seat().equals(self)
          && play.action().card().equals(Rules.mighty(trump)));
      if (!mighty) return Optional.of(Stage.TRUMP_RETURN_OTHER_DECLARER_ENTRY);
      if (i + 1 >= tricks.size()) return Optional.of(Stage.MIGHTY_ENTRY_NO_FOLLOWUP);
      var winner = tricks.get(i + 1).winner();
      return Optional.of(winner.equals(self) || winner.equals(friend)
          ? Stage.MIGHTY_ENTRY_FOLLOWUP_WON : Stage.MIGHTY_ENTRY_FOLLOWUP_LOST);
    }
    return tricks.size() >= LAST_EARLY_TRICK ? Optional.of(Stage.NO_EARLY_FRIEND_LEAD) : Optional.empty();
  }
}
