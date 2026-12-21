package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import mighty.game.Seat;
import mighty.game.action.JokerFollow;
import mighty.game.action.StandardPlay;
import mighty.game.friend.CardFriend;
import mighty.game.friend.RevealedFriend;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;

class D07DeclarerTest {
  @Test void bothEntryPointsUseTheSameSecuredRecoveryWithoutRequiringTheOldOption() {
    var property = D07Declarer.OPTION;
    var old = System.getProperty(property);
    var oldCheap = System.getProperty(RulePlayPolicy.TRIAL_JOKER_RECOVERY);
    try {
      var policy = new RulePlayPolicy();
      System.setProperty(RulePlayPolicy.TRIAL_JOKER_RECOVERY, "false");
      System.setProperty(property, "false");
      assertEquals(card("JK"), policy.chooseForContractTrial(returned("HK")).card());
      System.setProperty(property, "true");
      var v = returned("HK");
      assertEquals(card("HK"), policy.choose(v).card());
      assertEquals(card("HK"), policy.chooseForContractTrial(v).card());
      assertEquals(card("JK"), policy.chooseForContractTrial(returned("H7")).card());
    } finally {
      restore(property, old);
      restore(RulePlayPolicy.TRIAL_JOKER_RECOVERY, oldCheap);
    }
  }

  @Test void keepsForcedJokerAndDoesNotTreatLastJokerAsAWinner() {
    var property = D07Declarer.OPTION;
    var old = System.getProperty(property);
    try {
      System.setProperty(property, "true");
      var first = row(1, Trump.NO_TRUMP, p(0,"H5"), p(1,"HQ"), p(2,"H3"), p(3,"H8"), p(4,"HA"));
      var call = new mighty.game.trick.PublicPlay(new Seat(4),
          new StandardPlay((mighty.model.StandardCard)card("C3"), true));
      var v = view(0,0,Trump.NO_TRUMP,16,"SA DA HK CQ CJ C10 C8 C4 JK","D8 H4 SJ",
          new CardFriend(card("HA")),new RevealedFriend(new Seat(4)),List.of(first),List.of(call));
      var facts = new PlayFacts(v);
      var baseline = new PlayDecision(new JokerFollow(), "called");
      assertSame(baseline,D07Declarer.adjust(v,facts,facts.legalActions(),baseline));
      assertTrue(mighty.game.rule.Rules.strength(card("JK"), new mighty.game.rule.TrickConditions(
              Trump.NO_TRUMP,mighty.model.Suit.CLUB,new mighty.game.TrickNumber(10),false))
          < mighty.game.rule.Rules.strength(card("C4"), new mighty.game.rule.TrickConditions(
              Trump.NO_TRUMP,mighty.model.Suit.CLUB,new mighty.game.TrickNumber(10),false)));
    } finally {
      restore(property, old);
    }
  }

  private static void restore(String key, String value) {
    if (value == null) System.clearProperty(key); else System.setProperty(key,value);
  }

  private static mighty.game.observation.View returned(String cover) {
    var nt = Trump.NO_TRUMP;
    var first = row(1, nt, p(0,"H5"), p(1,"HQ"), p(2,"H3"), p(3,"H8"), p(4,"HA"));
    return view(0,0,nt,16,"SA DA "+cover+" CQ CJ C10 C8 C4 JK","D8 H4 SJ",
        new CardFriend(card("HA")),new RevealedFriend(new Seat(4)),List.of(first),List.of(p(4,"H10")));
  }
}
