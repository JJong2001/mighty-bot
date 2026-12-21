package mighty.ai.play.opposition;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;
import mighty.ai.play.PlayFacts;
import mighty.ai.play.RulePlayPolicy;
import mighty.data.CardParser;
import mighty.game.*;
import mighty.game.action.StandardPlay;
import mighty.game.bidding.Bid;
import mighty.game.friend.*;
import mighty.game.observation.*;
import mighty.game.rule.Rules;
import mighty.game.trick.*;
import mighty.model.*;
import org.junit.jupiter.api.Test;

class OppositionSuitSharingTest {
  private static final Trump NT = Trump.NO_TRUMP;
  private static final List<Seat> SEATS = IntStream.range(0, 5).mapToObj(Seat::new).toList();
  private static final PlayOrder ORDER = PlayOrder.from(
      new TableLayout(GameMode.FIVE_PLAYER, SEATS), Set.copyOf(SEATS));
  private static final Seat SELF = SEATS.get(3);
  private static final StandardPlay H8 = play("H8"), ST = play("ST");
  private static final RulePlayPolicy POLICY = new RulePlayPolicy();

  @Test void protectionCountsOnlyForcingSpecialsAndOnlyMightySuit() {
    for (Suit suit : Suit.values()) {
      assertEquals(1, OppositionSuitSharing.minimumGuard(suit, false, false));
      assertEquals(2, OppositionSuitSharing.minimumGuard(suit, true, false));
      assertEquals(suit == Suit.SPADE ? 2 : 1, OppositionSuitSharing.minimumGuard(suit, false, true));
      assertEquals(suit == Suit.SPADE ? 3 : 2, OppositionSuitSharing.minimumGuard(suit, true, true));
    }
  }

  @Test void actualPlayAndContractTrialCanDropAPointToPreserveTheOnlyGuard() {
    var view = position(20, false, true, "SK S10 HA H8");
    assertEquals(H8, withFlag(false, () -> POLICY.choose(view)));
    assertEquals(ST, withFlag(true, () -> POLICY.choose(view)));
    assertEquals(ST, withFlag(true, () -> POLICY.chooseForContractTrial(view)));
    assertEquals(Set.of(SEATS.get(1),SEATS.get(2)),
        OppositionSuitSharing.releasedBy(view,new PlayFacts(view),Suit.HEART));
    assertTrue(OppositionSuitSharing.releasedBy(view,new PlayFacts(view),Suit.SPADE).isEmpty());
  }

  @Test void reverseSignalHoldsSpadesAndTiedSignalsDoNotManufacturePreference() {
    for (var view : List.of(position(20,true,false,"SK S10 HA H8"),
        position(20,true,true,"SK S10 HA H8"))) {
      assertEquals(H8, withFlag(true, () -> POLICY.choose(view)));
    }
    var tied = position(20,true,true,"SK S10 HA H8");
    assertEquals(2, OppositionSuitSharing.releasedBy(tied,new PlayFacts(tied),Suit.SPADE).size());
    assertEquals(2, OppositionSuitSharing.releasedBy(tied,new PlayFacts(tied),Suit.HEART).size());
  }

  @Test void anUnscoredSpadeBackingWorksAndLowerContractsDoNotForcePointDumping() {
    var lower = position(16,false,true,"SK S10 HA H8");
    assertEquals(withFlag(false, () -> POLICY.choose(lower)), withFlag(true, () -> POLICY.choose(lower)));
    var alternate = position(20,false,true,"SK S8 HA H8");
    assertEquals(play("S8"), withFlag(true, () -> POLICY.choose(alternate)));
  }

  @Test void spentAndOwnSpecialsDoNotCountAsForcedOutsideRounds() {
    var view = position(20,true,true,"SK S10 HA H8");
    assertTrue(OppositionSuitSharing.futureThreat(view,new PlayFacts(view),Joker.INSTANCE));
    assertFalse(OppositionSuitSharing.futureThreat(view,new PlayFacts(view),Rules.mighty(NT)));
    var own = position(20,true,true,"SK JK HA H8");
    assertFalse(OppositionSuitSharing.futureThreat(own,new PlayFacts(own),Joker.INSTANCE));
    // 9th trick: an unseen Joker cannot win after this discard.
    var history = new ArrayList<>(view.context().history());
    history.add(trick(7,"0:CT 1:D9 2:DT 3:H8 4:S8"));
    history.add(trick(8,"0:C9 1:DJ 2:HJ 3:ST 4:S9"));
    var ninth = create(20,"SK HA",history,"0:HK 1:DQ 2:HQ");
    assertFalse(OppositionSuitSharing.futureThreat(ninth,new PlayFacts(ninth),Joker.INSTANCE));
  }

  @Test void aSingletonHonorMayBeDiscardedRatherThanDestroyTheOtherStopper() {
    var history = new ArrayList<>(position(20,true,true,"SK S10 HA H8").context().history());
    history.add(trick(7,"0:CT 1:D9 2:DT 3:H8 4:S8"));
    var eighth = create(20,"SK S10 HA",history,"0:C9 1:DJ 2:HJ");
    assertEquals(play("HA"), withFlag(true, () -> POLICY.choose(eighth)));
  }

  private static View position(int points, boolean spade, boolean heart, String hand) {
    var history = List.of(
        trick(1,"0:DA 1:D4 2:D5 3:D6 4:D2"),
        trick(2,"0:C4 1:C6 2:C2 3:C7 4:CA"),
        trick(3,"4:CK 0:C8 1:"+(spade?"S5":"DK")+" 2:C5 3:H2"),
        trick(4,"4:C3 0:CQ 1:"+(heart?"H3":"DJ")+" 2:"+(spade?"S2":"H4")+" 3:D3"),
        trick(5,"0:SA 1:"+(heart?"H9":"D10")+" 2:"+(heart?"H7":"D8")+" 3:S4 4:S3"),
        trick(6,"0:CJ 1:D7 2:"+(heart?"H6":"DK")+" 3:H5 4:S6"));
    return create(points,hand,history,"0:C9 1:D9 2:DQ");
  }

  private static View create(int points, String hand, List<PublicTrick> history, String current) {
    return ObservationFactory.create(SELF,new NonDeclarerInfo(CardParser.parseList(hand)),
        new Bid(points,NT),new CardFriend(CardParser.parse("CA")),
        new Context(ORDER,SEATS.get(0),new RevealedFriend(SEATS.get(4)),history),plays(current));
  }

  private static PublicTrick trick(int number, String row) {
    var n = new TrickNumber(number);
    var cards = plays(row);
    return new PublicTrick(n,cards,Rules.currentWinner(NT,n,cards).orElseThrow().seat());
  }

  private static List<PublicPlay> plays(String row) {
    return List.of(row.split(" ")).stream().map(p -> new PublicPlay(
        SEATS.get(p.charAt(0)-'0'),play(p.substring(2)))).toList();
  }

  private static StandardPlay play(String c) {
    return new StandardPlay((StandardCard) CardParser.parse(c.replace("T","10")),false);
  }

  private static <T> T withFlag(boolean flag, java.util.function.Supplier<T> run) {
    var key = OppositionSuitSharing.EXPERIMENT;
    var saved = System.getProperty(key);
    try {
      System.setProperty(key, Boolean.toString(flag));
      return run.get();
    } finally {
      if (saved == null) System.clearProperty(key); else System.setProperty(key,saved);
    }
  }
}
