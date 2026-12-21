package mighty.ai.preparation;

import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import mighty.ai.evaluation.NoTrumpRebidRisk;
import mighty.ai.evaluation.PreparedRoundEvaluator;
import mighty.ai.play.PlayFacts;
import mighty.ai.play.RulePlayPolicy;
import mighty.data.CardParser;
import mighty.game.*;
import mighty.game.bidding.*;
import mighty.game.action.*;
import mighty.game.friend.CardFriend;
import mighty.game.trick.PublicPlay;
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

  @Test
  void keepJokerWhenBothHonorsFall() {
    checkThirdLead(false);
  }

  @Test
  void drawTheOutstandingHonorWhenItSurvives() {
    checkThirdLead(true);
  }

  private static void checkThirdLead(boolean concentrated) {
    var award = new Bid(16, Trump.DIAMOND);
    var self = new Seat(0);
    var seen = CardParser.parseList("S2 D2 D4 DK DA H2 H5 H10 HQ JK D5 D7 D10");
    var auction = new ArrayList<PublicBid>();
    auction.add(new PublicBid(self, new BidOffer(award)));
    for (int i = 1; i < 5; i++) auction.add(new PublicBid(new Seat(i), BidPass.INSTANCE));
    var plan = new DiscardPlanExplorer().explore(new DiscardView(self, award, seen, auction), award).stream()
        .map(DiscardPlanExplorer.Candidate::plan)
        .filter(p -> p.contract().equals(new Bid(17, Trump.NO_TRUMP)))
        .filter(p -> p.friend().equals(new CardFriend(CardParser.parse("SA"))))
        .filter(p -> p.openingLead().equals(Optional.of(CardParser.parse("DA"))))
        .filter(p -> p.secondLead().equals(Optional.of(CardParser.parse("DK"))))
        .filter(p -> p.discarded().containsAll(CardParser.parseList("H2 H10 HQ")))
        .findFirst().orElseThrow();
    // DQ와 C5의 위치만 바꾼다. 주공에게는 2구에서 관측하기 전까지 같은 상황이다.
    var rest = CardParser.parseList("D3 DQ S3 S4 S5 H4 H6 C6 C7 C8 D6 DJ C5 S6 S7 S8 H7 H8 H9 C9 "
        + "D8 C4 S9 S10 SJ SQ SK HJ HK HA SA D9 H3 C2 C3 C10 CJ CQ CK CA");
    var pool = new ArrayList<>(rest);
    if (concentrated) Collections.swap(pool, pool.indexOf(CardParser.parse("DQ")), pool.indexOf(CardParser.parse("C5")));
    var round = PreparedRoundEvaluator.createRound(seen.subList(0, 10), award, seen.subList(10, 13), pool, auction);
    round.takeKitty(self);
    PreparedRoundEvaluator.applyPreparation(round, plan);
    var policy = new RulePlayPolicy();
    for (String trick : List.of("DA D3 D6 D8 D9", concentrated ? "DK C5 DJ C4 H3" : "DK DQ DJ C4 H3")) {
      var view = round.currentView();
      var expected = CardParser.parseList(trick);
      assertEquals(expected.get(0), policy.choose(view).card());
      assertEquals(expected.get(0), policy.chooseForContractTrial(view).card());
      for (var card : expected)
        round.play(new PublicPlay(round.currentSeat().orElseThrow(), new StandardPlay((StandardCard) card, false)));
    }
    var view = round.currentView();
    assertEquals(self, view.self());
    assertEquals(!concentrated, new PlayFacts(view).isSuitTop(CardParser.parse("D10")));
    for (var action : List.of(policy.choose(view), policy.chooseForContractTrial(view))) {
      if (concentrated) assertEquals(new JokerLead(Suit.DIAMOND), action);
      else assertFalse(action instanceof JokerLead, action::toString);
    }
  }
}
