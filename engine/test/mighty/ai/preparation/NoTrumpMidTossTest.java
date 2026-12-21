package mighty.ai.preparation;

import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
import mighty.ai.evaluation.PreparedRoundEvaluator;
import mighty.ai.play.RulePlayPolicy;
import mighty.data.CardParser;
import mighty.game.Seat;
import mighty.game.bidding.*;
import mighty.game.deal.DeckFactory;
import mighty.game.friend.CardFriend;
import mighty.game.rule.Rules;
import mighty.game.trick.PublicPlay;
import mighty.model.*;
import org.junit.jupiter.api.Test;

class NoTrumpMidTossTest {
  private static final Seat DECLARER = new Seat(0);
  private static final Seat RIVAL = new Seat(1);
  private static List<Card> cards(String codes) {
    return Arrays.stream(codes.split(" ")).map(CardParser::parse).toList();
  }

  @Test
  @org.junit.jupiter.api.parallel.ResourceLock(org.junit.jupiter.api.parallel.Resources.SYSTEM_PROPERTIES)
  void onlyTheDeclarerCandidateDefaultsToEnabledAndCanBeDisabled() {
    var key = NoTrumpMidToss.OPTION;
    var previous = System.getProperty(key);
    try {
      System.clearProperty(key);
      assertTrue(NoTrumpMidToss.isEnabled());
      System.setProperty(key, "false");
      assertFalse(NoTrumpMidToss.isEnabled());
      System.setProperty(key, "true");
      assertTrue(NoTrumpMidToss.isEnabled());
    } finally {
      if (previous == null) System.clearProperty(key);
      else System.setProperty(key, previous);
    }
  }
  @Test void discoversTheDelegatedSuitAndKeepsAnIndependentReturnEntry() {
    for (Suit side : List.of(Suit.CLUB, Suit.DIAMOND)) {
      String holding = side == Suit.CLUB
          ? "S5 DA DK H2 H8 HA C4 CK CA JK D9 S3 S7"
          : "S5 CA CK H2 H8 HA D4 DK DA JK C9 S3 S7";
      var view = view(17, side, holding);
      var plan = NoTrumpMidToss.candidate(view).orElseThrow();
      assertEquals(Optional.of(Suit.HEART), plan.midTossRecovery());
      assertEquals(new CardFriend(Rules.mighty(Trump.NO_TRUMP)), plan.friend());
      assertEquals(side, plan.openingLead().orElseThrow().suit());
      assertFalse(plan.discarded().contains(CardParser.parse("HA")));
      assertTrue(List.of("H2", "H8").stream().map(CardParser::parse)
          .anyMatch(c -> !plan.discarded().contains(c)));
    }
  }

  @Test void aBidCannotTurnASingleTopOrAGappedRunIntoADelegatedSuit() {
    var aceOnly = cards("S5 DA DK H2 H8 HA C4 CK CA JK C5 S6 HQ");
    var heartBid = List.of(new PublicBid(RIVAL, new BidOffer(new Bid(16, Trump.HEART))));
    var sixteen = new mighty.game.observation.DiscardView(DECLARER,
        new Bid(16, Trump.NO_TRUMP), aceOnly, heartBid);
    assertTrue(NoTrumpMidToss.candidate(sixteen).isEmpty());
    assertTrue(NoTrumpMidToss.candidate(view(17, Suit.CLUB,
        "S5 DA DK H2 H8 HA C4 CQ CA JK D9 S3 S7")).isEmpty());
    assertTrue(NoTrumpMidToss.candidate(view(17, Suit.CLUB,
        "S5 DA DK H2 H8 HA C4 CK CA JK D9 S3 S7")).isPresent());
  }
  @Test void leavesSelfRunningHandsUnreliableCallsAndFullContractsAlone() {
    assertTrue(NoTrumpMidToss.candidate(view(17, Suit.CLUB,
        "S5 DA DK DQ DJ H2 HA CA CK C4 JK S3 S7")).isEmpty());
    assertTrue(NoTrumpMidToss.candidate(view(17, Suit.CLUB,
        "S5 D9 DK H2 H8 HK CA CK C4 JK S3 S7 S10")).isEmpty());
    assertTrue(NoTrumpMidToss.candidate(view(20, Suit.CLUB,
        "S5 DA DK H2 H8 HA C4 CK CA JK D9 S3 S7")).isEmpty());
  }

