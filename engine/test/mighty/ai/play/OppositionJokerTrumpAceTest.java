package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import mighty.game.Seat;
import mighty.game.action.JokerLead;
import mighty.game.friend.NoFriend;
import mighty.game.trick.PublicPlay;
import mighty.model.Suit;
import mighty.game.friend.SpecialFriend;
import mighty.game.observation.View;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;

class OppositionJokerTrumpAceTest {
  @Test
  void keepsTrumpAceAndItsCoverWhenAnotherDefenderTakesTheTrickWithJoker() {
    var v = onSideJoker(16, "DA D3 D6 D8 C2 C4 S5 S6 S7");
    var recommendation = new RulePlayPolicy().recommend(v);
    assertEquals(card("C2"), recommendation.action().card(), recommendation.reason());

    var second = row(2, Trump.DIAMOND, p(0, "HA"), p(1, "JK"), p(2, "H3"), p(3, "H4"), p(4, "C2"));
    var third = row(3, Trump.DIAMOND, p(1, "H5"), p(2, "H6"), p(3, "H7"), p(4, "C4"), p(0, "HK"));
    var next = view(4, 0, Trump.DIAMOND, 16, "DA D3 D6 D8 S5 S6 S7", "",
        SpecialFriend.NONE, NoFriend.INSTANCE,
        List.of(v.context().history().get(0), second, third),
        List.of(p(0, "DK"), p(1, "D7"), p(2, "D9"), p(3, "DJ")));
    assertEquals(card("DA"), new RulePlayPolicy().choose(next).card());
  }

  @Test
  void followsLowWhenTheAlliedJokerItselfDesignatesTrump() {
    var first = row(1, Trump.DIAMOND, p(0, "SA"), p(1, "S2"), p(2, "S3"), p(3, "S4"), p(4, "S8"));
    var second = row(2, Trump.DIAMOND, p(0, "D2"), p(1, "DK"), p(2, "D4"), p(3, "D5"), p(4, "D3"));
    var v = view(4, 0, Trump.DIAMOND, 16, "DA D6 D8 D9 C2 C4 S5 S6", "",
        SpecialFriend.NONE, NoFriend.INSTANCE, List.of(first, second),
        List.of(new PublicPlay(new Seat(1), new JokerLead(Suit.DIAMOND)), p(2, "DJ"), p(3, "D7")));
    var chosen = new RulePlayPolicy().choose(v);
    assertNotEquals(card("DA"), chosen.card());
    assertEquals(0, chosen.card().points());
  }
  @Test
  void stillFeedsAWeakPointTrumpToTheJoker() {
    var v = onSideJoker(16, "D10 D3 D6 D8 C2 C4 S5 S6 S7");
    assertEquals(card("D10"), new RulePlayPolicy().choose(v).card());
  }

  @Test
  void aceStillGoesInWhenItImmediatelyDefeatsTheContract() {
    var v = onSideJoker(19, "DA D3 D6 D8 C2 C4 S5 S6 S7");
    assertEquals(card("DA"), new RulePlayPolicy().choose(v).card());
  }

  private static View onSideJoker(int contract, String hand) {
    var first = row(1, Trump.DIAMOND, p(0, "SA"), p(1, "S2"), p(2, "S3"), p(3, "S4"), p(4, "S8"));
    return view(4, 0, Trump.DIAMOND, contract, hand, "",
        SpecialFriend.NONE, NoFriend.INSTANCE, List.of(first),
        List.of(p(0, "HA"), p(1, "JK"), p(2, "H3"), p(3, "H4")));
  }
}


