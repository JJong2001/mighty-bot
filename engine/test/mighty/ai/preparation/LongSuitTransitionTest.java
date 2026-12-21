package mighty.ai.preparation;

import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import mighty.ai.evaluation.NoTrumpRebidRisk;
import mighty.data.CardParser;
import mighty.game.*;
import mighty.game.bidding.*;
import mighty.game.observation.*;
import mighty.model.*;
import org.junit.jupiter.api.Test;

class LongSuitTransitionTest {
  @Test
  void compareTwoVoidsWithOneVoidAndAnIndependentTop() {
    var bid = new Bid(16, Trump.SPADE);
    var hand = CardParser.parseList("S4 S7 S9 SQ DK DA H5 H6 H7 HJ C4 C6 JK");
    var view = new DiscardView(new Seat(0), bid, hand, List.of());
    var discards = new DiscardPlanExplorer().explore(view, bid).stream()
        .map(DiscardPlanExplorer.Candidate::plan)
        .filter(p -> p.contract().equals(bid) && p.friend() == mighty.game.friend.SpecialFriend.FIRST_TRICK)
        .filter(p -> p.openingLead().map(Card::toCode).orElse("").equals("H5"))
        .map(p -> Set.copyOf(p.discarded())).toList();
    for (var choice : List.of("C4 C6 DK", "C4 C6 HJ"))
      assertTrue(discards.contains(Set.copyOf(CardParser.parseList(choice))));
  }

  @Test
  void selfDirectedDrawAndReturnDependentDrawAreDifferentPlans() {
    var current = new Bid(16, Trump.DIAMOND);
    var auction = new ArrayList<PublicBid>();
    auction.add(new PublicBid(new Seat(0), new BidOffer(current)));
    for (int i = 1; i < 5; i++) auction.add(new PublicBid(new Seat(i), BidPass.INSTANCE));
    for (String special : List.of("JK", "SA")) {
      var seen = CardParser.parseList("S2 D2 D4 DK DA H2 H5 H10 HQ " + special + " D5 D7 D10");
      var view = new DiscardView(new Seat(0), current, seen, auction);
      var candidates = new DiscardPlanExplorer().explore(view, current);
      var runs = candidates.stream().map(DiscardPlanExplorer.Candidate::plan)
          .filter(p -> p.contract().equals(new Bid(17, Trump.NO_TRUMP))
              && p.openingLead().map(Card::toCode).orElse("").equals("DA")
              && p.secondLead().map(Card::toCode).orElse("").equals("DK")
              && p.reason().equals("RUN")).toList();
      assertEquals(special.equals("JK"), !runs.isEmpty());
      var upgrade = candidates.stream().map(DiscardPlanExplorer.Candidate::plan)
          .filter(p -> p.contract().equals(new Bid(18, Trump.DIAMOND)))
          .filter(p -> NoTrumpRebidRisk.requiresPreparedConfirmation(current, seen, p)).findFirst();
      assertTrue(upgrade.isPresent());
    }
  }
}
