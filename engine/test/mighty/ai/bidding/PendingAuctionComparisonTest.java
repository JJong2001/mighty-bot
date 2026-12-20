package mighty.ai.bidding;

import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import java.util.stream.IntStream;
import mighty.ai.evaluation.PreparedRoundEvaluator;
import mighty.ai.preparation.PreparationPlanner;
import mighty.application.round.RoundService;
import mighty.data.CardParser;
import mighty.game.*;
import mighty.game.bidding.*;
import mighty.game.deal.*;
import mighty.game.friend.SpecialFriend;
import mighty.game.observation.BiddingView;
import mighty.game.round.*;
import mighty.model.*;
import org.junit.jupiter.api.Test;

/** Compares archived bid alternatives on the same board, not on separate random deals. */
class PendingAuctionComparisonTest {
  private static final List<Seat> SEATS = IntStream.range(0, 5).mapToObj(Seat::new).toList();
  private static final PlayOrder ORDER = PlayOrder.from(new TableLayout(GameMode.FIVE_PLAYER, SEATS), Set.copyOf(SEATS));
  private static final Map<Seat,Integer> CHIPS = new LinkedHashMap<>();
  static { SEATS.forEach(seat -> CHIPS.put(seat,40)); }
  private static final Bid CLUB15 = new Bid(15, Trump.CLUB);
  private static final Bid NO15 = new Bid(15, Trump.NO_TRUMP);
  private static final Bid HEART15 = new Bid(15, Trump.HEART);
  private static final int SAMPLES = 16;

  @Test
  void comparesOpeningAndBeforeKittyStagesWithoutTreatingThemAsTheSameBid() {
    compare(13,"SQ S3 HJ H10 H9 CA CK CJ C2 JK",null, new BidOffer(NO15), new BidOffer(CLUB15),false);
    compare(16,"SK S3 HJ H10 H9 CA CK CJ C2 JK",null, new BidOffer(NO15), new BidOffer(CLUB15),false);
    compare(18,"S4 SK D10 C5 H2 H3 H5 H7 H9 HK",null, new BidOffer(new Bid(16,Trump.HEART)),new BidOffer(HEART15),false);
    compare(11,"SA SJ S8 S3 DJ D5 D4 D2 H10 C4",null, new BidOffer(new Bid(15,Trump.DIAMOND)),
        new BidOffer(new Bid(15,Trump.SPADE)),false);
    compare(106,"SK S3 HJ H10 H9 CA CK CJ C2 JK",null,new BidOffer(NO15),
        new BidOffer(new Bid(16,Trump.CLUB)),true);
  }

  @Test
  void comparesSameSuitRaisesWithPassAfterAStandingBid() {
    var diamonds15 = new Bid(15, Trump.DIAMOND);
    var diamonds16 = new BidOffer(new Bid(16, Trump.DIAMOND));
    compare(4,"SK S9 S5 DK DJ D7 D2 CA CQ CJ",diamonds15,diamonds16,BidPass.INSTANCE,false);
    compare(5,"D9 D8 D3 D2 HA HK H3 C9 C6 JK",diamonds15,diamonds16,BidPass.INSTANCE,false);
    compare(6,"SA SJ S8 S3 DJ D5 D4 D2 H10 C4",diamonds15,diamonds16,BidPass.INSTANCE,false);
    compare(7,"SA S10 S7 S4 DQ DJ D9 H8 C6 C3",new Bid(15,Trump.SPADE),
        new BidOffer(new Bid(16,Trump.SPADE)),BidPass.INSTANCE,false);
    compare(9,"SA S10 S9 S6 D3 H2 CJ C8 C4 C2",new Bid(13,Trump.DIAMOND),
        new BidOffer(CLUB15),BidPass.INSTANCE,false);
  }


  @Test
  void comparesPassAndRaisesAgainstAStandingBidderWithAQualifyingHand() {
    var d15 = new Bid(15, Trump.DIAMOND);
    var d16 = new BidOffer(new Bid(16, Trump.DIAMOND));
    compare(4,"SK S9 S5 DK DJ D7 D2 CA CQ CJ",d15,d16,BidPass.INSTANCE,false,true);
    compare(5,"D9 D8 D3 D2 HA HK H3 C9 C6 JK",d15,d16,BidPass.INSTANCE,false,true);
    compare(6,"SA SJ S8 S3 DJ D5 D4 D2 H10 C4",d15,d16,BidPass.INSTANCE,false,true);
    compare(7,"SA S10 S7 S4 DQ DJ D9 H8 C6 C3",new Bid(15,Trump.SPADE),
        new BidOffer(new Bid(16,Trump.SPADE)),BidPass.INSTANCE,false,true);
    compare(9,"SA S10 S9 S6 D3 H2 CJ C8 C4 C2",new Bid(13,Trump.DIAMOND),
        new BidOffer(CLUB15),BidPass.INSTANCE,false,true);
  }

  @Test
  void comparesTheUnresolvedNoTrumpCompetitionAndOpeningChoices() {
    var s15 = new BidOffer(new Bid(15, Trump.SPADE));
    var nt15 = new BidOffer(NO15);
    compare(14,"SA SK SJ S3 CA CK C7 HA H3 JK",null,nt15,s15,false);
    compare(15,"SA SK SJ S3 DA DK D7 HA H3 JK",null,nt15,s15,false);
    compare(20,"SA SK S5 S3 D10 HA HK H3 H2 CK",CLUB15,new BidOffer(new Bid(16,Trump.NO_TRUMP)),BidPass.INSTANCE,false,true);
    compare(22,"JK SK S5 S3 D10 HA HK HQ H2 CK",new Bid(17,Trump.CLUB),
        new BidOffer(new Bid(18,Trump.NO_TRUMP)),new BidOffer(new Bid(18,Trump.HEART)),false,true);
  }

