package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static mighty.ai.play.SupportTrial.*;
import static mighty.model.Trump.NO_TRUMP;
import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import mighty.ai.play.declarer.NoTrumpTrial;
import mighty.game.Seat;
import mighty.game.friend.*;
import mighty.game.observation.View;
import mighty.game.trick.PublicTrick;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;

class SupportTrialTest {
  private static String choose(View v, String original, SupportTrial... switches) {
    var f = new PlayFacts(v);
    var legal = f.legalActions();
    var action = legal.stream().filter(a -> a.card().equals(card(original))).findFirst().orElseThrow();
    return refine(Set.of(switches), v, f, legal, new PlayDecision(action, "기준")).action().card().toCode();
  }

  @Test
  void diamondMightyFollowsDiamondsButJokerDoesNotProveVoid() {
    for (String play : List.of("H2", "JK")) {
      var v = view(2, 0, Trump.SPADE, 16, "D2 D3 C2 C3 C4 S2 S3 H4 H5 H6", "",
          SpecialFriend.NONE, NoFriend.INSTANCE, List.of(), List.of(p(0,"DK"), p(1,play)));
      assertEquals(play.equals("JK"), new PlayFacts(v).locations().possibleHolders(card("DA"))
          .contains(new Seat(1)));
    }
  }

  @Test
  void separateTopAndPointProtection() {
    var v = view(1, 0, Trump.CLUB, 16, "DA SQ C2 C3 C4 S3 S4 S5 S6 S7", "",
        SpecialFriend.NONE, NoFriend.INSTANCE, List.of(), List.of(p(0,"HA")));
    assertEquals("DA", choose(v, "DA"));
    assertEquals("S3", choose(v, "DA", C17));
    assertEquals("SQ", choose(v, "SQ", C17));
    assertEquals("S3", choose(v, "SQ", C20));
    assertEquals("C2", choose(v, "C2", C17, C20));
  }

  @Test
  void repeatedSuitStillHasLowerCards() {
    var v = view(1, 0, NO_TRUMP, 16, "DJ C2 C3 C4 C5 C6 C7 C8", "",
        SpecialFriend.NONE, NoFriend.INSTANCE, List.of(
            row(1, NO_TRUMP, p(0,"DA"), p(1,"D2"), p(2,"D3"), p(3,"D4"), p(4,"D5")),
            row(2, NO_TRUMP, p(0,"DK"), p(1,"D6"), p(2,"D7"), p(3,"D8"), p(4,"D9"))),
        List.of(p(0,"HA")));
    assertEquals("C2", choose(v, "DJ", C19));
    assertEquals("C2", choose(v, "C2", C19));
  }

  @Test
  void preserveOnlyBehindSecuredAlly() {
    var v = view(2, 0, NO_TRUMP, 16, "JK H3 C2 C3 C4 C5 C6 C7 C8 C9", "",
        SpecialFriend.NONE, NoFriend.INSTANCE, List.of(), List.of(p(0,"H2"), p(1,"SA")));
    assertEquals("H3", choose(v, "JK", C21));
    var risk = view(1, 0, NO_TRUMP, 16, "JK H3 C2 C3 C4 C5 C6 C7 C8 C9", "",
        SpecialFriend.NONE, NoFriend.INSTANCE, List.of(), List.of(p(0,"HA")));
    assertEquals("JK", choose(risk, "JK", C21));
  }

  @Test
  void friendCashesOnlyProvenWinner() {
    for (String other : List.of("JK", "H3")) {
      var v = view(1, 0, NO_TRUMP, 16, "DA H4 C2 C3 C4 C5 C6 C7 C8", "",
          new CardFriend(card("SA")), new RevealedFriend(new Seat(1)),
          List.of(row(1, NO_TRUMP, p(0,"HQ"), p(1,"SA"), p(2,other), p(3,"H5"), p(4,"H6"))),
          List.of());
      assertEquals(other.equals("JK") ? "DA" : "H4", choose(v, "H4", C14));
    }
  }

  @Test
  void jokerTakesLeadForLastTop() {
    var history = new ArrayList<PublicTrick>();
    for (String suit : List.of("S","C","D","H")) {
      history.add(row(history.size()+1, NO_TRUMP, p(0,suit+"A"), p(1,suit+"2"),
          p(2,suit+"3"), p(3,suit+"4"), p(4,suit+"5")));
      history.add(row(history.size()+1, NO_TRUMP, p(0,suit+"K"), p(1,suit+"6"),
          p(2,suit+"7"), p(3,suit+"8"), p(4,suit+"9")));
    }
    var v = view(1, 0, NO_TRUMP, 16, "JK HQ", "", SpecialFriend.NONE, NoFriend.INSTANCE,
        history, List.of(p(0,"H10")));
    var ally = view(4, 0, NO_TRUMP, 16, "JK D10", "", SpecialFriend.NONE, NoFriend.INSTANCE,
        history, List.of(p(0,"H10"), p(1,"HQ"), p(2,"HJ"), p(3,"CQ")));
    assertEquals("D10", choose(ally, "JK", C16));
    assertEquals("JK", choose(v, "HQ", C16));
    assertEquals(card("JK"), new RulePlayPolicy(true, NoTrumpTrial.OFF, Set.of(C16)).choose(v).card());
  }
}
