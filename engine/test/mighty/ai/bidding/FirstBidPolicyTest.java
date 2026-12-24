package mighty.ai.bidding;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.Set;
import mighty.application.round.RoundService;
import mighty.data.CardParser;
import mighty.game.GameMode;
import mighty.game.PlayOrder;
import mighty.game.TableLayout;
import mighty.game.bidding.Bid;
import mighty.game.bidding.BidOffer;
import mighty.game.bidding.BidPass;
import mighty.game.bidding.LegalBiddingActions;
import mighty.game.observation.BiddingView;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;

class FirstBidPolicyTest {
  @Test
  void overlapDoesNotVetoIndependentRoutesOrOtherSuits() {
    var clubs = new Bid(16, Trump.CLUB);
    var hand = new FirstBidPolicy(BiddingHand.from(CardParser.parseList("SA SK CK CQ CJ C7 C2 D5 H4 H2")));
    assertTrue(hand.dependsOnContestedSuit(clubs));
    assertFalse(hand.dependsOnContestedSuit(new Bid(16, Trump.SPADE)));
    for (var cards : List.of("SA SK CK CQ CJ C7 C2 D5 H4 JK",
        "SA SK CA CQ CJ C10 C7 C2 D5 H4", "SA SK CK CQ CJ C7 C2 D5 H4 HA")) {
      assertFalse(new FirstBidPolicy(BiddingHand.from(CardParser.parseList(cards)))
          .dependsOnContestedSuit(clubs), cards);
    }
  }

  @Test
  void openAtFifteenButKeepTheBridgeWhenContested() {
    checkBridge("HJ CJ D4 DK DQ C4 DJ C2 H8 JK", Trump.DIAMOND);
    checkBridge("H4 CA H8 HQ CJ H2 H6 D4 H9 S8", Trump.HEART);
  }

  private static void checkBridge(String cards, Trump suit) {
    var hand = CardParser.parseList(cards);
    var policy = new FirstBidPolicy(BiddingHand.from(hand));
    var lower = new BidOffer(new Bid(15, suit));
    var nt = new BidOffer(new Bid(15, Trump.NO_TRUMP));
    var higher = new BidOffer(new Bid(16, suit));
    var open = policy.genuineOffers(List.of(lower, nt, higher));
    assertTrue(open.contains(nt));
    assertEquals(List.of(lower), policy.openingOffers(open));
    assertTrue(policy.genuineOffers(List.of(nt, higher)).contains(nt));
    assertEquals(higher.bid(), BidExpectedScoreEvaluator.sampledBeforeKitty(hand, nt.bid()));
    assertTrue(policy.genuineOffers(List.of(higher)).contains(higher));
  }

  @Test
  void legalStageAndActualTrumpAreEvaluatedIndependently() {
    var context = AuctionDisguiseReplay.view();
    var hand = BiddingHand.from(CardParser.parseList("SA SK HA HK H2 H3 CA CK C2 JK"));
    var policy = new FirstBidPolicy(hand);
    var legal = LegalBiddingActions.bidAndPassActions(context.bidding()).stream()
        .filter(BidOffer.class::isInstance).map(BidOffer.class::cast).toList();
    assertTrue(policy.genuine(new Bid(15, Trump.HEART)));
    assertTrue(policy.genuine(new Bid(16, Trump.HEART)));
    assertEquals(new Bid(16, Trump.HEART), policy.genuineOffers(legal).stream()
        .filter(offer -> offer.bid().trump() == Trump.HEART).findFirst().orElseThrow().bid());
    assertFalse(policy.genuineOffers(legal).stream().anyMatch(offer -> offer.bid().points() == 15));
  }

  @Test
  void twoPlayableSuitsAreGenuineAndWeakSuitCanOnlyRestoreThroughLegalExit() {
    var view = AuctionDisguiseReplay.view();
    var twoSuits = BiddingHand.from(CardParser.parseList("SA DA DK D2 D3 HA HK H2 H3 JK"));
    var two = new FirstBidPolicy(twoSuits);
    assertTrue(two.genuine(new Bid(16, Trump.HEART)));
    assertTrue(two.genuine(new Bid(16, Trump.DIAMOND)));
    var legal = LegalBiddingActions.bidAndPassActions(view.bidding()).stream()
        .filter(BidOffer.class::isInstance).map(BidOffer.class::cast).toList();
    assertFalse(two.disguises(16, legal).contains(new BidOffer(new Bid(16, Trump.DIAMOND))));
    var strongNoTrump = BiddingHand.from(
        CardParser.parseList("SA SK HA HK H2 H3 DA DK CA JK"));
    var policy = new FirstBidPolicy(strongNoTrump);
    var club = new Bid(16, Trump.CLUB);
    assertTrue(policy.disguises(16, legal).contains(new BidOffer(club)));
    assertEquals(new Bid(16, Trump.NO_TRUMP),
        EarlyAuctionPlan.beforeKitty(strongNoTrump, club, club).orElseThrow());
    assertFalse(policy.disguises(17, legal).stream().findAny().isPresent());
  }