  @Test
  void comparesHigherStandingAndIndependentOpeningCases() {
    var nt15 = new BidOffer(NO15);
    var s15 = new BidOffer(new Bid(15, Trump.SPADE));
    compare(23,"JK SK S5 S3 D10 HA HK HQ H2 CK",new Bid(18,Trump.CLUB),BidPass.INSTANCE,
        new BidOffer(new Bid(18,Trump.NO_TRUMP)),false,true);
    compare(24,"SA SK S5 S3 D10 HA HK HQ H2 JK",CLUB15,new BidOffer(new Bid(16,Trump.HEART)),nt15,false,true);
    compare(27,"S2 SQ SK SA CA C7 H4 H10 HQ JK",null,new BidOffer(new Bid(16,Trump.NO_TRUMP)),s15,false);
    compare(28,"S8 SJ SA D3 D10 DA C8 CK CA JK",null,new BidOffer(new Bid(13,Trump.SPADE)),nt15,false);
    compare(30,"S2 SJ SA DJ DQ DK DA CA CQ H10",null,new BidOffer(new Bid(16,Trump.NO_TRUMP)),
        new BidOffer(new Bid(15,Trump.DIAMOND)),false);
  }

  @Test
  void comparesTheAdditionalRecoveryAceAndTheObservedThirdBid() {
    compare(3,"SK SQ SJ S10 S7 DA DK D4 HA C8",null,new BidOffer(NO15),
        new BidOffer(new Bid(15,Trump.SPADE)),false);
    compare(5,"D9 D8 D3 D2 HA HK H3 C9 C6 JK",new Bid(15,Trump.DIAMOND),
        new BidOffer(NO15),BidPass.INSTANCE,false,true);
  }
  @Test
  void compareLaterHeartContestsAfterTheCanonicalNoTrumpOpening() {
    var first=BiddingState.start(new DealParticipants(DealFormat.FIVE_PLAYER_OPENING,SEATS),SEATS.get(0))
        .submit(new PublicBid(SEATS.get(0),new BidOffer(NO15)))
        .submit(new PublicBid(SEATS.get(1),new BidOffer(new Bid(16,Trump.HEART))));
    for(int i=2;i<5;i++) first=first.submit(new PublicBid(SEATS.get(i),BidPass.INSTANCE));
    var nt16=new BidOffer(new Bid(16,Trump.NO_TRUMP));
    compareState(14,"SA SK SJ S3 CA CK C7 HA H3 JK",first,nt16,new BidOffer(new Bid(17,Trump.SPADE)),false,
        new Bid(16,Trump.HEART),SEATS.get(1),true);
    var second=first.submit(new PublicBid(SEATS.get(0),nt16))
        .submit(new PublicBid(SEATS.get(1),new BidOffer(new Bid(17,Trump.HEART))));
    compareState(15,"SA SK SJ S3 DA DK D7 HA H3 JK",second,new BidOffer(new Bid(17,Trump.NO_TRUMP)),
        new BidOffer(new Bid(18,Trump.DIAMOND)),false,new Bid(17,Trump.HEART),SEATS.get(1),true);
  }
  @Test
  void comparesCostlyResponsesWithEnoughCredibleRivalHoldings() {
    var first=BiddingState.start(new DealParticipants(DealFormat.FIVE_PLAYER_OPENING,SEATS),SEATS.get(0))
        .submit(new PublicBid(SEATS.get(0),new BidOffer(NO15)))
        .submit(new PublicBid(SEATS.get(1),new BidOffer(new Bid(16,Trump.HEART))));
    for(int i=2;i<5;i++) first=first.submit(new PublicBid(SEATS.get(i),BidPass.INSTANCE));
    var second=first.submit(new PublicBid(SEATS.get(0),new BidOffer(new Bid(16,Trump.NO_TRUMP))))
        .submit(new PublicBid(SEATS.get(1),new BidOffer(new Bid(17,Trump.HEART))));
    compareState(15,"SA SK SJ S3 DA DK D7 HA H3 JK",second,new BidOffer(new Bid(17,Trump.NO_TRUMP)),
        new BidOffer(new Bid(18,Trump.DIAMOND)),false,new Bid(17,Trump.HEART),SEATS.get(1),true,24,40_000,false);
    var clubs = new Bid(18,Trump.CLUB);
    var auction=BiddingState.start(new DealParticipants(DealFormat.FIVE_PLAYER_OPENING,SEATS),SEATS.get(0))
        .submit(new PublicBid(SEATS.get(0),new BidOffer(clubs)));
    compareState(23,"JK SK S5 S3 D10 HA HK HQ H2 CK",auction,BidPass.INSTANCE,
        new BidOffer(new Bid(18,Trump.NO_TRUMP)),false,clubs,SEATS.get(0),true,24,12_000,true);
  }
  @Test
  void comparesTheLastCostlyResponseAfterARealEighteenHeartBid() {
    var auction=BiddingState.start(new DealParticipants(DealFormat.FIVE_PLAYER_OPENING,SEATS),SEATS.get(0))
        .submit(new PublicBid(SEATS.get(0),new BidOffer(NO15)))
        .submit(new PublicBid(SEATS.get(1),new BidOffer(new Bid(16,Trump.HEART))));
    for(int i=2;i<5;i++) auction=auction.submit(new PublicBid(SEATS.get(i),BidPass.INSTANCE));
    var heart18=new Bid(18,Trump.HEART);
    auction=auction.submit(new PublicBid(SEATS.get(0),new BidOffer(new Bid(16,Trump.NO_TRUMP))))
        .submit(new PublicBid(SEATS.get(1),new BidOffer(new Bid(17,Trump.HEART))))
        .submit(new PublicBid(SEATS.get(0),new BidOffer(new Bid(17,Trump.NO_TRUMP))))
        .submit(new PublicBid(SEATS.get(1),new BidOffer(heart18)));
    compareState(115,"SA SK SJ S3 DA DK D7 HA H3 JK",auction,new BidOffer(new Bid(18,Trump.NO_TRUMP)),
        new BidOffer(new Bid(19,Trump.SPADE)),false,heart18,SEATS.get(1),true,16,12_000,true);
  }
  @Test
  void comparesPersonalPassVersusRaiseAtTheQueenSevenBoundary() {
    // The old conversation gave the shape, not the exact ten ranks or the rival suit.
    personalEntry("queen-seven", "CQ CJ C10 C9 C8 C6 C4 S7 D5 H3",
        new Bid(15, Trump.HEART), new Bid(16, Trump.CLUB), 81_763_007L, 32);
    // Archived conditioned pass example and a stronger competing-hand control.
    personalEntry("pass-control", "SA SJ S8 S3 DJ D5 D4 D2 H10 C4",
        new Bid(15, Trump.DIAMOND), new Bid(16, Trump.DIAMOND), 81_773_007L, 32);
    personalEntry("raise-control", "SA SK S5 S3 D10 HA HK HQ H2 JK",
        CLUB15, new Bid(16, Trump.HEART), 81_783_007L, 32);
  }

