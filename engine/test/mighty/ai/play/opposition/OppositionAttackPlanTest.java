package mighty.ai.play.opposition;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.stream.IntStream;
import mighty.ai.play.PlayFacts;
import mighty.ai.play.TrickContinuation;
import mighty.data.CardParser;
import mighty.game.*;
import mighty.game.action.*;
import mighty.game.bidding.Bid;
import mighty.game.friend.*;
import mighty.game.observation.*;
import mighty.game.rule.Rules;
import mighty.game.trick.*;
import mighty.model.*;
import org.junit.jupiter.api.Test;

class OppositionAttackPlanTest {
  private static final Trump TRUMP = Trump.HEART;
  private static final List<Seat> SEATS = IntStream.range(0, 5).mapToObj(Seat::new).toList();

  static StandardPlay play(String card) {
    return new StandardPlay((StandardCard) CardParser.parse(card), false);
  }

  static PublicPlay p(int seat, String card) {
    return new PublicPlay(SEATS.get(seat), card.equals("JK") ? new JokerFollow() : play(card));
  }

  static PublicTrick trick(int number, PublicPlay... cards) {
    var t = new TrickNumber(number);
    return new PublicTrick(t, List.of(cards),
        Rules.currentWinner(TRUMP, t, List.of(cards)).orElseThrow().seat());
  }

  static View view(int declarer, FriendSelection selection, FriendStatus friend, int contract,
                   String hand, List<PublicTrick> history, PublicPlay... trick) {
    var order = PlayOrder.from(new TableLayout(GameMode.FIVE_PLAYER, SEATS),
        java.util.Set.copyOf(SEATS));
    return ObservationFactory.create(SEATS.get(0), new NonDeclarerInfo(CardParser.parseList(hand)),
        new Bid(contract, TRUMP), selection,
        new Context(order, SEATS.get(declarer), friend, history), List.of(trick));
  }

  private static View previouslyRuffed(int declarer, int points) {
    var opening = declarer == 1
        ? trick(1,p(1,"D6"),p(2,"DK"),p(3,"JK"),p(4,"SA"),p(0,"D3"))
        : trick(1,p(4,"D6"),p(0,"D3"),p(1,"SA"),p(2,"DK"),p(3,"JK"));
    var ruffed = declarer == 1
        ? trick(2,p(4,"C6"),p(0,"C4"),p(1,"H4"),p(2,"C7"),p(3,"C8"))
        : trick(2,p(1,"C6"),p(2,"C7"),p(3,"C8"),p(4,"H4"),p(0,"C4"));
    var retaken = declarer == 1
        ? trick(3,p(1,"S7"),p(2,"S8"),p(3,"S9"),p(4,"S10"),p(0,"H5"))
        : trick(3,p(4,"S7"),p(0,"H5"),p(1,"S10"),p(2,"S8"),p(3,"S9"));
    return view(declarer, SpecialFriend.NONE, NoFriend.INSTANCE, points,
        "CA C3 H10 H9 D2 D4 D5", List.of(opening,ruffed,retaken));
  }

  @Test
  void rotatingOnlyRelevantSeatsChangesThePressureBehindDeclarer() {
    var early = previouslyRuffed(1, 16);
    var late = previouslyRuffed(4, 16);
    var earlyFacts = new PlayFacts(early);
    var lateFacts = new PlayFacts(late);
    assertTrue(earlyFacts.cards().isVoid(SEATS.get(1), Suit.CLUB));
    assertTrue(lateFacts.cards().isVoid(SEATS.get(4), Suit.CLUB));
    var earlyLow = OppositionAttackPlan.seatPressure(early, earlyFacts, play("C3"),
        new TrickContinuation(early, earlyFacts));
    var lateLow = OppositionAttackPlan.seatPressure(late, lateFacts, play("C3"),
        new TrickContinuation(late, lateFacts));
    assertTrue(earlyLow.allyCanLoadBehind());
    assertFalse(lateLow.allyCanLoadBehind());
    assertEquals(play("C3"), OppositionAttackPlan.repeatVoid(early, earlyFacts,
        List.of(play("CA"),play("C3"))).orElseThrow().action());
    assertEquals(play("CA"), OppositionAttackPlan.repeatVoid(late, lateFacts,
        List.of(play("CA"),play("C3"))).orElseThrow().action());
  }

  @Test
  void aConfirmedPointTakesPriorityBeforeButNotAfterTheSet() {
    var one = trick(1,p(1,"D6"),p(2,"D10"),p(3,"D8"),p(4,"D9"),p(0,"DK"));
    var two = trick(2,p(0,"S9"),p(1,"S2"),p(2,"S3"),p(3,"S4"),p(4,"SA"));
    var three = trick(3,p(4,"C6"),p(0,"C8"),p(1,"CQ"),p(2,"C9"),p(3,"C10"));
    var atSet = view(1, SpecialFriend.NONE, NoFriend.INSTANCE, 17,
        "HA H2 C3 CA H10 H9 H8", List.of(one,two,three),
        p(1,"C7"),p(2,"C2"),p(3,"C4"),p(4,"C5"));
    var alreadySet = view(1, SpecialFriend.NONE, NoFriend.INSTANCE, 18,
        "HA H2 C3 CA H10 H9 H8", List.of(one,two,three),
        p(1,"C7"),p(2,"C2"),p(3,"C4"),p(4,"C5"));
    assertEquals(play("CA"), OppositionAttackPlan.secureSet(atSet, new PlayFacts(atSet),
        List.of(play("CA"),play("C3"))).orElseThrow().action());
    assertTrue(OppositionAttackPlan.secureSet(alreadySet, new PlayFacts(alreadySet),
        List.of(play("CA"),play("C3"))).isEmpty());
  }

  @Test
  void friendControlOrFreeSpecialRecoveryIsNotTreatedAsAForcedRuff() {
    var pressure = new OppositionAttackPlan.SeatPressure(true, false, true, false);
    var hintedOnly = new OppositionAttackPlan.SideLine(
        play("C3"), pressure, true, false, 2, true, true, false, false);
    var confirmed = new OppositionAttackPlan.SideLine(
        play("C3"), pressure, true, false, 2, true, true, true, false);
    assertTrue(hintedOnly.threatensRuff());
    assertFalse(confirmed.threatensRuff());
    var recover = new OppositionAttackPlan.SeatPressure(true, false, true, true);
    assertFalse(new OppositionAttackPlan.SideLine(
        play("CA"), recover, true, false, 2, true, false, false, true).threatensRuff());
  }
}