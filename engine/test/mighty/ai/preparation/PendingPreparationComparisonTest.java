package mighty.ai.preparation;

import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import java.util.stream.IntStream;
import mighty.ai.evaluation.PreparedRoundEvaluator;
import mighty.application.round.RoundService;
import mighty.data.CardParser;
import mighty.game.GamePhase;
import mighty.game.Seat;
import mighty.game.bidding.*;
import mighty.game.deal.DeckFactory;
import mighty.game.friend.CardFriend;
import mighty.game.observation.DiscardView;
import mighty.game.round.RoundSettlement;
import mighty.model.*;
import org.junit.jupiter.api.Test;

/** Paired reconstruction of the archived preparation choices, not an EV oracle. */
class PendingPreparationComparisonTest {
  private static final Seat SELF = new Seat(0);
  private static final Map<Seat,Integer> CHIPS = new LinkedHashMap<>();
  static { IntStream.range(0, 5).forEach(seat -> CHIPS.put(new Seat(seat), 40)); }
  private static final int SAMPLES = 32;

  @Test
  void compareTheTwoArchivedLongSpadePlansWithMatchedSideSuitSwap() {
    compare(99, "S4 S7 S9 SQ SA D2 H6 H8 C2 C9 CJ CA JK", "D2 H6 H8", "SK",
        new Bid(16, Trump.NO_TRUMP), List.of(), false);
    compare(100, "S4 S7 S9 SQ SA H2 D6 D8 C2 C9 CJ CA JK", "H2 D6 D8", "SK",
        new Bid(16, Trump.NO_TRUMP), List.of(), true);
  }

  @Test
  void compareSisterKittyPlansWithoutReusingTheAdjudicatedHeartKingAnswer() {
    var suit = Trump.HEART;
    var bid = new Bid(18, Trump.NO_TRUMP);
    var auction = new ArrayList<PublicBid>();
    for (int level = 15; level < 18; level++) {
      auction.add(new PublicBid(SELF, new BidOffer(new Bid(level, Trump.NO_TRUMP))));
      auction.add(new PublicBid(new Seat(1), new BidOffer(new Bid(level + 1, suit))));
      if (level == 15) for (int seat = 2; seat < 5; seat++)
        auction.add(new PublicBid(new Seat(seat), BidPass.INSTANCE));
    }
    auction.add(new PublicBid(SELF, new BidOffer(bid)));
    auction.add(new PublicBid(new Seat(1), BidPass.INSTANCE));
    compare(32, "SA SK SJ S3 HA H3 CA CK C7 JK D2 DJ DQ", "D2 DJ DQ", "SQ", bid, auction, false);
    compare(33, "SA SK SJ S3 HA H3 CA CK C7 JK HK D2 D4", "H3 D2 D4", "HQ", bid, auction, false);
  }

  @Test
  void compareKeepingAnAwardedUnsupportedNoTrumpAgainstARealSuitedCandidate() {
    var award = new Bid(15, Trump.NO_TRUMP);
    var seen = CardParser.parseList("SA SJ S8 S3 DJ D5 D4 D2 H10 C4 D3 H2 C2");
    var view = new DiscardView(SELF, award, seen);
    var live = new PreparationPlanner().choose(view, award, List.of(award));
    var options = new DiscardPlanExplorer().explore(view, award);
    var diamonds = options.stream().filter(c -> c.plan().contract().trump() == Trump.DIAMOND)
        .min(DiscardPlanExplorer.preference(view)).map(DiscardPlanExplorer.Candidate::plan);
    var noTrump = live.contract().trump() == Trump.NO_TRUMP ? Optional.of(live)
        : options.stream().filter(c -> c.plan().contract().equals(award))
            .min(DiscardPlanExplorer.preference(view)).map(DiscardPlanExplorer.Candidate::plan);
    System.out.printf("PREP_PLAN row=107 live=%s diamonds=%s noTrump=%s%n", live, diamonds, noTrump);
    assertTrue(noTrump.isPresent(), "The archived award must have an executable counterfactual arm");
    var fallback = new PreparationPlan(new Bid(17, Trump.DIAMOND), CardParser.parseList("C2 H10 H2"),
        new CardFriend(Joker.INSTANCE), "legal witness only",
        Optional.of((StandardCard) CardParser.parse("SA")), Optional.empty());
    // This is a proposed legal witness, not a candidate claimed to exist in the engine.
    var testedDiamonds = diamonds.orElse(fallback);
    System.out.printf("PREP_WITNESS row=107 generated=%b preparation=%s%n", diamonds.isPresent(), testedDiamonds);
    comparePrepared(107, seen, award, List.of(), testedDiamonds, noTrump.orElseThrow(), false, 24);
  }

