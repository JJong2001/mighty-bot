package mighty.ai.preparation;

import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import mighty.ai.PersonalStrategyDefaults;
import mighty.ai.play.RulePlayPolicy;
import mighty.application.round.RoundService;
import mighty.data.CardParser;
import mighty.game.*;
import mighty.game.bidding.*;
import mighty.game.deal.DeckFactory;
import mighty.game.friend.CardFriend;
import mighty.game.observation.*;
import mighty.game.round.*;
import mighty.model.*;
import org.junit.jupiter.api.Test;

class NoTrumpJokerOpeningTest {
  static final Seat SELF = new Seat(0);
  static final Bid NT = new Bid(16, Trump.NO_TRUMP);
  static final CardFriend JOKER_FRIEND = new CardFriend(Joker.INSTANCE);

  private static StandardCard c(String s) { return (StandardCard) CardParser.parse(s); }

  @Test void rejectsLowLeadAndAllowsLegalMightyInsteadOfCountingAces() {
    var kept = CardParser.parseList("C8 S4 H4 D4 HJ H10 SA H3 D6 D9");
    var buried = CardParser.parseList("C4 C2 S10");
    assertTrue(NoTrumpJokerOpening.wins(kept, buried, c("SA")));
    assertFalse(NoTrumpJokerOpening.wins(kept, buried, c("H3")));
    assertFalse(NoTrumpJokerOpening.wins(kept, buried, c("S10")));
    assertEquals(c("SA"), NoTrumpJokerOpening.winner(kept, buried).orElseThrow());
    var low = new PreparationPlan(NT, buried, JOKER_FRIEND, "low", Optional.of(c("H3")));
    assertFalse(NoTrumpJokerOpening.permits(low, kept));
    assertNotEquals(JOKER_FRIEND, NoTrumpJokerOpening.finish(low, kept).friend());
  }

  @Test void externalMightyIsLiveAndBuriedRanksAreNotExternal() {
    var outside = CardParser.parseList("C8 S4 H4 D4 HJ H10 HA H3 D6 D9");
    var buried = CardParser.parseList("C4 C2 S10");
    assertFalse(NoTrumpJokerOpening.wins(outside, buried, c("HA")));
    var held = CardParser.parseList("C8 S4 H4 D4 HJ H10 HK H3 D6 D9");
    assertTrue(NoTrumpJokerOpening.wins(held, CardParser.parseList("SA HA C2"), c("HK")));
  }

  @Test void leavesNormalSeventeenNoTrumpTopThenCallCandidatesIntact() {
    var bid = new Bid(17, Trump.NO_TRUMP);
    var view = new DiscardView(SELF, bid, CardParser.parseList("SA SK SQ S10 S9 S8 DA D5 HA H9 C5 C4 C2"));
    var options = new DiscardPlanExplorer().explore(view, bid);
    assertTrue(options.stream().map(DiscardPlanExplorer.Candidate::plan)
        .anyMatch(p -> JOKER_FRIEND.equals(p.friend()) && p.openingLead().isPresent()
            && p.secondLead().isPresent()));
    assertTrue(options.stream().allMatch(p -> NoTrumpJokerOpening.permits(p.plan(),
        retained(view.hand(), p.plan().discarded()))));
  }

  @Test void excludesLowJokerRoutesBeforeLiveAndLightweightComparison() {
    var seen = CardParser.parseList("C8 C4 S4 H4 D4 HJ H10 C2 SA H3 D6 D9 S10");
    var view = new DiscardView(SELF, NT, seen);
    var explorer = new DiscardPlanExplorer();
    var live = explorer.explore(view, NT);
    var sampled = explorer.sampledCandidates(view, NT);
    assertTrue(live.stream().allMatch(p -> NoTrumpJokerOpening.permits(p.plan(),
        retained(seen, p.plan().discarded()))));
    assertTrue(sampled.stream().allMatch(p -> NoTrumpJokerOpening.permits(p.plan(),
        retained(seen, p.plan().discarded()))));
    var planner = new PreparationPlanner();
    for (var plan : List.of(planner.choose(view), planner.chooseSampledKeeping(view))) {
      assertTrue(NoTrumpJokerOpening.permits(plan, retained(seen, plan.discarded())), () -> ""+plan);
      assertNotEquals(mighty.game.friend.SpecialFriend.NONE, plan.friend(),
          "F02 is not an automatic solo fallback");
    }
  }