  @Test
  void independentlyConfirmsTheQueenSevenBoundary() {
    personalEntry("queen-seven-holdout", "CQ CJ C10 C9 C8 C6 C4 S7 D5 H3",
        new Bid(15, Trump.HEART), new Bid(16, Trump.CLUB), 91_763_007L, 64);
  }

  private static void personalEntry(String label, String cards, Bid standing, Bid raise, long seed, int target) {
    var rival = SEATS.get(0);
    var auction = BiddingState.start(new DealParticipants(DealFormat.FIVE_PLAYER_OPENING, SEATS), rival)
        .submit(new PublicBid(rival, new BidOffer(standing)));
    var actor = auction.currentSeat().orElseThrow();
    var hand = CardParser.parseList(cards);
    var view = new BiddingView(actor, hand, 40, auction);
    var offer = new BidOffer(raise);
    var legal = LegalBiddingActions.bidAndPassActions(auction);
    assertTrue(legal.containsAll(List.of(BidPass.INSTANCE, offer)));
    assertEquals(offer, legal.stream().filter(BidOffer.class::isInstance).map(BidOffer.class::cast)
        .filter(o -> o.bid().trump() == raise.trump()).findFirst().orElseThrow());
    var trace = new AuctionDiagnostics();
    var live = new RuleBiddingPolicy().choose(view, trace);
    System.out.printf("PERSONAL_LIVE %s offered=%s actual=%s stop=%s pairs=%d baseline=%s additional=%s %n",
        label, trace.outcomes(legal, live).get(raise), live, trace.stop,
        trace.counts.get(AuctionDiagnostics.Counter.BASE_PAIRS.ordinal()), trace.baseline, trace.additional);

    System.out.printf("PERSONAL_LIVE_WORK %s candidates=%d draws=%d accepted=%d rounds=%d%n", label,
        trace.counts.get(AuctionDiagnostics.Counter.BASE_CANDIDATES.ordinal()),
        trace.counts.get(AuctionDiagnostics.Counter.DRAWS.ordinal()),
        trace.counts.get(AuctionDiagnostics.Counter.ACCEPTED.ordinal()),
        trace.counts.get(AuctionDiagnostics.Counter.ROUNDS.ordinal()));

    var evaluator = new BiddingHandEvaluator();
    var service = RoundService.strategic();
    var deltas = new ArrayList<Integer>();
    int passSum = 0, raiseSum = 0, better = 0, tied = 0, worse = 0;
    int passDecl = 0, passFriend = 0, passFriendSum = 0, raiseDecl = 0, raiseMade = 0, raiseBack = 0;
    int attempts = 0;
    for (; deltas.size() < target && attempts < 12_000; attempts++) {
      long board = seed + attempts;
      var sample = deal(actor, hand, board);
      var rivalHand = BiddingHand.from(sample.hands().get(rival));
      if (evaluator.assess(rivalHand).stream().noneMatch(a -> a.trump() == standing.trump()
          && a.canCompete() && a.ceilingPoints() >= standing.points())) continue;
      var pass = run(view, BidPass.INSTANCE, sample, service, false);
      var raised = run(view, offer, sample, service, false);
      int delta = raised.chips() - pass.chips();
      deltas.add(delta);
      passSum += pass.chips();
      raiseSum += raised.chips();
      if (delta > 0) better++; else if (delta == 0) tied++; else worse++;
      if (pass.declares()) passDecl++;
      if (pass.friend()) { passFriend++; passFriendSum += pass.chips(); }
      if (raised.declares()) {
        raiseDecl++;
        if (raised.achieved()) raiseMade++;
        if (raised.backrun()) raiseBack++;
      }
      System.out.printf("PERSONAL_BOARD %s seed=%d pass=%d raise=%d delta=%d passRole=%s raiseRole=%s passFinal=%s raiseFinal=%s%n",
          label, board, pass.chips(), raised.chips(), delta, pass.declares() ? "D" : pass.friend() ? "F" : "O",
          raised.declares() ? "D" : raised.friend() ? "F" : "O", pass.contract(), raised.contract());
    }
    assertEquals(target, deltas.size(), "Insufficient qualified rival holdings for " + label);
    double mean = deltas.stream().mapToInt(Integer::intValue).average().orElseThrow();
    double se = Math.sqrt(deltas.stream().mapToDouble(d -> Math.pow(d - mean, 2)).sum() / ((double) target * (target - 1)));
    double half = (target == 32 ? 2.039513 : 1.998341) * se;
    int largest = Collections.max(deltas);
    int smallest = Collections.min(deltas);
    System.out.printf(Locale.ROOT,
        "PERSONAL_SUMMARY %s n=%d attempts=%d pass=%.3f raise=%.3f delta=%.3f ci=[%.3f,%.3f]"
        + " WTL=%d/%d/%d passDecl=%d passFriend=%d passFriendSum=%d raiseDecl=%d made=%d backrun=%d"
        + " dropBest=%.3f dropWorst=%.3f%n",
        label, target, attempts, passSum / (double) target, raiseSum / (double) target, mean, mean - half, mean + half,
        better, tied, worse, passDecl, passFriend, passFriendSum, raiseDecl, raiseMade, raiseBack,
        (raiseSum - passSum - largest) / (double) (target - 1), (raiseSum - passSum - smallest) / (double) (target - 1));
  }

