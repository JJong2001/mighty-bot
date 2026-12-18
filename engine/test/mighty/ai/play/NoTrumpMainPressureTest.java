package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import mighty.game.action.StandardPlay;
import mighty.game.action.JokerLead;
import mighty.game.friend.NoFriend;
import mighty.game.friend.SpecialFriend;
import mighty.game.observation.View;
import mighty.model.StandardCard;
import mighty.model.Suit;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;

class NoTrumpMainPressureTest {
  @Test
  void nineForcesTenRatherThanLettingSevenWinCheaplyAndKeepTen() {
    var view = position("CJ");
    var facts = new PlayFacts(view);
    assertEquals(card("C9"), NoTrumpMainPressure.prefer(view, facts, facts.legalActions(), low(false))
        .orElseThrow().action().card());
  }

  @Test
  void preservesTheLowLeadIfThereIsNoCheapCoverOrTheRankWasExplicitlySelected() {
    var twoBlockers = position("C7");
    var facts = new PlayFacts(twoBlockers);
    assertTrue(NoTrumpMainPressure.prefer(twoBlockers, facts, facts.legalActions(), low(false)).isEmpty());
    var primary = position("CJ");
    var protectedFacts = new PlayFacts(primary);
    assertTrue(NoTrumpMainPressure.prefer(primary, protectedFacts, protectedFacts.legalActions(), low(true)).isEmpty());
  }

  @Test
  void keepsJokerForRecaptureAfterMightyAndGunHaveBeenPlayedButNotOtherwise() {
    var lead = new PlayDecision(new JokerLead(Suit.CLUB), "generic", false);
    for (boolean gunSpent : List.of(true, false)) {
      var nt = Trump.NO_TRUMP;
      var h = List.of(
          row(1, nt, p(0, "CA"), p(1, "C5"), p(2, gunSpent ? "C3" : "D8"), p(3, "CJ"), p(4, "C2")),
          row(2, nt, p(0, "CK"), p(1, "CQ"), p(2, "D5"), p(3, "D6"), p(4, "D7")),
          row(3, nt, p(0, "SA"), p(1, "S2"), p(2, "S3"), p(3, "S4"), p(4, "S5")),
          row(4, nt, p(0, "HA"), p(1, "H3"), p(2, "H4"), p(3, "H5"), p(4, "H6")));
      var view = view(0, 0, nt, 16, "C9 C8 C6 C4 JK H2", "D2 D3 D4",
          SpecialFriend.NONE, NoFriend.INSTANCE, h, List.of());
      var facts = new PlayFacts(view);
      var improved = NoTrumpMainPressure.preferToGenericJoker(view, facts, facts.legalActions(), lead);
      if (gunSpent) assertEquals(card("C9"), improved.orElseThrow().action().card());
      else assertTrue(improved.isEmpty());
    }
  }

  @Test
  void aCardBelowEvenTheLowestLeadCanDuckAJokerWithoutRemovingTheBlocker() {
    var nt = Trump.NO_TRUMP;
    var h = List.of(
        row(1, nt, p(0,"HA"), p(1,"H9"), p(2,"H6"), p(3,"H3"), p(4,"H5")),
        row(2, nt, p(0,"C2"), p(1,"CA"), p(2,"C5"), p(3,"CJ"), p(4,"D7")),
        row(3, nt, p(1,"H4"), p(2,"H7"), p(3,"H8"), p(4,"HQ"), p(0,"SA")),
        row(4, nt, p(0,"CK"), p(1,"H2"), p(2,"C7"), p(3,"CQ"), p(4,"S6")));
    var view = view(0, 0, nt, 18, "C9 C8 C6 C4 JK S5", "D2 H10 S4",
        new mighty.game.friend.CardFriend(card("CA")),
        new mighty.game.friend.RevealedFriend(new mighty.game.Seat(1)), h, List.of());
    var facts = new PlayFacts(view);
    var action = new JokerLead(Suit.CLUB);
    var planned = new PlayDecision(action, "planned");
    var generic = new PlayDecision(action, "generic", false, PlayDecision.Purpose.GENERIC_MAIN_SWEEP);
    assertTrue(NoTrumpMainPressure.considerAgainstRiskySweep(view, facts, facts.legalActions(), planned).isEmpty());
    assertTrue(NoTrumpMainPressure.preferToGenericJoker(view, facts, facts.legalActions(), generic).isEmpty());
    assertEquals(card("C9"), NoTrumpMainPressure.considerAgainstRiskySweep(view, facts, facts.legalActions(), generic)
        .orElseThrow().action().card());
  }

  private static PlayDecision low(boolean locked) {
    return new PlayDecision(new StandardPlay((StandardCard) card("C4"), false), "fixture", locked);
  }

  private static View position(String firstPlayedGap) {
    var nt = Trump.NO_TRUMP;
    var h = List.of(
        row(1, nt, p(0, "CA"), p(1, "C3"), p(2, "C5"), p(3, firstPlayedGap), p(4, "C2")),
        row(2, nt, p(0, "CK"), p(1, "CQ"), p(2, "D5"), p(3, "D6"), p(4, "D7")),
        row(3, nt, p(0, "SK"), p(1, "S2"), p(2, "S3"), p(3, "S4"), p(4, "S5")),
        row(4, nt, p(0, "HA"), p(1, "H3"), p(2, "H4"), p(3, "H5"), p(4, "H6")));
    return view(0, 0, nt, 16, "C9 C8 C6 C4 SA H2", "D2 D3 D4",
        SpecialFriend.NONE, NoFriend.INSTANCE, h, List.of());
  }
}