  @Test
  void comparesTheHighNoTrumpKittyVariantsWithTheirOriginalAward() {
    var bid = new Bid(17,Trump.NO_TRUMP);
    var auction = List.of(new PublicBid(new Seat(1),new BidOffer(new Bid(16,Trump.CLUB))));
    var hand="SA SK S5 S3 D10 HA HK HQ H2 JK ";
    compareArchivePlan(43,hand+"D2 D3 D4",bid,auction,expected(17,"D10 D2 D3","SQ","S3",null,null));
    compareArchivePlan(44,hand+"D2 D3 H4",bid,auction,expected(20,"D10 D2 D3","SQ","S3",null,Suit.HEART));
    compareArchivePlan(45,hand+"D2 D3 S9",bid,auction,expected(20,"D10 D2 D3","SQ","S3",null,Suit.SPADE));
    compareArchivePlan(46,hand+"D2 D3 C2",bid,auction,expected(17,"D10 D2 D3","CA","C2",null,null));
    compareArchivePlan(41,hand+"D2 D3 D4",new Bid(16,Trump.HEART),List.of(),
        expected(17,"D10 D2 D3","SQ","S3",null,null));
  }

  @Test
  void comparesBlockedDiamondAndSpreadNoTrumpPreparationVariants() {
    var award = new Bid(16,Trump.DIAMOND);
    compareArchivePlan(103,"D3 D6 D7 D8 D9 DJ DQ C6 CA JK H2 H4 S2",award,List.of(),
        expected(17,"H2 H4 S2","DA","D3",null,null));
    compareArchivePlan(105,"S4 S8 D3 D4 D5 D6 D9 DQ DK C10 CA JK H3",award,List.of(),
        expected(17,"C10 H3 S4","DA","D3",null,null));
    var no15 = new Bid(15,Trump.NO_TRUMP);
    compareArchivePlan(77,"SA SK SJ S3 HA H3 CA CK C7 JK D2 D4 D6",no15,List.of(),
        expected(15,"D2 D4 D6","SQ","CA","CK",null));
    var seen = CardParser.parseList("S4 SA D6 DQ DK C6 CK H3 H7 JK SK D3 H2");
    var buried = CardParser.parseList("H2 H3 H7");
    var kept = new ArrayList<>(seen);
    kept.removeAll(buried);
    var friend = new RuleFriendPolicy().choose(
        new mighty.game.observation.FriendView(SELF,no15,kept,buried));
    var live = new PreparationPlan(no15,buried,friend,"current standalone friend");
    var expected = expected(15,"H2 H3 H7","DA",null,null,null);
    System.out.printf("PREP_PLAN row=86 live=%s, archivedArm=%s%n",live,expected);
    comparePrepared(86,seen,no15,List.of(),expected,live,false,20);
  }

  private static PreparationPlan expected(int level,String buried,String friend,String opening,
      String second,Suit publicReturn) {
    Optional<StandardCard> first = Optional.ofNullable(opening).map(code -> (StandardCard) CardParser.parse(code));
    Optional<StandardCard> next = Optional.ofNullable(second).map(code -> (StandardCard) CardParser.parse(code));
    return new PreparationPlan(new Bid(level,Trump.NO_TRUMP),CardParser.parseList(buried),
        new CardFriend(CardParser.parse(friend)),"archived route witness",first,next,Optional.ofNullable(publicReturn));
  }