  @Test
  void uncertaintyAndSmallEstablishedLossAreDifferent() {
    assertFalse(FirstBidPolicy.smallLoss(List.of(12, 12), List.of(12, 12)));
    assertFalse(FirstBidPolicy.smallLoss(List.of(12, 12, 12), List.of(12, 12)));
    assertFalse(FirstBidPolicy.smallLoss(List.of(12, 12, 12), List.of(7, 12, 16)));
    assertFalse(FirstBidPolicy.smallLoss(List.of(12, 12, 12), List.of(9, 9, 9)));
    assertTrue(FirstBidPolicy.smallLoss(List.of(12, 16, -8), List.of(11, 15, -9)));
    assertTrue(FirstBidPolicy.smallLoss(List.of(12, 16, -8), List.of(12, 16, -8)));
  }

  @Test
  void currentPreparationAndPlaySeparateSuitRetentionFromNaturalNoTrump() {
    var ordinary = AuctionDisguiseReplay.view();
    var flexible = new BiddingView(ordinary.self(),
        CardParser.parseList("SA SK HA HK H2 H3 DA DK CA JK"), 40, ordinary.bidding());
    assertFalse(clubDisguiseQualifies(ordinary));
    assertTrue(clubDisguiseQualifies(flexible));
  }

  @Test
  void disguiseLossMustBeConsistentAcrossPairedDeals() {
    var direct = List.of(12, 16, -8);
    assertTrue(FirstBidPolicy.dominated(direct, List.of(11, 15, -9)));
    assertFalse(FirstBidPolicy.dominated(direct, direct));
    assertFalse(FirstBidPolicy.dominated(direct, List.of(11, 14, -6)));
    assertFalse(FirstBidPolicy.dominated(direct, List.of(11, 14)));
  }

  @Test
  void oneDeterministicRollSetsTheCombinedDisguiseRate() {
    var seeds = new Random(2026);
    int[] counts = new int[3];
    for (int i = 0; i < 10_000; i++) {
      int roll = RuleBiddingPolicy.openingRoll(seeds.nextInt());
      for (int stage = 0; stage < counts.length; stage++) {
        if (FirstBidPolicy.mix(15 + stage, roll)) counts[stage]++;
      }
    }
    assertTrue(counts[0] >= 3_800 && counts[0] <= 4_200);
    assertTrue(counts[1] >= 1_350 && counts[1] <= 1_650);
    assertEquals(0, counts[2]);
  }

  @Test
  void anUnfinishedComparisonCannotReplaceTheLegalDefaultWithADisguise() {
    var template = AuctionDisguiseReplay.view();
    var view = new BiddingView(template.self(),
        CardParser.parseList("SA SK HA HK H2 H3 DA DK CA JK"), 40, template.bidding());
    assertEquals(BidPass.INSTANCE, new RuleBiddingPolicy(Duration.ZERO).choose(view));
  }

  private static boolean clubDisguiseQualifies(BiddingView view) {
    var seats = AuctionDisguiseReplay.SEATS;
    var order = PlayOrder.from(new TableLayout(GameMode.FIVE_PLAYER, seats), Set.copyOf(seats));
    var truth = new BidOffer(AuctionDisguiseReplay.TRUTH);
    var disguise = new BidOffer(AuctionDisguiseReplay.DISGUISE);
    var actual = new ArrayList<ContestedSuitAuction.DisguiseTrial>();
    var hidden = new ArrayList<ContestedSuitAuction.DisguiseTrial>();
    var service = RoundService.strategic();
    for (int seed = 1; seed <= 3; seed++) {
      var deal = AuctionDisguiseReplay.deal(seed, view.hand());
      for (var bid : List.of(truth, disguise)) {
        var closed = AuctionContinuation.allPass(view, bid);
        var contested = AuctionContinuation.finish(
            view, bid, deal.hands(), AuctionContinuation.lightPolicy(view.self()));
        var alone = ContestedSuitAuction.playQuickAward(
            view, closed, order, deal.hands(), deal.kitty(), service);
        var revised = closed.bidding().history().equals(contested.bidding().history()) ? alone
            : ContestedSuitAuction.playQuickAward(
                view, contested, order, deal.hands(), deal.kitty(), service);
        (bid.equals(truth) ? actual : hidden).add(
            new ContestedSuitAuction.DisguiseTrial(alone, revised));
      }
    }
    return ContestedSuitAuction.qualifiesDisguise(view.self(), truth, actual, hidden);
  }
}
