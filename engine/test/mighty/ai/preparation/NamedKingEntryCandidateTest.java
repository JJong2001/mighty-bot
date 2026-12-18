package mighty.ai.preparation;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import mighty.ai.planning.NamedKingEntryPlan;
import mighty.data.CardParser;
import mighty.game.Seat;
import mighty.game.bidding.Bid;
import mighty.game.friend.CardFriend;
import mighty.game.observation.DiscardView;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;

class NamedKingEntryCandidateTest {
  private static final Bid AWARD = new Bid(18, Trump.CLUB);

  @Test void sendsTheSameNamedEntryToLegalSuitedAndNoTrumpCandidates() {
    var plans = named("C8 D8 C6 SA CA DQ C9 C10 HQ JK HA C5 H9");
    for (var bid : List.of(AWARD, new Bid(19, Trump.NO_TRUMP), new Bid(20, Trump.CLUB),
        new Bid(20, Trump.NO_TRUMP))) {
      assertTrue(plans.stream().anyMatch(p -> p.contract().equals(bid)
          && p.friend().equals(new CardFriend(CardParser.parse("HK")))
          && p.openingLead().orElseThrow().equals(CardParser.parse("H9"))
          && !p.discarded().contains(CardParser.parse("HA"))), () -> "Missing " + bid + " " + plans);
    }
  }

  @Test void usesOtherSideSuitsAndNeverNamesAKingWeAlreadySaw() {
    var other = named("C8 H8 C6 SA CA HQ C9 C10 DQ JK DA C5 D9");
    assertTrue(other.stream().anyMatch(p -> p.friend().equals(new CardFriend(CardParser.parse("DK")))
        && p.openingLead().orElseThrow().equals(CardParser.parse("D9"))));
    var heldKing = named("C8 D8 C6 SA CA DQ C9 C10 HQ JK HA HK H9");
    assertTrue(heldKing.isEmpty());
  }

  @Test void excludesTheLongFragileClubsCaseWithoutBothEntryControls() {
    assertTrue(named("C10 SA CJ C4 C7 S9 CK SQ C2 C9 S4 C3 D2").isEmpty());
  }

  private static List<PreparationPlan> named(String hand) {
    var view = new DiscardView(new Seat(0), AWARD, CardParser.parseList(hand));
    return new DiscardPlanExplorer().explore(view, AWARD).stream()
        .map(DiscardPlanExplorer.Candidate::plan)
        .filter(p -> p.reason().equals(NamedKingEntryPlan.ROUTE)).toList();
  }
}