  private static void compareArchivePlan(int row,String hand,Bid award,List<PublicBid> auction,PreparationPlan fixed) {
    var seen=CardParser.parseList(hand);
    var view=new DiscardView(SELF,award,seen,auction);
    var live=new PreparationPlanner().choose(view,award,List.of(award));
    var options=new DiscardPlanExplorer().explore(view,award).stream()
        .map(DiscardPlanExplorer.Candidate::plan).filter(p -> p.contract().equals(fixed.contract())).toList();
    var same=options.stream().filter(p -> p.friend().equals(fixed.friend())
        && Set.copyOf(p.discarded()).equals(Set.copyOf(fixed.discarded()))).toList();
    System.out.printf("PREP_PLAN row=%d live=%s, archivedArm=%s, sameContract=%d sameFriendAndBurial=%s%n",
        row,live,fixed,options.size(),same);
    comparePrepared(row,seen,award,auction,fixed,live,false,20);
  }


  @Test
  void comparesTumblePreparedFriendAgainstTheStandaloneDiamondAceChoice() {
    compareArchivePlan(86,"S4 SA D6 DQ DK C6 CK H3 H7 JK SK D3 H2",
        new Bid(15,Trump.NO_TRUMP),List.of(),expected(15,"H2 H3 H7","DA","C6",null,null));
  }

  @Test
  void comparesKeepingPromotableClubQueenAfterTheActualPublicConversion() {
    var award = new Bid(15,Trump.HEART);
    var current = new Bid(17,Trump.NO_TRUMP);
    var seen = CardParser.parseList("D7 DK C3 HJ S7 HA CA H9 SA HK SK DA CQ");
    var auction = List.of(new PublicBid(new Seat(3),new BidOffer(new Bid(13,Trump.HEART))),
        new PublicBid(new Seat(4),BidPass.INSTANCE),
        new PublicBid(SELF,new BidOffer(award)),new PublicBid(new Seat(1),BidPass.INSTANCE),
        new PublicBid(new Seat(2),BidPass.INSTANCE),new PublicBid(new Seat(3),BidPass.INSTANCE));
    var view = new DiscardView(SELF,current,seen,auction);
    var live = new PreparationPlanner().choose(view,award,List.of(award,current));
    var fixed = expected(17,"D7 HJ S7","CK","C3",null,null);
    var options = PreparedCandidateFixture.plans(view,award).stream().filter(p -> p.contract().equals(current)).toList();
    System.out.printf("PREP_PLAN row=96 live=%s witness=%s exact=%b sameContract=%d%n",live,fixed,
        options.stream().anyMatch(p -> p.friend().equals(fixed.friend())
            && Set.copyOf(p.discarded()).equals(Set.copyOf(fixed.discarded()))),options.size());
    comparePreparedAtCurrent(96,seen,award,current,auction,fixed,live,false,24);
  }

  @Test
  void comparesTheIndependentReturnAndImmediateClubEntryOnTheSamePreparation() {
    var award = new Bid(15,Trump.HEART);
    var seen = CardParser.parseList("S4 SA DA C2 C4 H6 H9 HQ HA JK D4 HK CA");
    var auction = List.of(new PublicBid(SELF,new BidOffer(award)));
    var own = seen.subList(0,10);
    var kitty = seen.subList(10,13);
    var pool = new ArrayList<>(DeckFactory.create());
    pool.removeAll(seen);
    var service=RoundService.strategic();
    var exemplar=PreparedRoundEvaluator.createRound(own,award,kitty,pool,auction);
    exemplar.takeKitty(SELF);
    service.advance(exemplar);
    var afterDiscard=exemplar.contractHistory();
    var discarded=exemplar.friendView(SELF).discardedCards();
    service.advance(exemplar);
    var last=exemplar.contractHistory();
    var friend=exemplar.friendSelection().orElseThrow();
    var opening=new mighty.ai.play.RulePlayPolicy().choose(exemplar.currentView()).card();
    var d4=(StandardCard) CardParser.parse("D4");
    System.out.printf("PREP_ACTUAL row=101 history=%s friend=%s buried=%s opening=%s%n",last,friend,discarded,opening);
    if(exemplar.contract().trump()!=Trump.NO_TRUMP || discarded.contains(d4) || !(opening instanceof StandardCard actual)) return;
    var before=List.copyOf(afterDiscard.subList(1,afterDiscard.size()));
    var after=List.copyOf(last.subList(afterDiscard.size(),last.size()));
    var a = new PreparedRoundEvaluator.ResolvedPreparation(before,discarded,after,friend,
        Optional.of(d4),Optional.empty(),Optional.empty());
    var b = new PreparedRoundEvaluator.ResolvedPreparation(before,discarded,after,friend,
        Optional.of(actual),Optional.empty(),Optional.empty());
    int better=0,tie=0,worse=0,delta=0;
    for(int i=0;i<24;i++){
      var draw=new ArrayList<>(pool);
      Collections.shuffle(draw,new Random(101700L+i));
      int x=openingPairScore(own,kitty,draw,award,auction,service,a);
      int y=openingPairScore(own,kitty,draw,award,auction,service,b);
      int d=x-y; delta+=d;
      if(d>0)better++; else if(d<0)worse++; else tie++;
    }
    System.out.printf("PREP_OPENING_PAIR row=101 left=D4 right=%s n=24 better=%d tie=%d worse=%d delta=%d%n",
        opening,better,tie,worse,delta);
  }