  private record Opened(Paid paid, Bid award, boolean challenged, boolean fixedFallback) {}
  private record RouteKey(List<PublicBid> auction, Bid ownContract) {}

  @Test
  void comparesFifteenNoTrumpStealAndConditionalClubSwitchFromOpening() {
    var actor = SEATS.get(0);
    var auction = BiddingState.start(new DealParticipants(DealFormat.FIVE_PLAYER_OPENING, SEATS), actor);
    var hand = CardParser.parseList("CQ CJ C10 C9 C8 C6 C4 S7 D5 H3");
    var view = new BiddingView(actor, hand, 40, auction);
    var clubs = new Bid(16, Trump.CLUB);
    var nt = new BidOffer(NO15);
    var direct = new BidOffer(clubs);
    var legal = LegalBiddingActions.bidAndPassActions(auction);
    assertTrue(legal.containsAll(List.of(nt, direct)));
    assertFalse(legal.contains(BidPass.INSTANCE), "Opening-seat pass is not a legal baseline");
    assertTrue(ContractChangeRules.canChange(NO15, NO15, clubs, GamePhase.BEFORE_KITTY));
    assertFalse(ContractChangeRules.canChange(NO15, NO15, clubs, GamePhase.DISCARD));
    var service = RoundService.strategic();

    var ordinaryDirect = new ArrayList<Opened>();
    var ordinarySteal = new ArrayList<Opened>();
    var pressureSteal = new ArrayList<Opened>();
    for (int index = 0; index < 64; index++) {
      long seed = 102_764_551L + index;
      var board = deal(actor, hand, seed);
      var ordinary = AuctionContinuation.lightPolicy(actor);
      // All variants concede an overcall. Only the tested initial action and,
      // on our own award, the forced pre-kitty declaration are changed.
      java.util.function.Function<BiddingView,BiddingAction> yield =
          v -> v.self().equals(actor) ? BidPass.INSTANCE : ordinary.apply(v);
      var aggressive = ContestedSuitAuction.pressureResponse(actor, yield);
      var auctionDirect = AuctionContinuation.finish(view, direct, board.hands(), yield);
      var auctionSteal = AuctionContinuation.finish(view, nt, board.hands(), yield);
      var auctionPressure = AuctionContinuation.finish(view, nt, board.hands(), aggressive);
      var cache = new HashMap<RouteKey, Opened>();

      var a = openingRoute(view, board, auctionDirect, clubs, service, cache);
      var b = openingRoute(view, board, auctionSteal, clubs, service, cache);
      var d = openingRoute(view, board, auctionPressure, clubs, service, cache);
      ordinaryDirect.add(a); ordinarySteal.add(b);
      pressureSteal.add(d);
      System.out.printf("OPENING_ROUTE_BOARD seed=%d direct=%s steal=%s pressureSteal=%s%n",
          seed, a, b, d);
    }
    openingRouteSummary("direct16C", ordinaryDirect);
    openingRouteSummary("15NT-switch", ordinarySteal);
    openingRouteSummary("pressure-15NT-switch", pressureSteal);
    openingRoutePairs("switch-minus-direct", ordinarySteal, ordinaryDirect);
    openingRoutePairs("pressure-switch-minus-direct", pressureSteal, ordinaryDirect);
  }

  @Test
  void auditsLivePreparationWhenTheQueenSevenActuallyWinsFifteenNoTrump() {
    var actor = SEATS.get(0);
    var auction = BiddingState.start(new DealParticipants(DealFormat.FIVE_PLAYER_OPENING, SEATS), actor);
    var hand = CardParser.parseList("CQ CJ C10 C9 C8 C6 C4 S7 D5 H3");
    var view = new BiddingView(actor, hand, 40, auction);
    var service = RoundService.strategic();
    int matched = 0, stayed = 0, clubBefore = 0, clubFinal = 0;
    for (int attempt = 0; matched < 8 && attempt < 200; attempt++) {
      long seed = 102_764_551L + attempt;
      var board = deal(actor, hand, seed);
      var ordinary = AuctionContinuation.lightPolicy(actor);
      var awarded = AuctionContinuation.finish(view, new BidOffer(NO15), board.hands(),
          v -> v.self().equals(actor) ? BidPass.INSTANCE : ordinary.apply(v));
      if (!awarded.award().declarer().equals(actor)) continue;
      var round = RoundState.start(ORDER, awarded.award(), board.hands(), board.kitty(), awarded.bidding().history());
      assertEquals(NO15, round.contract());
      // Bind only real starting balances. Do not supply the actual draw/hidden numbering
      // to the decision; this is the live preparation path, not the sampled score path.
      try (var ledger = ChipEvaluation.bind(new ChipEvaluation.Table(SEATS, CHIPS, 0), actor)) {
        assertEquals(GamePhase.BEFORE_KITTY, round.phase());
        service.advance(round);
        assertEquals(GamePhase.DISCARD, round.phase());
        Bid before = round.contract();
        assertEquals(new Bid(16, Trump.CLUB), before, "The planned switch must precede kitty access");
        service.advance(round);
        assertEquals(GamePhase.FRIEND, round.phase());
        service.advance(round);
        assertEquals(GamePhase.PLAY, round.phase());
        matched++;
        assertNotEquals(NO15, round.contract(), "An opening 15NT is not this hand's operating contract");
        if (round.contract().equals(NO15)) stayed++;
        if (before.equals(new Bid(16, Trump.CLUB))) clubBefore++;
        if (round.contract().trump() == Trump.CLUB) clubFinal++;
        System.out.printf("OPENING_LIVE_PREP seed=%d kitty=%s before=%s final=%s history=%s friend=%s%n",
            seed, board.kitty(), before, round.contract(), round.contractHistory(),
            round.friendSelection().orElseThrow());
      }
    }
    assertEquals(8, matched);
    System.out.printf("OPENING_LIVE_SUMMARY n=%d stayed15NT=%d before16C=%d finalClub=%d%n",
        matched, stayed, clubBefore, clubFinal);
  }

