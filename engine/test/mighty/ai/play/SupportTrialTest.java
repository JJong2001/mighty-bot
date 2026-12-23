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

  private View diamonds(String hand, boolean friend, boolean allVoid, Trump trump) {
    return view(1, 0, trump, 16, hand, "",
        friend ? new CardFriend(card("SA")) : SpecialFriend.NONE,
        friend ? UnrevealedFriend.INSTANCE : NoFriend.INSTANCE,
        List.of(row(1, trump, p(0,"DA"), p(1,"D2"), p(2,"C6"), p(3,"C7"), p(4,allVoid ? "C8" : "D5")),
            row(2, trump, p(0,"DK"), p(1,"D3"), p(2,"C9"), p(3,"C10"), p(4,allVoid ? "CJ" : "D6"))),
        List.of(p(0,"HA")));
  }

  @Test
  void lastGuardNeedsEvidenceAndNoTrump() {
    String hand = "DQ D4 C2 C4 S2 S3 S4 S5";
    var solo = diamonds(hand, false, true, NO_TRUMP);
    assertEquals("C2", choose(solo, "D4", C27));
    assertEquals("D4", choose(diamonds(hand, false, false, NO_TRUMP), "D4", C27));
    assertEquals("D4", choose(diamonds(hand, false, true, Trump.HEART), "D4", C27));
    assertEquals("DQ", choose(solo, "DQ", C23));
    assertEquals("C2", choose(diamonds("DQ DJ C2 C4 S2 S3 S4 S5", false, true, NO_TRUMP), "DJ", C23));
  }

  @Test
  void lastReturnNeedsEntryAndSingleton() {
    var v = diamonds("SA D4 C2 C4 S2 S3 S4 S5", true, false, NO_TRUMP);
    assertEquals("C2", choose(v, "D4", C24));
    assertEquals("D4", choose(diamonds("SA D4 D7 C4 S2 S3 S4 S5", true, false, NO_TRUMP), "D4", C24));
  }

  @Test
  void ruffNeedsAnEnemyThreat() {
    String hand = "C4 D2 D3 D4 D5 D6 S2 S3 S4 S5";
    var v = view(4, 0, Trump.CLUB, 16, hand, "", SpecialFriend.NONE, NoFriend.INSTANCE,
        List.of(), List.of(p(0,"H2"), p(1,"HA"), p(2,"H3"), p(3,"H4")));
    assertEquals("D2", choose(v, "C4", C25));
    var risk = view(2, 0, Trump.CLUB, 16, "C4 D2 D3 D4 D5 D6 S2 S3 S4", "",
        new CardFriend(card("D7")), new RevealedFriend(new Seat(4)),
        List.of(row(1, Trump.CLUB, p(0,"D10"), p(1,"DA"), p(2,"D9"), p(3,"D8"), p(4,"D7"))),
        List.of(p(1,"HA")));
    assertEquals("C4", choose(risk, "C4", C25));
  }

  @Test
  void hiddenFriendCanFollowBehindDeclarer() {
    var v = view(1, 0, NO_TRUMP, 16, "SA H6 C2 C4 D2 D3 D4 D5 D6", "",
        new CardFriend(card("SA")), UnrevealedFriend.INSTANCE,
        List.of(row(1, NO_TRUMP, p(0,"C6"), p(1,"C7"), p(2,"CA"), p(3,"C8"), p(4,"C9"))),
        List.of(p(2,"H2"), p(3,"H3"), p(4,"H4"), p(0,"HA")));
    assertEquals("H6", choose(v, "SA", C26));
    assertEquals("SA", choose(v, "SA", C25));
  }

  @Test
  void declarerCanSupportFriendWithoutOvertaking() {
    var v = view(0, 0, NO_TRUMP, 16, "HA H10 C6 C7 D2 D3 D4 D5 D6", "S2 S3 S4",
        new CardFriend(card("HK")), new RevealedFriend(new Seat(2)),
        List.of(row(1, NO_TRUMP, p(0,"C2"), p(1,"CA"), p(2,"C3"), p(3,"C4"), p(4,"C5"))),
        List.of(p(1,"H2"), p(2,"HK"), p(3,"H4"), p(4,"H5")));
    assertEquals("H10", choose(v, "HA", C29));
    assertEquals("H10", choose(v, "H10", C29));
  }

  @Test
  void ninthSeatSavesMightyForMorePointsAcrossAllDeals() {
    var t = Trump.HEART;
    var v = view(0, 0, t, 16, "S9 SA", "DQ H2 C5", SpecialFriend.FIRST_TRICK,
        new RevealedFriend(new Seat(3)), List.of(
            row(1,t,p(0,"D5"),p(1,"D3"),p(2,"DJ"),p(3,"HA"),p(4,"S10")),
            row(2,t,p(3,"HQ"),p(4,"H8"),p(0,"HK"),p(1,"JK"),p(2,"HJ")),
            row(3,t,p(1,"C10"),p(2,"CJ"),p(3,"C4"),p(4,"C3"),p(0,"C6")),
            row(4,t,p(2,"S5"),p(3,"S7"),p(4,"S6"),p(0,"S4"),p(1,"SQ")),
            row(5,t,p(1,"DA"),p(2,"D2"),p(3,"H3"),p(4,"H4"),p(0,"D9")),
            row(6,t,p(4,"H10"),p(0,"D4"),p(1,"H6"),p(2,"D7"),p(3,"CQ")),
            row(7,t,p(4,"S8"),p(0,"S2"),p(1,"DK"),p(2,"SJ"),p(3,"C7")),
            row(8,t,p(2,"D6"),p(3,"C8"),p(4,"H7"),p(0,"D10"),p(1,"H9"))),
        List.of(p(1,"CK"),p(2,"S3"),p(3,"C9"),p(4,"C2")));
    assertEquals("S9", choose(v, "SA", C30));
    assertEquals("S9", choose(v, "S9", C30));
    assertEquals(card("S9"), new RulePlayPolicy(true, NoTrumpTrial.OFF, Set.of(C30)).choose(v).card());
  }
}