  private static int openingPairScore(List<Card> own,List<Card> kitty,List<Card> draw,Bid award,
      List<PublicBid> auction,RoundService service,PreparedRoundEvaluator.ResolvedPreparation plan) {
    var round=PreparedRoundEvaluator.createRound(own,award,kitty,draw,auction);
    round.takeKitty(SELF);
    PreparedRoundEvaluator.applyPreparation(round,plan);
    var result=service.playToEnd(round);
    return RoundSettlement.settle(result,plan.friend()==mighty.game.friend.SpecialFriend.NONE,
        CHIPS,0,new Random(2026)).net(SELF);

  }

  @Test
  void widensTheRemainingLowKittyAndSpreadWitnesses() {
    var bid = new Bid(17,Trump.NO_TRUMP);
    var auction = List.of(new PublicBid(new Seat(1),new BidOffer(new Bid(16,Trump.CLUB))));
    var seen = CardParser.parseList("SA SK S5 S3 D10 HA HK HQ H2 JK D2 D3 D4");
    var actual = new PreparationPlanner().choose(new DiscardView(SELF,bid,seen,auction),bid,List.of(bid));
    var expected = expected(17,"D10 D2 D3","SQ","S3",null,null);
    comparePreparedAtCurrent(1043,seen,bid,bid,auction,expected,actual,false,32,true);
    var no15=new Bid(15,Trump.NO_TRUMP);
    var spread=CardParser.parseList("SA SK SJ S3 HA H3 CA CK C7 JK D2 D4 D6");
    var live=new PreparationPlanner().choose(new DiscardView(SELF,no15,spread),no15,List.of(no15));
    System.out.printf("PREP_PLAN row=1077 actual=%s%n",live);
    comparePrepared(1077,spread,no15,List.of(),expected(15,"D2 D4 D6","SQ","CA","CK",null),live,false,32);
  }
  private record Played(int immediate, boolean succeeded) {}

  private static void compare(int row, String cards, String burial, String called,
      Bid bid, List<PublicBid> auction, boolean swapSideSuits) {
    var seen = CardParser.parseList(cards);
    var view = new DiscardView(SELF, bid, seen, auction);
    var live = new PreparationPlanner().choose(view, bid, List.of(bid));
    var friend = new CardFriend(CardParser.parse(called));
    var buried = CardParser.parseList(burial);
    var plans = new DiscardPlanExplorer().explore(view, bid).stream()
        .filter(c -> c.plan().contract().equals(bid) && c.plan().friend().equals(friend))
        .sorted(DiscardPlanExplorer.preference(view)).map(DiscardPlanExplorer.Candidate::plan).toList();
    // #32/33 only prescribe the named friend, not what to bury. If no matching generated
    // plan exists, use the live burial, unless that would bury or duplicate the called card.
    var chosen = (row == 32 || row == 33)
        ? plans.stream().findFirst().orElseGet(() -> new PreparationPlan(bid, live.discarded(), friend, "archived friend only"))
        : plans.stream().filter(p -> Set.copyOf(p.discarded()).equals(Set.copyOf(buried))).findFirst()
            .orElseGet(() -> new PreparationPlan(bid, buried, friend, "archived choice"));
    System.out.printf("PREP_PLAN row=%d live=%s, archivedArm=%s, matchingFriendCandidates=%d, exactArmGenerated=%b%n",
        row, live, chosen, plans.size(), plans.contains(chosen));
    assertFalse(seen.contains(friend.card()), "The named friend must be a different seat");
    comparePrepared(row, seen, bid, auction, chosen, live, swapSideSuits, SAMPLES);
  }