  private static Opened openingRoute(BiddingView view, Deal board, AuctionContinuation.Outcome auction,
      Bid ownContract, RoundService service, Map<RouteKey, Opened> cache) {
    var award = auction.award();
    boolean own = award.declarer().equals(view.self());
    var key = new RouteKey(auction.bidding().history(), own ? ownContract : null);
    return cache.computeIfAbsent(key, ignored -> {
      var actor = award.declarer();
      var round = RoundState.start(ORDER, award, board.hands(), board.kitty(), auction.bidding().history());
      var before = own ? ownContract : PreparationPlanner.beforePublicBid(
          BiddingHand.from(board.hands().get(actor)), award.contract(), award.contract(),
          actor, round.publicBids()).orElse(award.contract());
      if (!before.equals(award.contract())) round.reviseContract(actor, before);
      if (!own && auction.bidding().history().get(0).action().equals(new BidOffer(NO15))) {
        assertTrue(auction.opponentRaised());
        assertTrue(award.contract().points() >= 16);
        assertTrue(auction.bidding().history().stream().filter(b -> b.seat().equals(view.self()))
            .skip(1).allMatch(b -> b.action() == BidPass.INSTANCE));
      }
      round.takeKitty(actor);
      boolean fallback = false;
      try (var ledger = ChipEvaluation.bind(new ChipEvaluation.Table(SEATS, CHIPS, 0), actor);
           var draw = ChipEvaluation.withDraw(board.hands(), board.kitty());
           var immediate = ChipEvaluation.roundOnly()) {
        var plan = new PreparationPlanner().chooseSampled(round.discardView(actor), round.contractHistory());
        if (own && !plan.contract().equals(ownContract)) {
          // If the flexible planner wants a different bid, use the engine's discard and friend
          // policies at the requested denomination rather than changing the tested contract.
          fallback = true;
          round.discard(actor, new mighty.ai.preparation.RuleDiscardPolicy().choose(round.discardView(actor)));
          round.chooseFriend(actor, new mighty.ai.preparation.RuleFriendPolicy().choose(round.friendView(actor)));
        } else {
          PreparedRoundEvaluator.applyPreparation(round, plan);
        }
        var result = service.playToEnd(round);
        assertEquals(GamePhase.FINISHED, round.phase());
        if (own) assertEquals(ownContract, result.contract());
        var solo = round.friendSelection().orElseThrow() == SpecialFriend.NONE;
        var paid = new Paid(RoundSettlement.settle(result, solo, CHIPS, 0, new Random(2026)).net(view.self()),
            own, result.succeeded(), result.friend().filter(view.self()::equals).isPresent(),
            result.teamPoints() <= result.contract().points() - 10, result.contract());
        return new Opened(paid, award.contract(), auction.opponentRaised(), fallback);
      }
    });
  }

  private static void openingRouteSummary(String label, List<Opened> results) {
    int n = results.size();
    int total = results.stream().mapToInt(r -> r.paid().chips()).sum();
    var own = results.stream().filter(r -> r.paid().declares()).toList();
    var lost = results.stream().filter(r -> !r.paid().declares()).toList();
    System.out.printf(Locale.ROOT,
        "OPENING_ROUTE_SUMMARY %s n=%d mean=%.3f own=%d made=%d backruns=%d ownSum=%d "
        + "yielded=%d yieldedSum=%d friend=%d fallback=%d%n",
        label, n, (double) total / n, own.size(), own.stream().filter(r -> r.paid().achieved()).count(),
        own.stream().filter(r -> r.paid().backrun()).count(), own.stream().mapToInt(r -> r.paid().chips()).sum(),
        lost.size(), lost.stream().mapToInt(r -> r.paid().chips()).sum(),
        lost.stream().filter(r -> r.paid().friend()).count(), own.stream().filter(Opened::fixedFallback).count());
  }

  private static void openingRoutePairs(String label, List<Opened> left, List<Opened> right) {
    int n = left.size();
    var delta = IntStream.range(0, n)
        .map(i -> left.get(i).paid().chips() - right.get(i).paid().chips()).toArray();
    double mean = Arrays.stream(delta).average().orElseThrow();
    double half = 1.998341 * Math.sqrt(Arrays.stream(delta).mapToDouble(d -> Math.pow(d - mean, 2)).sum()
        / ((double) n * (n - 1)));
    int ownBoth = 0, leftYieldOnly = 0, rightYieldOnly = 0;
    int ownBothDelta = 0, leftYieldOnlyDelta = 0, rightYieldOnlyDelta = 0;
    for (int i = 0; i < n; i++) {
      boolean a = left.get(i).paid().declares();
      boolean b = right.get(i).paid().declares();
      if (a && b) { ownBoth++; ownBothDelta += delta[i]; }
      if (!a && b) { leftYieldOnly++; leftYieldOnlyDelta += delta[i]; }
      if (a && !b) { rightYieldOnly++; rightYieldOnlyDelta += delta[i]; }
    }
    System.out.printf(Locale.ROOT,
        "OPENING_ROUTE_PAIRS %s n=%d delta=%.3f ci=[%.3f,%.3f] WTL=%d/%d/%d "
        + "bothOwn=%d(%d) leftYieldOnly=%d(%d) rightYieldOnly=%d(%d)%n",
        label, n, mean, mean - half, mean + half, Arrays.stream(delta).filter(d -> d > 0).count(),
        Arrays.stream(delta).filter(d -> d == 0).count(), Arrays.stream(delta).filter(d -> d < 0).count(),
        ownBoth, ownBothDelta, leftYieldOnly, leftYieldOnlyDelta, rightYieldOnly, rightYieldOnlyDelta);
  }