  private static List<Card> retained(List<Card> seen, List<Card> buried) {
    var kept = new ArrayList<>(seen);
    kept.removeAll(buried);
    return kept;
  }

  /** Exact published forced 16NT deal with ordinary live preparation and normal play. */
  @Test void replaysArchivedSixteenNoTrumpOpeningWithValidFriend() {
    var seed = 98170005L;
    var deck = new ArrayList<>(DeckFactory.create());
    Collections.shuffle(deck, new Random(seed));
    var rest = new ArrayList<>(deck.subList(10,53));
    Collections.shuffle(rest, new Random(seed * 21803));
    var seats = java.util.stream.IntStream.range(0,5).mapToObj(Seat::new).toList();
    var hands = new HashMap<Seat,List<Card>>();
    hands.put(SELF, List.copyOf(deck.subList(0,10)));
    for (int i=1; i<5; i++) hands.put(seats.get(i), List.copyOf(rest.subList(10*i-10,10*i)));
    var kitty = List.copyOf(rest.subList(40,43));
    var order = PlayOrder.from(new TableLayout(GameMode.FIVE_PLAYER,seats), Set.copyOf(seats));
    var auction = List.of(new PublicBid(SELF, new BidOffer(new Bid(15,Trump.NO_TRUMP))),
        new PublicBid(seats.get(1), new BidOffer(new Bid(16,Trump.HEART))),
        new PublicBid(seats.get(2),BidPass.INSTANCE), new PublicBid(seats.get(3),BidPass.INSTANCE),
        new PublicBid(seats.get(4),BidPass.INSTANCE), new PublicBid(SELF,new BidOffer(NT)),
        new PublicBid(seats.get(1),BidPass.INSTANCE));
    var balances = new LinkedHashMap<Seat,Integer>();
    seats.forEach(seat -> balances.put(seat,40));
    var table = new ChipEvaluation.Table(seats,balances,0);
    var old = System.getProperty(PersonalStrategyDefaults.F02);
    try {
      for (boolean live : List.of(false,true)) for (boolean enabled:List.of(false,true)) {
        System.setProperty(PersonalStrategyDefaults.F02, Boolean.toString(enabled));
        var round = RoundState.start(order,new BiddingResult(SELF,NT),hands,kitty,auction);
        var strategic = RoundService.strategic();
        var quick = new RoundService(new RuleDiscardPolicy(),new RuleFriendPolicy(),
            new RulePlayPolicy()::chooseForContractTrial);
        List<Card> buried;
        List<Card> kept;
        try (var ledger = ChipEvaluation.bind(table,SELF)) {
          strategic.advance(round);
          strategic.advance(round);
          var view = round.friendView(SELF);
          buried = view.discardedCards();
          kept = view.hand();
          strategic.advance(round);
          while (round.phase() != GamePhase.FINISHED)
            (!live && round.phase() == GamePhase.PLAY ? quick : strategic).advance(round);
        }
        var result = round.result().orElseThrow();
        var friend = round.friendSelection().orElseThrow();
        var lead = round.history().get(0).cards().get(0).action().card();
        if (enabled && result.contract().trump() == Trump.NO_TRUMP && JOKER_FRIEND.equals(friend)) {
          assertInstanceOf(StandardCard.class, lead);
          assertTrue(NoTrumpJokerOpening.wins(kept,buried,(StandardCard) lead));
        }
        try (var ledger = ChipEvaluation.bind(table,SELF);
             var draw = ChipEvaluation.withDraw(hands,kitty)) {
          System.out.println("F02 seed="+seed+" live="+live+" enabled="+enabled+" bids="+round.contractHistory()
              +" kitty="+kitty+" buried="+buried+" friend="+friend+" points="+result.teamPoints()
              +" actual="+ChipEvaluation.projection(result,friend==mighty.game.friend.SpecialFriend.NONE,SELF).immediate()
              +" tricks="+round.history());
        }
      }
    } finally {
      if (old == null) System.clearProperty(PersonalStrategyDefaults.F02);
      else System.setProperty(PersonalStrategyDefaults.F02, old);
    }
  }
}
