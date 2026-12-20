package mighty.ai.preparation;

import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import mighty.data.CardParser;
import mighty.ai.evaluation.PreparedRoundEvaluator;
import mighty.ai.play.RulePlayPolicy;
import mighty.application.round.RoundService;
import mighty.game.round.ChipEvaluation;
import mighty.game.*;
import mighty.game.action.StandardPlay;
import mighty.game.bidding.*;
import mighty.game.deal.DeckFactory;
import mighty.game.friend.*;
import mighty.game.observation.DiscardView;
import mighty.game.rule.*;
import mighty.model.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class DiscardPlanExplorerTest {
  @ParameterizedTest
  @CsvSource({
      "HK H7 S7 HA C4 S8 H10 JK HQ H9 SJ H6 SQ, DIAMOND, 20, HEART",
      "DA DQ CJ CA DJ DK S5 SA D4 C6 D7 CQ D6, HEART, 20, NO_TRUMP"
  })
  void sampledComparesFullBySettlementRatherThanStructuralRank(
      String cards, Trump awardedTrump, int points, Trump trump) {
    var seat = new Seat(0);
    var current = new Bid(16, Trump.NO_TRUMP);
    var auction = List.of(
        new PublicBid(seat, new BidOffer(new Bid(15, Trump.NO_TRUMP))),
        new PublicBid(new Seat(1), new BidOffer(new Bid(16, awardedTrump))),
        new PublicBid(new Seat(2), BidPass.INSTANCE), new PublicBid(new Seat(3), BidPass.INSTANCE),
        new PublicBid(new Seat(4), BidPass.INSTANCE), new PublicBid(seat, new BidOffer(current)),
        new PublicBid(new Seat(1), BidPass.INSTANCE));
    var view = new DiscardView(seat, current, CardParser.parseList(cards), auction);
    var seats = java.util.stream.IntStream.range(0, 5).mapToObj(Seat::new).toList();
    var balances = new HashMap<Seat, Integer>();
    seats.forEach(s -> balances.put(s, 40));
    try (var ledger = ChipEvaluation.bind(new ChipEvaluation.Table(seats, balances, 0), seat)) {
      var planner = new PreparationPlanner(new PreparedRoundEvaluator(() -> 0L));
      assertEquals(current, planner.chooseSampled(view, List.of(current)).contract());
      var plan = planner.chooseSampledConfirmed(view, List.of(current));
      var reads = new java.util.concurrent.atomic.AtomicInteger();
      var timed = new PreparationPlanner(new PreparedRoundEvaluator(
          () -> reads.getAndIncrement() == 0 ? 0L : 3_000_000_000L));
      assertEquals(current, timed.chooseSampledConfirmed(view, List.of(current)).contract());
      assertEquals(new Bid(points, trump), plan.contract());
      if (view.hand().containsAll(CardParser.parseList("DA DK DQ DJ D7 D6 D4 SA CA C6"))) {
        var kept = new ArrayList<>(view.hand());
        kept.removeAll(plan.discarded());
        var prefix = List.of(current);
        var beforeDiscard = PreparationDeclarations.discardDeclarations(view, current, prefix, plan);
        var published = new ArrayList<>(prefix);
        published.addAll(beforeDiscard);
        var afterDiscard = new mighty.game.observation.FriendView(
            seat, published.get(published.size() - 1), kept, plan.discarded(), published, auction);
        published.addAll(PreparationDeclarations.declarationSequence(afterDiscard, current, published, plan));
        var pool = new ArrayList<>(DeckFactory.create());
        pool.removeAll(view.hand());
        var replay = PreparedRoundEvaluator.createRound(
            view.hand().subList(0, 10), current, view.hand().subList(10, 13), pool, auction);
        replay.takeKitty(seat);
        PreparedRoundEvaluator.resolvePreparation(replay, plan);
        var opening = new RulePlayPolicy().choose(replay.currentView()).card();
        assertAll(
            () -> assertEquals(new CardFriend(Joker.INSTANCE), plan.friend(),
                "Recruit the outside Joker for the late club connection"),
            () -> assertTrue(kept.containsAll(CardParser.parseList("DA DK DQ DJ D7 D6 D4 SA")),
                "Keep all seven diamonds and Mighty as the return entry"),
            () -> assertTrue(kept.contains(CardParser.parse("C6")) || kept.contains(CardParser.parse("CA")),
                "Keep an available club to meet the Joker; do not pin an exact burial"),
            () -> assertTrue(CardParser.parseList("DA DK DQ DJ").contains(opening),
                () -> "Start the established diamond run before seeking the Joker in clubs; was " + opening + " plan=" + plan),
            () -> assertTrue(published.contains(new Bid(20, Trump.DIAMOND))
                && published.get(published.size() - 1).equals(new Bid(20, Trump.NO_TRUMP)),
                "Advertise the diamond run before finishing at full no-trump"));
      }
    }
  }

  @ParameterizedTest
  @CsvSource({
      "C2 SA CQ S8 S10 SQ DJ SK JK S7 DA C10 HK, DIAMOND, 17, SPADE, 18, NO_TRUMP, 17, SPADE, FIRST_TRICK, DJ HK S10, C2, false",
      "C2 SA C9 JK C4 S5 CK HA S4 C6 C8 D2 H10, HEART, 17, CLUB, 17, CLUB, 18, NO_TRUMP, SIDE_ENTRY, D2 H10 S4, HA, true",
      "SK DK D10 SA C8 D3 H10 D7 DA S9 C2 SJ C7, HEART, 16, NO_TRUMP, 16, NO_TRUMP, 18, DIAMOND, SPECIAL, C2 C7 C8, SK, false"
  })
  void confirmedTrialsRealizableMidrangeRoutesAndRequiresSettlementGain(
      String cards, Trump opposition, int wonAt, Trump denomination, int quickPoints, Trump quickTrump,
      int alternativePoints, Trump alternativeTrump, String route, String burial, String opening, boolean switches) {
    var seat = new Seat(0);
    var current = new Bid(wonAt, denomination);
    var auction = List.of(
        new PublicBid(seat, new BidOffer(new Bid(15, Trump.NO_TRUMP))),
        new PublicBid(new Seat(1), new BidOffer(new Bid(16, opposition))),
        new PublicBid(new Seat(2), BidPass.INSTANCE), new PublicBid(new Seat(3), BidPass.INSTANCE),
        new PublicBid(new Seat(4), BidPass.INSTANCE), new PublicBid(seat, new BidOffer(current)),
        new PublicBid(new Seat(1), BidPass.INSTANCE));
    var view = new DiscardView(seat, current, CardParser.parseList(cards), auction);
    var seats = java.util.stream.IntStream.range(0, 5).mapToObj(Seat::new).toList();
    var balances = new HashMap<Seat, Integer>();
    seats.forEach(s -> balances.put(s, 40));
    try (var ledger = ChipEvaluation.bind(new ChipEvaluation.Table(seats, balances, 0), seat)) {
      var planner = new PreparationPlanner(new PreparedRoundEvaluator(() -> 0L));
      var history = List.of(current);
      var standard = planner.chooseSampled(view, history);
      assertEquals(new Bid(quickPoints, quickTrump), standard.contract());
      var explorer = new DiscardPlanExplorer();
      var candidate = PreparationPlanner.midrangeAlternative(
          view, current, explorer, explorer.sampledCandidates(view, current), standard).orElseThrow();
      assertEquals(new Bid(alternativePoints, alternativeTrump), candidate.contract());
      assertEquals(route, candidate.reason());
      assertEquals(Set.copyOf(CardParser.parseList(burial)), Set.copyOf(candidate.discarded()));
      assertEquals(CardParser.parse(opening), candidate.openingLead().orElseThrow());
      assertEquals(switches ? candidate : standard, planner.chooseSampledConfirmed(view, history));
      var reads = new java.util.concurrent.atomic.AtomicInteger();
      var timed = new PreparationPlanner(new PreparedRoundEvaluator(
          () -> reads.getAndIncrement() == 0 ? 0L : 3_000_000_000L));
      assertEquals(new Bid(quickPoints, quickTrump), timed.chooseSampledConfirmed(view, history).contract());
    }
  }

  @Test
  void confirmedAcceptsClearMidrangeGainOnIdenticalDeals() {
    var seen = CardParser.parseList("SA SK SQ SJ S10 S9 CA DA HA JK CK DK HK");
    var buried = CardParser.parseList("CK DK HK");
    var lead = Optional.of((StandardCard) CardParser.parse("HA"));
    var current = new Bid(17, Trump.SPADE);
    var stay = new PreparationPlan(current, buried, SpecialFriend.NONE, "RUN", lead);
    var raise = new PreparationPlan(new Bid(18, Trump.NO_TRUMP), buried, SpecialFriend.NONE, "RUN", lead);
    var scores = new PreparedRoundEvaluator(() -> 0L);
    assertEquals(raise, scores.compareSampledFinalists(
        List.of(current), seen, List.of(stay), Optional.of(raise), List.of(), true));
    assertEquals(stay, scores.compareSampledFinalists(
        List.of(current), seen, List.of(stay), Optional.of(raise), List.of(), false));
  }

  @Test
  void sampledSoloRecoversWithBothControlsAndNoFriend() {
    var current = new Bid(16, Trump.NO_TRUMP);
    var seat = new Seat(0);
    var hand = CardParser.parseList("S2 SK S3 CA S4 SA HA CJ JK D6 H10 SQ DJ");
    var seats = java.util.stream.IntStream.range(0, 5).mapToObj(Seat::new).toList();
    var balances = new HashMap<Seat, Integer>();
    seats.forEach(s -> balances.put(s, 40));
    var planner = new PreparationPlanner();
    var view = new DiscardView(seat, current, hand);
    try (var ledger = ChipEvaluation.bind(new ChipEvaluation.Table(seats, balances, 0), seat)) {
      var chosen = planner.chooseSampled(view, List.of(current));
      assertEquals(current, chosen.contract());
      assertEquals(SpecialFriend.NONE, chosen.friend());
      assertEquals(CardParser.parse("D6"), chosen.openingLead().orElseThrow());
      assertTrue(Collections.disjoint(chosen.discarded(), CardParser.parseList("SA JK")));
    }
  }

  @Test
  void sampledSoloDoesNotAssumeAnExternalJokerIsControlled() {
    var current = new Bid(16, Trump.NO_TRUMP);
    var hand = CardParser.parseList("SK H9 SJ S9 SQ C6 SA CA S6 S10 HJ DJ D4");
    var chosen = new PreparationPlanner().chooseSampled(
        new DiscardView(new Seat(0), current, hand), List.of(current));
    assertEquals(new CardFriend(Joker.INSTANCE), chosen.friend());
  }

  @ParameterizedTest
  @CsvSource({
      "HK H7 S7 HA C4 S8 H10 JK HQ H9 SJ H6 SQ, HEART, C4 S7 S8",
      "DA DQ CJ CA DJ DK S5 SA D4 C6 D7 CQ D6, NO_TRUMP, C6 CJ S5"
  })
  void sampledBurialKeepsSideHonorsWithoutForcingFull(String cards, Trump trump, String burial) {
    var bid = new Bid(16, Trump.NO_TRUMP);
    var view = new DiscardView(new Seat(0), bid, CardParser.parseList(cards));
    var explorer = new DiscardPlanExplorer();
    var candidates = explorer.sampledCandidates(view, bid);
    assertTrue(candidates.stream().anyMatch(c -> c.plan().contract().equals(new Bid(20, trump))
        && c.plan().discarded().equals(CardParser.parseList(burial))));
    assertTrue(candidates.stream().anyMatch(c -> c.plan().contract().equals(bid)));
  }

  @Test
  void auctionAndLedgerUseTheSameRotationWhenASeatRests() {
    var seats = java.util.stream.IntStream.range(0, 6).mapToObj(Seat::new).toList();
    var active = seats.stream().filter(s -> s.index() != 1).toList();
    var balances = seats.stream().collect(java.util.stream.Collectors.toMap(s -> s, s -> 40));
    var self = seats.get(5);
    var auction = seats.stream().map(s -> new PublicBid(s, BidPass.INSTANCE)).toList();
    try (var scope = ChipEvaluation.bind(new ChipEvaluation.Table(active, balances, 0), self)) {
      var relative = DiscardCandidateComparison.relativeAuction(self, auction);
      assertEquals(List.of(1, 2, 3, 4, 0),
          relative.stream().map(b -> b.seat().index()).toList());
    }
  }

  @Test
  void opposingBidCannotCoverTwoSeparateBrokenSuits() {
    var bid = new Bid(16, Trump.CLUB);
    var auction = List.of(new PublicBid(new Seat(4), new BidOffer(new Bid(15, Trump.SPADE))),
        new PublicBid(new Seat(0), new BidOffer(bid)));
    var view = new DiscardView(new Seat(0), bid,
        CardParser.parseList("S2 S7 SJ D9 DQ HA C4 C5 CA JK S10 D2 HJ"), auction);
    var options = new DiscardPlanExplorer().explore(view, bid);
    assertTrue(options.stream().anyMatch(c -> c.plan().contract().equals(bid)));
    assertFalse(options.stream().anyMatch(c -> c.plan().contract().trump() == Trump.NO_TRUMP));
  }

  @Test
  void compareJokerLossSoloAndFullJokerFriendOnTheSameBurial() {
    var bid = new Bid(16, Trump.NO_TRUMP);
    var cards = CardParser.parseList("SA SK SQ SJ S10 DA DK DQ HA HK C4 C6 C9");
    var view = new DiscardView(new Seat(0), bid, cards);
    var plans = new DiscardPlanExplorer().explore(view, bid).stream()
        .map(DiscardPlanExplorer.Candidate::plan)
        .filter(p -> p.discarded().containsAll(CardParser.parseList("C4 C6 C9")))
        .filter(p -> p.contract().trump() == Trump.NO_TRUMP).toList();
    assertTrue(plans.stream().anyMatch(p -> p.friend() == SpecialFriend.NONE
        && p.contract().points() == 17 && p.openingLead().equals(Optional.of(CardParser.parse("HA")))));
    assertTrue(plans.stream().anyMatch(p -> p.contract().points() == 20
        && p.friend().equals(new CardFriend(Joker.INSTANCE))));
    assertFalse(plans.stream().anyMatch(p -> p.contract().points() == 20
        && p.friend() == SpecialFriend.NONE));
  }

  @Test
  void keepLongSideQueenWhenTwoSuitsCanBeCleared() {
    var bid = new Bid(15, Trump.SPADE);
    var view = new DiscardView(new Seat(0), bid,
        CardParser.parseList("S4 S5 S6 S8 S9 SK D6 D8 D9 DQ H2 C9 CJ"));
    var options = new DiscardPlanExplorer().explore(view, bid);
    assertTrue(options.stream().map(DiscardPlanExplorer.Candidate::plan)
        .anyMatch(p -> p.contract().equals(bid)
            && p.discarded().containsAll(CardParser.parseList("H2 C9 CJ"))
            && p.friend().equals(new CardFriend(CardParser.parse("DA")))
            && p.openingLead().equals(Optional.of(CardParser.parse("D6")))));
  }

  @Test
  void twoBrokenHonorLinesKeepTheSuitedContract() {
    var bid = new Bid(15, Trump.DIAMOND);
    var view = new DiscardView(new Seat(1), bid,
        CardParser.parseList("DQ S10 C2 C3 DA D6 CQ SJ D10 SA H8 S3 S2"));
    var plans = new DiscardPlanExplorer().explore(view, bid);
    assertTrue(plans.stream().anyMatch(c -> c.plan().contract().equals(bid)));
    assertFalse(plans.stream().anyMatch(c -> c.plan().contract().trump() == Trump.NO_TRUMP));
    assertEquals(bid, new DiscardPlanExplorer().sampled(view, bid).contract());
  }

  @Test
  void preserveDiamondEntriesWhileAttackingHearts() {
    var bid = new Bid(15, Trump.DIAMOND);
    var view = new DiscardView(new Seat(0), bid,
        CardParser.parseList("H6 S5 DA HQ DK HJ C5 DQ D3 JK HK C8 H5"));
    var plans = new DiscardPlanExplorer().explore(view, bid);
    assertTrue(plans.stream().anyMatch(c -> c.plan().contract().equals(bid)));
    assertTrue(plans.stream().map(DiscardPlanExplorer.Candidate::plan)
        .anyMatch(p -> p.contract().equals(new Bid(17, Trump.NO_TRUMP))
            && p.openingLead().orElseThrow().toCode().equals("HK")
            && p.discarded().containsAll(CardParser.parseList("C5 C8 S5"))));
  }

  @Test
  void shortSideAceThenConsecutiveTrumpsAgainstOutstandingAce() {
    var bid = new Bid(16, Trump.CLUB);
    var view = new DiscardView(new Seat(3), bid,
        CardParser.parseList("C4 DA CQ CK D2 C10 H8 DQ HA C3 DK H2 S7"));
    var plans = new DiscardPlanExplorer().explore(view, bid);
    assertTrue(plans.stream().map(DiscardPlanExplorer.Candidate::plan)
        .anyMatch(p -> p.contract().equals(bid) && p.openingLead().map(Card::toCode).orElse("").equals("HA")
            && p.secondLead().map(Card::toCode).orElse("").equals("CK")));
  }
  private static final Bid CURRENT = new Bid(16, Trump.DIAMOND);

  @Test
  void nestedChipDrawUsesTheSamePlanAsTheAuctionSampler() {
    var self = new Seat(0);
    var seats = java.util.stream.IntStream.range(0, 5).mapToObj(Seat::new).toList();
    var balances = new HashMap<Seat, Integer>();
    seats.forEach(s -> balances.put(s, 40));
    var award = new Bid(16, Trump.NO_TRUMP);
    var bid = new Bid(17, Trump.CLUB);
    var hand = CardParser.parseList("JK C10 C5 D8 C4 CJ H6 C2 H5 SK D2 SQ D9");
    var view = new DiscardView(self, bid, hand);
    var history = List.of(award, bid);
    var planner = new PreparationPlanner();
    var expected = planner.chooseSampled(view, history);
    try (var ledger = ChipEvaluation.bind(new ChipEvaluation.Table(seats, balances, 0), self);
         var draw = ChipEvaluation.synthetic()) {
      assertEquals(expected, planner.choose(view, award, history));
    }
  }

  @Test
  void comparesImmediateAceCallAndCashingSideAceBeforeTheSameCall() {
    var bid = new Bid(17, Trump.NO_TRUMP);
    var cards = CardParser.parseList("D2 D7 D10 DJ DK HA H9 C7 C9 S7 S9 SA JK");
    var plans = new DiscardPlanExplorer().explore(new DiscardView(new Seat(0), bid, cards), bid)
        .stream().map(DiscardPlanExplorer.Candidate::plan)
        .filter(p -> p.contract().equals(bid) && p.friend().equals(new CardFriend(CardParser.parse("DA"))))
        .filter(p -> Set.copyOf(p.discarded()).equals(Set.copyOf(CardParser.parseList("C7 C9 S7"))))
        .toList();
    assertTrue(plans.stream().anyMatch(p -> p.openingLead().orElseThrow().toCode().equals("D2")));
    assertTrue(plans.stream().anyMatch(p -> p.openingLead().orElseThrow().toCode().equals("HA")
        && p.secondLead().map(Card::toCode).orElse("").equals("D2")));
  }

  @ParameterizedTest
  @CsvSource({
    "16,SPADE,S8 C3 DK S10 S5 D10 DJ DQ SK D8 H7 S2 SJ,D10 D8 H7,DK,true",
    "16,DIAMOND,DQ DA C2 CK D10 H7 H10 DK H2 D9 H3 C6 CQ,H10 H2 H3,CK,false",
    "17,CLUB,JK C10 C5 D8 C4 CJ H6 C2 H5 SK D2 SQ D9,D2 D8 H5,SK,false"
  })
  void comparesSideHonorOpenings(int points, Trump trump, String cards, String buried,
      String lead, boolean call) {
    var bid = new Bid(points, trump);
    var view = new DiscardView(new Seat(0), bid, CardParser.parseList(cards));
    var options = new DiscardPlanExplorer().explore(view, bid);
    assertTrue(options.stream().anyMatch(c -> c.plan().contract().equals(bid)
        && Set.copyOf(c.plan().discarded()).equals(Set.copyOf(CardParser.parseList(buried)))
        && c.plan().openingLead().orElseThrow().toCode().equals(lead)
        && c.plan().friend().equals(new CardFriend(Rules.mighty(trump)))
        && c.secondCallsJoker() == call));
    if (cards.contains("JK")) assertTrue(options.stream().noneMatch(DiscardPlanExplorer.Candidate::secondCallsJoker));
  }

  @ParameterizedTest(name = "{0}")
  @CsvSource({
    "A,SA S7 DA DK DQ D8 D5 D2 HA H4 CK C3 JK,17,NO_TRUMP,H4 CK S7,NONE,C3,-",
    "B,SA DA DK DQ DJ D9 D7 D5 D3 D2 HA CA JK,20,NO_TRUMP,D2 D3 D5,NONE,DA,-",
    "C,SA S4 DK DQ DJ D10 D8 D5 D2 HA HK C3 JK,20,NO_TRUMP,C3 D2 D5,DA,D8,-",
    "D,SA DA DK DQ D9 D7 D5 D2 HK HQ HJ H3 JK,17,NO_TRUMP,HK HQ HJ,NONE,H3,-",
    "E,SA S5 DQ DJ D9 D7 D5 D2 HA HK CA C3 JK,17,NO_TRUMP,S5 HK C3,FIRST,D2,-",
    "G,SA S7 DA DK D10 D8 D5 D2 HK HQ H4 CJ C8,16,DIAMOND,S7 CJ C8,HA,H4,-",
    "H,S5 DK DQ DJ D9 D7 D5 D2 HA H3 CK C8 JK,16,DIAMOND,CK H3 S5,SA,HA,DK",
    "I,S8 S9 DA DK DQ DJ D9 D7 D5 D2 HA CK C3,20,DIAMOND,S8 S9 CK,SA,HA,C3",
    "J,S5 S7 DA DK D9 D7 D5 HK HQ H3 CA C8 C2,16,DIAMOND,S5 S7 C2,SA,CA,D5",
    "K,SA DA DQ DJ D8 D5 D2 HA HK H4 CQ C7 C3,17,NO_TRUMP,CQ C7 C3,JK,HA,D2"
  })
  void retainsPlan(String id, String cards, int points, Trump trump, String buried,
      String support, String first, String second) {
    var view = new DiscardView(new Seat(0), CURRENT, CardParser.parseList(cards));
    var candidates = new DiscardPlanExplorer().explore(view, CURRENT);
    FriendSelection friend = switch (support) {
      case "NONE" -> SpecialFriend.NONE;
      case "FIRST" -> SpecialFriend.FIRST_TRICK;
      default -> new CardFriend(CardParser.parse(support));
    };
    var options = candidates.stream().filter(c -> c.plan().contract().equals(new Bid(points, trump))
        && c.plan().friend().equals(friend) && c.purpose().primary() == Suit.DIAMOND).toList();
    var matches = options.stream().filter(c -> Set.copyOf(c.plan().discarded()).equals(Set.copyOf(CardParser.parseList(buried)))
        && c.plan().openingLead().orElseThrow().toCode().equals(first)
        && c.plan().secondLead().map(Card::toCode).orElse("-").equals(second)
        && c.secondCallsJoker() == second.equals("C3")).toList();
    assertEquals(1, matches.size(), () -> id + " " + options);
    validate(view, candidates);
  }

  @Test
  void sideAceCanKeepItsLowCardsWhileClearingDiamondsOrHearts() {
    var bid = new Bid(16, Trump.NO_TRUMP);
    var view = new DiscardView(new Seat(0), bid,
        CardParser.parseList("S6 SQ D4 CA S4 HQ SK S9 D3 JK C3 C7 H3"));
    var plans = new DiscardPlanExplorer().explore(view, bid);
    for (var cards : List.of("D3 D4 HQ", "D3 H3 HQ")) {
      assertTrue(plans.stream().anyMatch(c ->
          Set.copyOf(c.plan().discarded()).equals(Set.copyOf(CardParser.parseList(cards)))
              && c.plan().openingLead().orElseThrow().toCode().equals("CA")
              && c.plan().secondLead().map(Card::toCode).orElse("").equals("S4")));
    }
  }

  @Test
  void sampledUncontrolledNoTrumpRevisesBeforeReplayingTheSamePlan() {
    var bid = new Bid(15, Trump.NO_TRUMP);
    var hand = CardParser.parseList("S8 SQ H2 H10 HA D4 DQ C4 C6 C8 C9 CK CA");
    var plan = new PreparationPlanner().chooseSampled(new DiscardView(new Seat(0), bid, hand), List.of(bid));
    assertNotEquals(Trump.NO_TRUMP, plan.contract().trump());
    var pool = new ArrayList<>(DeckFactory.create());
    pool.removeAll(hand);
    var first = PreparedRoundEvaluator.createRound(hand.subList(0,10), bid, hand.subList(10,13), pool);
    var second = PreparedRoundEvaluator.createRound(hand.subList(0,10), bid, hand.subList(10,13), pool);
    first.takeKitty(new Seat(0));
    second.takeKitty(new Seat(0));
    var resolved = PreparedRoundEvaluator.resolvePreparation(first, plan);
    PreparedRoundEvaluator.applyPreparation(second, resolved);
    assertEquals(plan.contract(), second.contract());
    assertEquals(plan.friend(), second.friendSelection().orElseThrow());
    assertEquals(first.currentView(), second.currentView());
    assertEquals(plan.openingLead().orElseThrow(), new RulePlayPolicy().choose(second.currentView()).card());
  }

  @Test
  void canCallForTheMissingHonorAfterRemovingTheJoker() {
    var view = new DiscardView(new Seat(0), CURRENT,
        CardParser.parseList("SA DA DQ DJ D8 D5 D2 HA HK H4 CQ C7 C3"));
    assertTrue(new DiscardPlanExplorer().explore(view, CURRENT).stream().anyMatch(c ->
        c.plan().contract().equals(new Bid(17, Trump.NO_TRUMP)) && c.secondCallsJoker()
            && c.plan().friend().equals(new CardFriend(CardParser.parse("DK")))
            && c.plan().openingLead().orElseThrow().equals(CardParser.parse("DA"))
            && c.plan().secondLead().orElseThrow().equals(CardParser.parse("C3"))));
  }

  @Test
  void forcedNineteenKeepsALegalPlanWithoutSpecials() {
    var bid = new Bid(19, Trump.NO_TRUMP);
    var view = new DiscardView(new Seat(0), bid,
        CardParser.parseList("S7 S9 DA DK DQ D8 D5 D2 HA H4 CK C7 C3"));
    var plans = new DiscardPlanExplorer().explore(view, bid);
    assertEquals(1, plans.size());
    assertEquals(bid, plans.get(0).plan().contract());
    assertEquals(DiscardPlanExplorer.Route.HANDOFF, plans.get(0).purpose().route());
  }

  @Test
  void liveChipChoiceCarriesTheJokerCallThroughTheSecondLead() {
    var hand = CardParser.parseList("S8 S9 DA DK DQ DJ D9 D7 D5 D2 HA CK C3");
    var self = new Seat(0);
    var seats = java.util.stream.IntStream.range(0, 5).mapToObj(Seat::new).toList();
    var balances = new HashMap<Seat, Integer>();
    seats.forEach(s -> balances.put(s, 40));
    var pool = new ArrayList<>(DeckFactory.create());
    pool.removeAll(hand);
    Collections.shuffle(pool, new Random(1408008));
    var round = PreparedRoundEvaluator.createRound(hand.subList(0, 10), CURRENT,
        hand.subList(10, 13), pool);
    round.takeKitty(self);
    try (var scope = ChipEvaluation.bind(new ChipEvaluation.Table(seats, balances, 0), self)) {
      var service = RoundService.strategic();
      service.advance(round);
      service.advance(round);
      assertEquals(new Bid(20, Trump.DIAMOND), round.contract());
      assertEquals(new CardFriend(CardParser.parse("SA")), round.friendSelection().orElseThrow());
      for (int i = 0; i < 5; i++) service.advance(round);
      assertEquals(self, round.currentSeat().orElseThrow());
      var expected = new StandardPlay((StandardCard) CardParser.parse("C3"), true);
      assertEquals(expected, new RulePlayPolicy().chooseForContractTrial(round.currentView()));
      service.advance(round);
      assertEquals(expected, round.currentTrick().get(0).action());
    }
  }

  @Test
  void doesNotBreakEstablishedRunToManufactureAnotherPrimary() {
    var v = new DiscardView(new Seat(0), CURRENT,
        CardParser.parseList("SA DA DK DQ D9 D7 D5 D2 HK HQ HJ H3 JK"));
    var plans = new DiscardPlanExplorer().explore(v, CURRENT);
    assertFalse(plans.isEmpty());
    for (var c : plans) {
      assertEquals(Suit.DIAMOND, c.purpose().primary());
      assertTrue(Collections.disjoint(c.plan().discarded(), CardParser.parseList("DA DK DQ")));
      assertEquals(Suit.HEART, c.plan().openingLead().orElseThrow().suit());
    }
  }

  @Test
  void specialOnMainDoesNotAlsoCoverAnUnrelatedLoserForTwenty() {
    var v = new DiscardView(new Seat(0), CURRENT,
        CardParser.parseList("S5 DK DQ DJ D9 D7 D5 D2 HA H3 CK C8 JK"));
    var plans = new DiscardPlanExplorer().explore(v, CURRENT);
    assertTrue(plans.stream().anyMatch(c -> c.purpose().route() == DiscardPlanExplorer.Route.SPECIAL));
    assertFalse(plans.stream().anyMatch(c -> c.plan().contract().points() == 20));
  }

  @Test
  void aThirdRotationCanPromoteButAFourthIsOutsideTheWindow() {
    var third = DiscardLine.analyze(Suit.HEART, Trump.DIAMOND,
        CardParser.parseList("HJ H5 H4 H2"), List.of());
    assertEquals(3, third.rounds());
    assertEquals(1, third.promoted());
    assertFalse(DiscardLine.analyze(Suit.HEART, Trump.DIAMOND,
        CardParser.parseList("H10 H5 H4 H3 H2"), List.of()).developable());
  }

  @Test
  void fWithoutEitherSpecialCannotOperateNoTrump() {
    var v = new DiscardView(new Seat(0), CURRENT,
        CardParser.parseList("S7 S9 DA DK DQ D8 D5 D2 HA H4 CK C7 C3"));
    var candidates = new DiscardPlanExplorer().explore(v, CURRENT);
    assertFalse(candidates.isEmpty());
    assertTrue(candidates.stream().noneMatch(c -> c.plan().contract().trump() == Trump.NO_TRUMP));
  }

  @Test
  void supportRequiresAnOpposingBidInTheRelevantSuit() {
    var cards = CardParser.parseList("S5 S7 DA DK D9 D7 D5 HK HQ H3 CA C8 C2");
    var signal = new BidOffer(new Bid(16, Trump.HEART));
    for (int seat : List.of(0, 1)) {
      var v = new DiscardView(new Seat(0), new Bid(17, Trump.DIAMOND), cards,
          List.of(new PublicBid(new Seat(seat), signal)));
      var candidates = new DiscardPlanExplorer().explore(v, v.contract());
      assertEquals(seat == 1, candidates.stream().anyMatch(c ->
          c.purpose().side() == Suit.HEART && c.support() == 2));
    }
  }

  @Test
  void fixedSeedHandsKeepTheCurrentSuitAndLegalPlans() {
    var explorer = new DiscardPlanExplorer();
    for (int i = 0; i < 100; i++) {
      var deck = new ArrayList<>(DeckFactory.create());
      Collections.shuffle(deck, new Random(483000L + i));
      var hand = deck.subList(0, 13);
      var trump = Arrays.stream(Trump.values()).filter(t -> t != Trump.NO_TRUMP)
          .max(Comparator.comparingLong(t -> hand.stream()
              .filter(c -> c instanceof StandardCard s && t.matches(s.suit())).count())).orElseThrow();
      var v = new DiscardView(new Seat(0), new Bid(16, trump), hand);
      var candidates = explorer.explore(v, v.contract());
      assertTrue(candidates.stream().anyMatch(c -> c.plan().contract().equals(v.contract())));
      validate(v, candidates);
      if (i < 5) {
        Collections.reverse(hand);
        assertEquals(candidates, explorer.explore(new DiscardView(v.self(), v.contract(), hand), v.contract()));
      }
    }
  }

  private static void validate(DiscardView v, List<DiscardPlanExplorer.Candidate> candidates) {
    var unique = new HashSet<List<?>>();
    for (var c : candidates) {
      var plan = c.plan();
      var trump = plan.contract().trump();
      assertTrue(ContractChangeRules.canChange(v.contract(), v.contract(), plan.contract(), GamePhase.DISCARD));
      assertTrue(unique.add(List.of(plan.contract(), plan.discarded(), plan.friend(),
          plan.openingLead(), plan.secondLead(), c.secondCallsJoker())));
      var kept = new ArrayList<>(v.hand());
      kept.removeAll(plan.discarded());
      assertEquals(10, kept.size());
      assertFalse(plan.discarded().contains(Rules.mighty(trump)));
      assertFalse(plan.discarded().contains(Joker.INSTANCE));
      if (plan.friend() instanceof CardFriend f) assertFalse(v.hand().contains(f.card()));
      if (trump == Trump.NO_TRUMP) {
        assertTrue(kept.contains(Rules.mighty(trump))
            || plan.friend().equals(new CardFriend(Rules.mighty(trump))));
        assertTrue(kept.contains(Joker.INSTANCE) || plan.friend().equals(new CardFriend(Joker.INSTANCE))
            || c.secondCallsJoker());
      }
      var first = plan.openingLead().orElseThrow();
      assertTrue(LegalActions.legalActions(new LegalActionContext(kept, trump, new TrickNumber(1),
          List.of())).contains(new StandardPlay(first, false)));
      kept.remove(first);
      if (plan.secondLead().isPresent()) {
        assertTrue(LegalActions.legalActions(new LegalActionContext(kept, trump, new TrickNumber(2),
            List.of())).contains(new StandardPlay(plan.secondLead().get(), c.secondCallsJoker())));
      }
    }
  }
}