  private static void comparePrepared(int row, List<Card> seen, Bid bid, List<PublicBid> auction,
      PreparationPlan chosen, PreparationPlan live, boolean swapSideSuits, int samples) {
    comparePreparedAtCurrent(row,seen,bid,bid,auction,chosen,live,swapSideSuits,samples);
  }

  private static void comparePreparedAtCurrent(int row,List<Card> seen,Bid bid,Bid current,
      List<PublicBid> auction,PreparationPlan chosen,PreparationPlan live,boolean swapSideSuits,int samples) {
    comparePreparedAtCurrent(row,seen,bid,current,auction,chosen,live,swapSideSuits,samples,false);
  }

  private static void comparePreparedAtCurrent(int row,List<Card> seen,Bid bid,Bid current,
      List<PublicBid> auction,PreparationPlan chosen,PreparationPlan live,boolean swapSideSuits,int samples,
      boolean qualifyClubBid) {
    var unseen = new ArrayList<>(DeckFactory.create());
    if (swapSideSuits) unseen.replaceAll(PendingPreparationComparisonTest::swapSides);
    assertTrue(unseen.removeAll(seen));
    assertEquals(40, unseen.size());
    var own = seen.subList(0, 10);
    var kitty = seen.subList(10, 13);
    assertEquals(10, own.size());
    var service = RoundService.strategic();
    int better=0, equal=0, worse=0, delta=0, fixedWins=0, liveWins=0;
    int count=0, attempts=0;
    var evaluator=new mighty.ai.bidding.BiddingHandEvaluator();
    for (; count < samples && attempts < 8_000; attempts++) {
      var shuffled = new ArrayList<>(unseen);
      Collections.shuffle(shuffled, new Random((row == 100 ? 99 : row) * 1000L + attempts));
      if(qualifyClubBid && evaluator.assess(mighty.ai.bidding.BiddingHand.from(shuffled.subList(0,10))).stream()
          .noneMatch(a -> a.trump()==Trump.CLUB && a.canCompete() && a.ceilingPoints()>=16)) continue;
      count++;
      var fixed = run(own, kitty, shuffled, chosen, bid, current, auction, service);
      var actual = run(own, kitty, shuffled, live, bid, current, auction, service);
      int d = fixed.immediate() - actual.immediate();
      delta += d;
      if (d > 0) better++; else if (d < 0) worse++; else equal++;
      fixedWins += fixed.succeeded() ? 1 : 0;
      liveWins += actual.succeeded() ? 1 : 0;
    }
    assertEquals(samples,count,"Enough qualified deals");
    System.out.printf("PREP_PAIR row=%d n=%d fixed_better=%d tie=%d live_better=%d delta=%d fixed_wins=%d live_wins=%d%n",
        row, samples, better, equal, worse, delta, fixedWins, liveWins);
  }

  private static Played run(List<Card> own, List<Card> kitty, List<Card> pool, PreparationPlan plan,
      Bid bid, Bid current, List<PublicBid> auction, RoundService service) {
    var round = PreparedRoundEvaluator.createRound(own, bid, kitty, pool, auction);
    if(!bid.equals(current)) round.reviseContract(SELF,current);
    round.takeKitty(SELF);
    PreparedRoundEvaluator.applyPreparation(round, plan);
    var result = service.playToEnd(round);
    assertEquals(GamePhase.FINISHED, round.phase());
    var settlement = RoundSettlement.settle(result,
        plan.friend() == mighty.game.friend.SpecialFriend.NONE, CHIPS, 0, new Random(2026));
    return new Played(settlement.net(SELF), result.succeeded());
  }

  private static Card swapSides(Card card) {
    if (card instanceof StandardCard c) {
      if (c.suit() == Suit.DIAMOND) return new StandardCard(Suit.HEART, c.rank());
      if (c.suit() == Suit.HEART) return new StandardCard(Suit.DIAMOND, c.rank());
    }
    return card;
  }
}