  @Test
  void collectsFinalFifteenSuitAndNoTrumpWithPreparationAndPlay() throws java.io.IOException {
    collectFifteen(false);
  }

  @Test
  void supplementsFifteenCasesWhenNaturalAuctionsAreScarce() throws java.io.IOException {
    collectFifteen(true);
  }

  private static void collectFifteen(boolean supplement) throws java.io.IOException {
    var directory = java.nio.file.Path.of("build", "reports", "personal-fifteen");
    java.nio.file.Files.createDirectories(directory);
    var service = RoundService.strategic();
    var opener = SEATS.get(0);
    var state = BiddingState.start(new DealParticipants(DealFormat.FIVE_PLAYER_OPENING, SEATS), opener);
    var deck = DeckFactory.create();
    var engine = new RuleBiddingPolicy();
    var setups = new ArrayList<Map<String, Object>>();
    var cases = new ArrayList<Map<String, Object>>();
    int suit = 0, noTrump = 0;
    if (supplement) {
      var priorCases = (List<?>) mighty.data.Json.read(java.nio.file.Files.readString(directory.resolve("cases.json")));
      priorCases.stream().map(mighty.data.Json::object).forEach(cases::add);
      var priorOpenings = (List<?>) mighty.data.Json.read(
          java.nio.file.Files.readString(directory.resolve("opening-screen.json")));
      priorOpenings.stream().map(mighty.data.Json::object).forEach(setups::add);
      noTrump = (int) cases.stream().filter(row -> row.get("finalContract").equals("15-NO_TRUMP")).count();
      suit = cases.size() - noTrump;
    }
    for (int index = 0; index < (supplement ? 24 : 700) && (!supplement && index < 16 || suit < 12 || noTrump < 12); index++) {
      boolean naturalOpening = !supplement && index < 16;
      long seed = (supplement ? 125_210_701L : 115_210_701L) + index;
      var shuffled = new ArrayList<>(deck);
      Collections.shuffle(shuffled, new Random(seed));
      var hand = supplement && suit >= 12 ? CardParser.parseList(List.of(
          "C4 CA DJ DK H10 S4 S5 SA SJ SK",
          "D9 D8 D3 D2 HA HK H3 C9 C6 JK",
          "C4 CA DJ DK H10 S4 S5 SA SJ SK").get(index % 3))
          : List.copyOf(shuffled.subList(0,10));
      var board = deal(opener, hand, seed + 10_000L);
      var view = new BiddingView(opener, hand, 40, state);
      var legal = LegalBiddingActions.bidAndPassActions(state);
      BiddingAction action;
      if (naturalOpening) {
        var decision = new AuctionDiagnostics();
        action = engine.choose(view, decision);
        setups.add(Map.of("seed", seed, "opening", bidLabel(action), "stop", decision.stop.name(),
            "pairedDeals", decision.counts.get(AuctionDiagnostics.Counter.BASE_PAIRS.ordinal())));
        if (!(action instanceof BidOffer)) continue;
      } else {
        // Purposefully fill each requested final-contract bucket. These rows cannot
        // be used to estimate frequency; opponents still bid and can change the award.
        var first = new FirstBidPolicy(BiddingHand.from(hand));
        var offers = first.genuineOffers(legal.stream()
            .filter(BidOffer.class::isInstance).map(BidOffer.class::cast).toList());
        boolean seekNt = noTrump < 12 && (suit >= 12 || index % 2 == 0);
        var candidate = supplement && seekNt ? Optional.of(new BidOffer(NO15))
            : offers.stream().filter(o -> o.bid().points() == 15
            && (o.bid().trump() == Trump.NO_TRUMP) == seekNt).findFirst();
        if (candidate.isEmpty()) continue;
        action = candidate.orElseThrow();
      }
      var auction = supplement ? AuctionContinuation.allPass(view, action)
          : AuctionContinuation.finish(view, action, board.hands(), AuctionContinuation.lightPolicy(opener));
      var award = auction.award();
      if (award.contract().points() > 15) continue; // Final contract cannot lower the points.
      var actor = award.declarer();
      var round = RoundState.start(ORDER, award, board.hands(), board.kitty(), auction.bidding().history());
      try (var ledger = ChipEvaluation.bind(new ChipEvaluation.Table(SEATS, CHIPS, 0), actor)) {
        var initial = cardCodes(round.beforeKittyHand(actor));
        service.advance(round);
        var before = round.contract();
        var thirteen = cardCodes(round.discardView(actor).hand());
        var afterKittyHistory = round.contractHistory().size();
        service.advance(round);
        var discardContract = round.contract();
        var buried = cardCodes(round.friendView(actor).discardedCards());
        assertTrue(round.contractHistory().size() >= afterKittyHistory);
        service.advance(round);
        var finalBid = round.contract();
        if (finalBid.points() != 15) continue;
        var isNt = finalBid.trump() == Trump.NO_TRUMP;
        if (isNt && noTrump >= 12 || !isNt && suit >= 12) continue;
        var declarer = assertInstanceOf(mighty.game.observation.DeclarerInfo.class, round.currentView().privateInfo());
        var selection = round.friendSelection().orElseThrow();
        var play = new mighty.ai.play.RulePlayPolicy();
        var opening = play.recommend(round.currentView());
        var result = service.playToEnd(round);
        assertEquals(finalBid, result.contract());
        assertEquals(10, resultSettingSafeTrickCount(round));
        assertEquals(3, buried.size());
        assertEquals(13, thirteen.size());

        var item = new LinkedHashMap<String,Object>();
        item.put("seed", seed);
        item.put("cohort", supplement ? "controlled-fifteen-award"
            : naturalOpening ? "live-first-opening" : "qualified-fifteen-opening");
        item.put("declarer", actor.index());
        item.put("auction", auction.bidding().history().stream()
            .map(b -> b.seat().index() + ":" + bidLabel(b.action())).toList());
        item.put("award", bidLabel(new BidOffer(award.contract())));
        item.put("beforeKittyContract", bidLabel(new BidOffer(before)));
        item.put("discardContract", bidLabel(new BidOffer(discardContract)));
        item.put("finalContract", bidLabel(new BidOffer(finalBid)));
        item.put("contractHistory", round.contractHistory().stream().map(b -> bidLabel(new BidOffer(b))).toList());
        item.put("initialTen", initial);
        item.put("kitty", cardCodes(board.kitty()));
        item.put("afterKittyThirteen", thirteen);
        item.put("discarded", buried);
        item.put("keptTen", cardCodes(declarer.hand()));
        item.put("friend", selection instanceof mighty.game.friend.CardFriend named
            ? named.card().toCode() : selection.toString());
        item.put("revealedFriendSeat", result.friend().map(Seat::index).orElse(-1));
        item.put("plannedOpening", declarer.openingLead().map(Card::toCode).orElse(""));
        item.put("plannedSecond", declarer.secondLead().map(Card::toCode).orElse(""));
        item.put("plannedTossSuit", declarer.lateTossMain().map(Enum::name).orElse(""));
        item.put("openingRecommendation", opening.action().card().toCode());
        item.put("openingReason", opening.reason());
        item.put("openingPurpose", opening.purpose().name());
        item.put("tricks", round.history().stream().map(trick -> Map.of(
            "winner", trick.winner().index(),
            "plays", trick.cards().stream()
                .map(p -> Map.of("seat", p.seat().index(), "card", p.action().card().toCode(),
                    "action", p.action().toString())).toList())).toList());
        item.put("playedTricks", round.history().size());
        item.put("teamPoints", result.teamPoints());
        item.put("oppositionPoints", result.oppositionPoints());
        item.put("success", result.succeeded());
        item.put("backrun", result.teamPoints() <= 5);
        item.put("declarerChips", RoundSettlement.settle(result, selection == SpecialFriend.NONE,
            CHIPS, 0, new Random(2026)).net(actor));
        cases.add(item);
        if (isNt) noTrump++; else suit++;
        // Persist partial progress if a large preparation or a timeout happens later.
        java.nio.file.Files.writeString(directory.resolve("cases.json"), mighty.data.Json.write(cases));
        java.nio.file.Files.writeString(directory.resolve("opening-screen.json"), mighty.data.Json.write(setups));
        System.out.printf("FIFTEEN_CASE %d type=%s points=%d total=%d/%d%n",
            seed, finalBid.trump(), result.teamPoints(), suit, noTrump);
      }
    }
    java.nio.file.Files.writeString(directory.resolve("opening-screen.json"), mighty.data.Json.write(setups));
    System.out.printf("FIFTEEN_COLLECTION suit=%d nt=%d naturalOpeningProbes=%d%n", suit, noTrump, setups.size());
    assertTrue(suit > 0 && noTrump > 0, "Need examples in both final-contract buckets");
  }

