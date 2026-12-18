package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import mighty.game.Seat;
import mighty.game.action.StandardPlay;
import mighty.game.friend.CardFriend;
import mighty.game.friend.RevealedFriend;
import mighty.game.friend.UnrevealedFriend;
import mighty.game.trick.PublicPlay;
import mighty.model.*;
import org.junit.jupiter.api.Test;

class MightyDrawJokerPlayTest {
  private static final Trump NT = Trump.NO_TRUMP;
  private static final CardFriend JF = new CardFriend(Joker.INSTANCE);
  private static final Seat FRIEND = new Seat(1);
  private final RulePlayPolicy live = new RulePlayPolicy();

  private static final String HAND = "SK SQ SJ S10 DA DK DQ DJ D8 C3";
  private static final String BURIED = "H2 H3 C2";
  private static final String PARTNER = "JK S9 D7 D3 H8 H9 C4 C5";
  private static final mighty.game.trick.PublicTrick K =
      row(1, NT, p(0,"SK"), p(1,"S2"), p(2,"S3"), p(3,"S4"), p(4,"S5"));
  private static final mighty.game.trick.PublicTrick Q =
      row(2, NT, p(0,"SQ"), p(1,"S6"), p(2,"S7"), p(3,"SA"), p(4,"S8"));
  private static final mighty.game.trick.PublicTrick JOKER =
      row(3, NT, p(3,"HA"), p(4,"H4"), p(0,"D8"), p(1,"JK"), p(2,"H5"));

  @Test void spadePressureThenOffSuitSignal() {
    var first = view(0, 0, NT, 15, HAND, BURIED, JF, UnrevealedFriend.INSTANCE,
        List.of(), List.of());
    assertEquals(card("SK"), live.choose(first).card());
    var second = view(0, 0, NT, 15, HAND.replace("SK ", ""), BURIED, JF,
        UnrevealedFriend.INSTANCE, List.of(K), List.of());
    assertEquals(card("SQ"), live.choose(second).card());
    var signal = view(0, 0, NT, 15, HAND.replace("SK SQ ", ""), BURIED, JF,
        UnrevealedFriend.INSTANCE, List.of(K,Q), List.of(p(3,"HA"),p(4,"H4")));
    assertEquals(card("D8"), live.choose(signal).card());
    assertEquals(live.choose(signal), live.chooseForContractTrial(signal));
  }

  @Test void takesWithJokerAndReturnsTheVisibleRequest() {
    var take = view(1, 0, NT, 15, PARTNER, "", JF, UnrevealedFriend.INSTANCE,
        List.of(K,Q), List.of(p(3,"HA"),p(4,"H4"),p(0,"D8")));
    assertEquals(Joker.INSTANCE, live.choose(take).card());
    assertEquals(live.choose(take), live.chooseForContractTrial(take));
    var back = view(1, 0, NT, 15, PARTNER.replace("JK ", ""), "", JF,
        new RevealedFriend(FRIEND), List.of(K,Q,JOKER), List.of());
    assertEquals(card("D7"), live.choose(back).card());
  }

  @Test void forcedFollowIsNotASuitRequest() {
    var forced = view(1, 0, NT, 15, PARTNER, "", JF, UnrevealedFriend.INSTANCE,
        List.of(K,Q), List.of(p(3,"D2"),p(4,"D4"),p(0,"D8")));
    var f = new PlayFacts(forced);
    assertTrue(MightyDrawJokerPlay.choose(forced, f, f.legalActions()).isEmpty());
  }

  @Test void doesNotSpendJokerWhenHoldingNoCardOfTheReturnSuit() {
    var noEntry = view(1, 0, NT, 15, "JK S9 C7 C8 H8 H9 C4 C5", "", JF,
        UnrevealedFriend.INSTANCE, List.of(K,Q), List.of(p(3,"HA"),p(4,"H4"),p(0,"D8")));
    var f = new PlayFacts(noEntry);
    assertTrue(MightyDrawJokerPlay.choose(noEntry, f, f.legalActions()).isEmpty());
  }

  @Test void jokerCallBlocksThisLineEvenIfAGivenHistoryShowsASignal() {
    var called = new PublicPlay(new Seat(3), new StandardPlay((StandardCard) card("C3"), true));
    var view = view(1, 0, NT, 15, PARTNER, "", JF, UnrevealedFriend.INSTANCE,
        List.of(K,Q), List.of(called,p(4,"C2"),p(0,"D8")));
    var f = new PlayFacts(view);
    assertTrue(MightyDrawJokerPlay.choose(view, f, f.legalActions()).isEmpty());
  }
}