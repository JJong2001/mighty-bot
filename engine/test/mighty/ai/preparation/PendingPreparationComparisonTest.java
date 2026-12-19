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
    var unseen = new ArrayList<>(DeckFactory.create());
    if (swapSideSuits) unseen.replaceAll(PendingPreparationComparisonTest::swapSides);
    assertTrue(unseen.removeAll(seen));
    assertEquals(40, unseen.size());
    var own = seen.subList(0, 10);
    var kitty = seen.subList(10, 13);
    assertEquals(10, own.size());
    var service = RoundService.strategic();
    int better=0, equal=0, worse=0, delta=0, fixedWins=0, liveWins=0;
    for (int k = 0; k < samples; k++) {
      var shuffled = new ArrayList<>(unseen);
      Collections.shuffle(shuffled, new Random((row == 100 ? 99 : row) * 1000L + k));
      var fixed = run(own, kitty, shuffled, chosen, bid, auction, service);
      var actual = run(own, kitty, shuffled, live, bid, auction, service);
      int d = fixed.immediate() - actual.immediate();
      delta += d;
      if (d > 0) better++; else if (d < 0) worse++; else equal++;
      fixedWins += fixed.succeeded() ? 1 : 0;
      liveWins += actual.succeeded() ? 1 : 0;
    }
    System.out.printf("PREP_PAIR row=%d n=%d fixed_better=%d tie=%d live_better=%d delta=%d fixed_wins=%d live_wins=%d%n",
        row, samples, better, equal, worse, delta, fixedWins, liveWins);
  }

  private static Played run(List<Card> own, List<Card> kitty, List<Card> pool, PreparationPlan plan,
      Bid bid, List<PublicBid> auction, RoundService service) {
    var round = PreparedRoundEvaluator.createRound(own, bid, kitty, pool, auction);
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