  private static int resultSettingSafeTrickCount(RoundState round) {
    return round.history().size() + round.settingCollectedCards() / 5;
  }

  private static List<String> cardCodes(List<? extends Card> cards) {
    return cards.stream().map(Card::toCode).sorted().toList();
  }

  private static String bidLabel(BiddingAction action) {
    return action instanceof BidOffer offer
        ? offer.bid().points() + "-" + offer.bid().trump() : action.toString();
  }

  private record Deal(Map<Seat,List<Card>> hands,List<Card> kitty) {}
  private record Paid(int chips,boolean declares,boolean achieved,boolean friend,boolean backrun,Bid contract) {}

  private static void compare(int id,String cards,Bid standing,BiddingAction left,BiddingAction right,boolean fixedAward) {
    compare(id,cards,standing,left,right,fixedAward,false);
  }

  private static void compare(int id,String cards,Bid standing,BiddingAction left,BiddingAction right,
      boolean fixedAward, boolean qualifyRival) {
    var state = BiddingState.start(new DealParticipants(DealFormat.FIVE_PLAYER_OPENING, SEATS),SEATS.get(0));
    if (standing != null) state = state.submit(new PublicBid(SEATS.get(0),new BidOffer(standing)));
    compareState(id,cards,state,left,right,fixedAward,standing,SEATS.get(0),qualifyRival);
  }

  private static void compareState(int id,String cards,BiddingState state,BiddingAction left,BiddingAction right,
      boolean fixedAward,Bid standing,Seat rival,boolean qualifyRival) {
    compareState(id,cards,state,left,right,fixedAward,standing,rival,qualifyRival,SAMPLES,8_000,false);
  }