  @Test void realPlayUsesDiscoveredPreparationWithoutHandingItToTheFriend() {
    var view = view(17, Suit.CLUB, "S5 DA DK H2 H8 HA C4 CK CA JK D9 S3 S7");
    var original = view.hand().subList(0,10);
    var kitty = view.hand().subList(10,13);
    var rest = new ArrayList<>(DeckFactory.create());
    rest.removeAll(view.hand());
    var plan = NoTrumpMidToss.candidate(view).orElseThrow();
    var round = PreparedRoundEvaluator.createRound(original, view.contract(), kitty, rest, view.auction());
    round.takeKitty(DECLARER);
    PreparedRoundEvaluator.applyPreparation(round, plan);
    var play = new RulePlayPolicy();
    var first = play.choose(round.currentView());
    assertEquals(plan.openingLead().orElseThrow(), first.card());
    round.play(new PublicPlay(DECLARER, first));
    assertFalse(round.currentView().privateInfo() instanceof mighty.game.observation.DeclarerInfo);
    assertEquals(view.contract(), round.contract());
  }


  @Test void discoversAHandOffAndRetakesTheLeadBeforeSpendingJoker() {
    var view = view(17, Suit.CLUB, "S5 DA DK H2 H8 HA C4 CK CA JK H5 S2 SK");
    var plan = NoTrumpMidToss.candidate(view).orElseThrow();
    var original = view.hand().subList(0, 10);
    var kitty = view.hand().subList(10, 13);
    var opponents = cards("S10 C7 D10 SA CQ H4 C10 HK S9 C3 DQ D3 D9 S3 D8 H3 CJ C5 HQ DJ "
        + "S8 D6 H10 S6 D5 D4 HJ D7 C8 H7 C2 S4 S7 H6 SJ C6 H9 D2 SQ C9");
    var round = PreparedRoundEvaluator.createRound(original, view.contract(), kitty, opponents, view.auction());
    round.takeKitty(DECLARER);
    PreparedRoundEvaluator.applyPreparation(round, plan);
    var service = mighty.application.round.RoundService.strategic();
    assertTrue(service.playToEnd(round).succeeded());
    var history = round.history();
    int handoff = -1, returnWin = -1, joker = -1;
    boolean extraWin = false;
    for (int i = 0; i < history.size(); i++) {
      var trick = history.get(i);
      if (trick.leader().equals(DECLARER) && trick.winner().equals(RIVAL)
          && trick.cards().stream().anyMatch(p -> p.action().card().equals(Rules.mighty(Trump.NO_TRUMP))))
        handoff = i;
      if (handoff >= 0 && i > handoff && trick.leader().equals(RIVAL) && trick.winner().equals(RIVAL))
        extraWin = true;
      if (handoff >= 0 && i > handoff && trick.leader().equals(RIVAL) && trick.winner().equals(DECLARER))
        returnWin = i;
      if (trick.cards().stream().anyMatch(p -> p.action().card() == Joker.INSTANCE)) joker = i;
    }
    assertTrue(handoff > 0 && extraWin && returnWin > handoff && joker > returnWin);
  }

  @Test void incompleteComparisonKeepsTheExistingPlan() {
    var view = view(17, Suit.CLUB, "S5 DA DK H2 H8 HA C4 CK CA JK H5 S2 SK");
    var candidate = NoTrumpMidToss.candidate(view).orElseThrow();
    var baseline = new PreparationPlan(view.contract(), candidate.discarded(), candidate.friend(),
        "ordinary", Optional.of((StandardCard)CardParser.parse("DA")));
    var nano = new java.util.concurrent.atomic.AtomicLong();
    var evaluator = new PreparedRoundEvaluator(() -> nano.getAndAdd(3_000_000_000L));
    assertSame(baseline, evaluator.compareMidToss(List.of(view.contract()), view.hand(), view.auction(),
        baseline, candidate, false));
  }

  private static mighty.game.observation.DiscardView view(int height, Suit side, String holding) {
    return new mighty.game.observation.DiscardView(DECLARER, new Bid(height, Trump.NO_TRUMP),
        cards(holding), List.of(new PublicBid(RIVAL,
        new BidOffer(new Bid(17, Trump.valueOf(side.name()))))));
  }
}
