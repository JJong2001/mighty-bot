package mighty.ai.preparation;

import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import mighty.ai.planning.SideSupport;
import mighty.data.CardParser;
import mighty.ai.play.RulePlayPolicy;
import mighty.game.*;
import mighty.game.action.StandardPlay;
import mighty.game.bidding.*;
import mighty.game.deal.DeckFactory;
import mighty.game.round.RoundState;
import mighty.game.trick.PublicPlay;
import mighty.game.friend.CardFriend;
import mighty.game.observation.DiscardView;
import mighty.game.rule.Rules;
import mighty.model.*;
import org.junit.jupiter.api.Test;

class MightyFriendSingletonOpeningTest {
  private static final Trump SPADE = Trump.SPADE;
  private static final CardFriend FRIEND = new CardFriend(Rules.mighty(SPADE));
  private static final List<Card> BURIED = CardParser.parseList("C2 C4 C5");
  private static final String REPORTED = "SJ S7 S6 S4 S3 DK HA HJ H9 H6";

  @Test void takesMasterBelowAlliedMightyAndKeepsIndependentRecovery() {
    assertEquals(Optional.of(CardParser.parse("DK")), cash(REPORTED, FRIEND));
    assertEquals(Optional.of(CardParser.parse("S3")), SideSupport.lowTrumpDraw(
        CardParser.parseList(REPORTED), SPADE));
    var seen = new ArrayList<>(CardParser.parseList(REPORTED));
    seen.addAll(BURIED);
    var bid = new Bid(15, SPADE);
    var view = new DiscardView(new Seat(0), bid, seen,
        List.of(new PublicBid(new Seat(0), new BidOffer(bid))));
    var explorer = new DiscardPlanExplorer();
    for (var candidates : List.of(explorer.explore(view,bid),explorer.sampledCandidates(view,bid))) {
      var matching = candidates.stream().map(DiscardPlanExplorer.Candidate::plan)
          .filter(p -> p.contract().equals(bid) && p.friend().equals(FRIEND)
              && Set.copyOf(p.discarded()).equals(Set.copyOf(BURIED))).toList();
      assertTrue(matching.stream().anyMatch(p -> p.openingLead().orElseThrow().equals(CardParser.parse("DK"))
          && p.secondLead().filter(CardParser.parse("S3")::equals).isPresent()));
      assertTrue(matching.stream().anyMatch(p -> p.openingLead().filter(CardParser.parse("HA")::equals).isPresent()
          && p.secondLead().filter(CardParser.parse("S3")::equals).isPresent()));
      assertTrue(matching.stream().noneMatch(p -> p.openingLead().filter(CardParser.parse("H6")::equals).isPresent()));
    }
  }

  @Test void doesNotReplaceAlternativePlansWhenVoidOrTrumpDrawValueDisappears() {
    assertTrue(cash(REPORTED.replace("H6","D6"), FRIEND).isEmpty(),
        "cashing K with a low diamond attached does not open a void");
    assertTrue(cash(REPORTED.replace("SJ","SA"), FRIEND).isEmpty(),
        "already master trump does not need this forcing draw route");
    assertTrue(cash(REPORTED.replace("HA","HQ"), FRIEND).isEmpty(),
        "without a separate recovery card other opening plans remain in charge");
    assertTrue(cash(REPORTED, new CardFriend(CardParser.parse("CA"))).isEmpty(),
        "scope control: the external ace must be the designated Mighty");
  }

  @Test void playPolicyCashesBeforeCallingAndSuppressesAvoidableMightyCover() {
    var self = new Seat(0);
    var seats = List.of(self, new Seat(1), new Seat(2), new Seat(3), new Seat(4));
    var order = PlayOrder.from(new TableLayout(GameMode.FIVE_PLAYER,seats), Set.copyOf(seats));
    var retained = CardParser.parseList(REPORTED);
    var deck = new ArrayList<>(DeckFactory.create());
    deck.removeAll(retained); deck.removeAll(BURIED);
    Collections.shuffle(deck, new Random(98290204L));
    var hands = new LinkedHashMap<Seat,List<Card>>();
    hands.put(self, retained);
    for (int s = 1; s < seats.size(); s++) hands.put(seats.get(s), List.copyOf(deck.subList((s - 1) * 10, s * 10)));
    // The reported shape had a synthetic deal where DA was the friend's only diamond.
    // Exchange unplayed D2/H2 to supply a genuinely legal immediate Mighty alternative.
    var third = new ArrayList<>(hands.get(seats.get(3))); var fourth = new ArrayList<>(hands.get(seats.get(4)));
    third.remove(CardParser.parse("H2")); third.add(CardParser.parse("D2"));
    fourth.remove(CardParser.parse("D2")); fourth.add(CardParser.parse("H2"));
    hands.put(seats.get(3),third); hands.put(seats.get(4),fourth);
    var round = RoundState.start(order, new BiddingResult(self,new Bid(15, SPADE)), hands, BURIED, List.of());
    round.takeKitty(self);
    round.discard(self, BURIED);
    round.chooseFriend(self, FRIEND);
    var policy = new RulePlayPolicy();
    var king = new StandardPlay((StandardCard)CardParser.parse("DK"), false);
    assertEquals(king, policy.choose(round.currentView()));
    assertEquals(king, policy.chooseForContractTrial(round.currentView()));
    round.play(new PublicPlay(self, king));
    round.play(new PublicPlay(seats.get(1), new StandardPlay((StandardCard)CardParser.parse("D3"), false)));
    round.play(new PublicPlay(seats.get(2), new StandardPlay((StandardCard)CardParser.parse("D5"), false)));
    assertNotEquals(FRIEND.card(), policy.choose(round.currentView()).card());
    var yielding = policy.chooseForContractTrial(round.currentView());
    assertNotEquals(FRIEND.card(), yielding.card());
    round.play(new PublicPlay(seats.get(3), yielding));
    round.play(new PublicPlay(seats.get(4), new StandardPlay((StandardCard)CardParser.parse("DQ"), false)));
    var low = new StandardPlay((StandardCard)CardParser.parse("S3"), false);
    assertEquals(low, policy.choose(round.currentView()));
    assertEquals(low, policy.chooseForContractTrial(round.currentView()));
  }
  private static Optional<StandardCard> cash(String hand, CardFriend friend) {
    return SideSupport.mightySingletonCash(CardParser.parseList(hand), BURIED, SPADE, friend);
  }
}