  private static void compareState(int id,String cards,BiddingState state,BiddingAction left,BiddingAction right,
      boolean fixedAward,Bid standing,Seat rival,boolean qualifyRival,
      int target,int limit,boolean enrichedClubs) {
    var actor = state.currentSeat().orElseThrow();
    var hand = CardParser.parseList(cards);
    var view = new BiddingView(actor,hand,40,state);
    if (!fixedAward) {
      var legal = LegalBiddingActions.bidAndPassActions(state);
      assertTrue(legal.contains(left));
      assertTrue(legal.contains(right));
    }
    var service = RoundService.strategic();
    int better=0,tie=0,worse=0,delta=0,leftAward=0,rightAward=0,leftWin=0,rightWin=0;
    int sample=0, attempts=0;
    var evaluator=new BiddingHandEvaluator();
    for (;sample<target && attempts<limit;attempts++) {
      long seed = (id == 106 ? 16 : id)*10_000L+attempts+(qualifyRival ? 67_400_000L : 0);
      Deal deal = enrichedClubs ? suitEnrichedDeal(actor,hand,rival,Suit.valueOf(standing.trump().name()),seed) : deal(actor,hand,seed);
      if (qualifyRival && standing.points() > Bid.MIN_POINTS
          && evaluator.assess(BiddingHand.from(deal.hands().get(rival))).stream()
              .noneMatch(a -> a.trump().equals(standing.trump()) && a.canCompete()
                  && a.ceilingPoints() >= standing.points())) continue;
      sample++;
      var a = run(view,left,deal,service,fixedAward);
      var b = run(view,right,deal,service,fixedAward);
      int change = a.chips()-b.chips();
      if(change>0)better++;else if(change<0)worse++;else tie++;
      delta+=change;
      if(a.declares()){leftAward++;if(a.achieved())leftWin++;}
      if(b.declares()){rightAward++;if(b.achieved())rightWin++;}
    }
        if (sample < target) {
      System.out.printf("BID_INSUFFICIENT row=%d matches=%d attempts=%d target=%d%n",
          id,sample,attempts,target);
      return; // Scarce qualified holdings are a sampling limit, not a strategy result.
    }
    System.out.printf("BID_PAIR row=%d qualified=%s enrichedStandingSuit=%s attempts=%d left=%s right=%s n=%d better=%d tie=%d worse=%d delta=%d declares=%d/%d ownWins=%d/%d%n",
        id,qualifyRival,enrichedClubs,attempts,left,right,sample,better,tie,worse,delta,leftAward,rightAward,leftWin,rightWin);
  }

  private static Deal deal(Seat actor,List<Card> hand,long seed) {
    var deck = new ArrayList<>(DeckFactory.create());
    deck.removeAll(hand);
    assertEquals(43,deck.size());
    Collections.shuffle(deck,new Random(seed));
    var hands = new LinkedHashMap<Seat,List<Card>>();
    int offset=0;
    for (var s:SEATS) {
      if(s.equals(actor))hands.put(s,hand);
      else {hands.put(s,List.copyOf(deck.subList(offset,offset+10)));offset+=10;}
    }
    return new Deal(hands,List.copyOf(deck.subList(40,43)));
  }

  private static Deal suitEnrichedDeal(Seat actor,List<Card> hand,Seat rival,Suit suit,long seed) {
    // Deliberately stratify very rare 18C rivals; not population odds.
    var random = new Random(seed);
    var pool = new ArrayList<>(DeckFactory.create());
    pool.removeAll(hand);
    var clubs = new ArrayList<Card>();
    for(var c:pool) if(c instanceof StandardCard s && s.suit()==suit) clubs.add(c);
    Collections.shuffle(clubs,random);
    int length = 7 + random.nextInt(3);
    var rivalHand = new ArrayList<>(clubs.subList(0,length));
    pool.removeAll(rivalHand);
    Collections.shuffle(pool,random);
    for(var c:List.copyOf(pool)){
      if(rivalHand.size()==10)break;
      if(c instanceof StandardCard s && s.suit()==suit)continue;
      rivalHand.add(c);
      pool.remove(c);
    }
    assertEquals(33,pool.size());
    var hands = new LinkedHashMap<Seat,List<Card>>();
    int start=0;
    for(var seat:SEATS){
      if(seat.equals(actor)) hands.put(seat,hand);
      else if(seat.equals(rival)) hands.put(seat,List.copyOf(rivalHand));
      else {hands.put(seat,List.copyOf(pool.subList(start,start+10)));start+=10;}
    }
    return new Deal(hands,List.copyOf(pool.subList(30,33)));
  }
  private static Paid run(BiddingView view,BiddingAction action,Deal deal,RoundService service,boolean fixedAward) {
    var auction = fixedAward ? AuctionContinuation.allPass(view,new BidOffer(NO15))
        : AuctionContinuation.finish(view,action,deal.hands(),AuctionContinuation.lightPolicy(view.self()));
    var actor = auction.award().declarer();
    var round = RoundState.start(ORDER,auction.award(),deal.hands(),deal.kitty(),auction.bidding().history());
    // As in the engine's quick auction trial, don't start another timed bidding simulator per deal.
    // The actual card-play policy and collected chip settlement are still used end-to-end.
    var offered = auction.award().contract();
    var before = fixedAward ? ((BidOffer) action).bid()
        : PreparationPlanner.beforePublicBid(BiddingHand.from(deal.hands().get(actor)),
            offered, offered, actor, round.publicBids()).orElse(offered);
    if(!before.equals(offered)) round.reviseContract(actor,before);
    round.takeKitty(actor);
    try (var ledger=ChipEvaluation.bind(new ChipEvaluation.Table(SEATS,CHIPS,0),actor);
         var draw=ChipEvaluation.withDraw(deal.hands(),deal.kitty());
         var immediate=ChipEvaluation.roundOnly()) {
      var plan = new PreparationPlanner().chooseSampled(round.discardView(actor),round.contractHistory());
      PreparedRoundEvaluator.applyPreparation(round,plan);
      var result=service.playToEnd(round);
      assertEquals(GamePhase.FINISHED,round.phase());
      var solo=round.friendSelection().orElseThrow()==SpecialFriend.NONE;
      return new Paid(RoundSettlement.settle(result,solo,CHIPS,0,new Random(2026)).net(view.self()),
          actor.equals(view.self()), result.succeeded(), result.friend().filter(view.self()::equals).isPresent(),
          result.teamPoints() <= result.contract().points() - 10, result.contract());
    }
  }
}
