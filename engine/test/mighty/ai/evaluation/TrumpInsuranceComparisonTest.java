package mighty.ai.evaluation;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import mighty.ai.preparation.PreparationPlan;
import mighty.data.CardParser;
import mighty.game.Seat;
import mighty.game.TrickNumber;
import mighty.game.action.StandardPlay;
import mighty.game.bidding.Bid;
import mighty.game.friend.CardFriend;
import mighty.game.round.RoundResult;
import mighty.game.trick.PublicPlay;
import mighty.game.trick.PublicTrick;
import mighty.model.*;
import org.junit.jupiter.api.Test;

class TrumpInsuranceComparisonTest {
  private static final Bid CLUB = new Bid(16, Trump.CLUB);
  private static final Bid HEART = new Bid(18, Trump.HEART);
  private static final Bid NT17 = new Bid(17, Trump.NO_TRUMP);
  private static final Bid NT19 = new Bid(19, Trump.NO_TRUMP);

  @Test void uncertainMainWithOtherwiseSimilarSideLossNeedsProofForBothSteps() {
    var seen = CardParser.parseList("HA HK H10 H8 H7 C2 C4 C7 CA D2 D4 DA JK");
    var seventeen = plan(NT17, "C2 D2 D4");
    var nineteen = plan(NT19, "C2 D2 D4");
    assertTrue(TrumpInsuranceComparison.applies(CLUB, NT17));
    assertTrue(TrumpInsuranceComparison.applies(HEART, NT19));
    assertFalse(TrumpInsuranceComparison.applies(new Bid(15, Trump.NO_TRUMP), NT17));
    assertTrue(NoTrumpRebidRisk.requiresPreparedConfirmation(CLUB, seen, seventeen));
    assertTrue(NoTrumpRebidRisk.requiresPreparedConfirmation(HEART, seen, nineteen));
  }

  @Test void aTrueAlternateRunStaysAvailableAtSeventeenAndCleanMainAtNineteen() {
    var seventeen = CardParser.parseList("SA S8 HA HK HQ HJ DA C9 CA JK C2 D2 D3");
    var candidate = new PreparationPlan(NT17, CardParser.parseList("C2 D2 D3"),
        new CardFriend(CardParser.parse("CK")), "test");
    var evidence = TrumpInsuranceComparison.analyze(CLUB, seventeen, candidate);
    assertEquals(Suit.HEART, evidence.main().suit());
    assertEquals(4, evidence.main().cards().topRun());
    assertFalse(NoTrumpRebidRisk.requiresPreparedConfirmation(CLUB, seventeen, candidate));

    var nineteen = CardParser.parseList("SA SK SQ HA HK HQ HJ H10 DA JK C2 C3 D2");
    assertFalse(NoTrumpRebidRisk.requiresPreparedConfirmation(HEART, nineteen,
        new PreparationPlan(NT19, CardParser.parseList("C2 C3 D2"),
            mighty.game.friend.SpecialFriend.NONE, "test")));
  }

  @Test void plannedMainYieldRecoveredByFriendDoesNotCountAsCollapse() {
    var decl = new Seat(0);
    var fr = new Seat(1);
    var result = new RoundResult(decl, NT19, Optional.of(fr),
        Map.of(decl, 11, fr, 3, new Seat(2), 5, new Seat(3), 0, new Seat(4), 0), 1);
    var history = List.of(
        new PublicTrick(new TrickNumber(1),
            List.of(p(0,"H4"),p(1,"H2"),p(2,"HK"),p(3,"H3"),p(4,"H5")),new Seat(2)),
        new PublicTrick(new TrickNumber(2),
            List.of(p(2,"DK"),p(3,"D3"),p(4,"D4"),p(0,"D2"),p(1,"DA")),fr),
        new PublicTrick(new TrickNumber(3),
            List.of(p(1,"CA"),p(2,"C6"),p(3,"C7"),p(4,"C8"),p(0,"D8")),fr),
        new PublicTrick(new TrickNumber(4),
            List.of(p(1,"H7"),p(2,"H9"),p(3,"HJ"),p(4,"H6"),p(0,"HA")),decl),
        new PublicTrick(new TrickNumber(5),
            List.of(p(0,"H10"),p(1,"C2"),p(2,"C3"),p(3,"C4"),p(4,"C5")),decl));
    var prep = new PreparationPlan(NT19, CardParser.parseList("D5 D6 HQ"),
        new CardFriend(CardParser.parse("DA")), "", Optional.of((StandardCard) CardParser.parse("H4")));
    var audit = TrumpInsuranceComparison.audit(result, history, Suit.HEART, prep,
        CardParser.parseList("H4 H8 HA H10 D2 D8 DJ SA SK SQ"));
    assertTrue(audit.mainInterrupted());
    assertTrue(audit.plannedYield());
    assertTrue(audit.recoveredMain());
    assertTrue(audit.friendEnabledDiscard());
    assertFalse(audit.severe());
  }

  @Test void comparesBothDirectionsAndOnlyUsesSustainedOrSevereLossAsExtraCaution() {
    var good = new TrumpInsuranceComparison.Outcome(false,false,false,false,false,false,0);
    var normalYield = new TrumpInsuranceComparison.Outcome(true,true,true,false,false,true,2);
    var collapse = new TrumpInsuranceComparison.Outcome(true,false,false,true,false,false,8);
    var recoveryMix = List.of(collapse,collapse,good,good,good,good,good,good);
    var mirrored = List.of(good,good,normalYield,normalYield,collapse,collapse,good,good);
    assertTrue(PreparedRoundEvaluator.noEvidenceOfExtraCollapse(recoveryMix, mirrored));
    assertTrue(PreparedRoundEvaluator.noEvidenceOfExtraCollapse(
        java.util.Collections.nCopies(8,good), java.util.Collections.nCopies(8,normalYield)));
    assertFalse(PreparedRoundEvaluator.noEvidenceOfExtraCollapse(
        java.util.Collections.nCopies(8,good), java.util.Collections.nCopies(8,collapse)));
  }
  private static PublicPlay p(int seat, String card) {
    return new PublicPlay(new Seat(seat),new StandardPlay((StandardCard)CardParser.parse(card),false));
  }

  private static PreparationPlan plan(Bid bid, String burial) {
    return new PreparationPlan(bid, CardParser.parseList(burial),
        new CardFriend(CardParser.parse("SA")), "test");
  }
}
