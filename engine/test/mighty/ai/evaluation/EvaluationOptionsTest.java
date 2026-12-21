package mighty.ai.evaluation;

import static org.junit.jupiter.api.Assertions.*;
import java.util.List;
import java.util.Optional;
import mighty.ai.preparation.PreparationPlan;
import mighty.data.CardParser;
import mighty.game.bidding.Bid;
import mighty.game.friend.CardFriend;
import mighty.model.StandardCard;
import mighty.model.Trump;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.api.parallel.Resources;

@ResourceLock(Resources.SYSTEM_PROPERTIES)
class EvaluationOptionsTest {
  @ParameterizedTest
  @ValueSource(strings = {"mighty.experimental.declarerJokerManagement",
      "mighty.experimental.declarerMightyRotation", "mighty.experimental.declarerFriendWinnerYield"})
  void preparedReplayDoesNotReuseAnOutcomeFromAnotherPlayPolicy(String key) {
    var previous = System.getProperty(key);
    var contract = new Bid(16,Trump.NO_TRUMP);
    var seen = CardParser.parseList("SA SJ DA D8 HK H4 CQ CJ C10 C9 C8 C4 JK");
    var plan = new PreparationPlan(contract,CardParser.parseList("SJ D8 H4"),
        new CardFriend(CardParser.parse("CA")),"D08 cache isolation",
        Optional.of((StandardCard)CardParser.parse("DA")),
        Optional.of((StandardCard)CardParser.parse("C4")));
    var evaluator = new PreparedRoundEvaluator();
    try {
      System.setProperty(key,"false");
      var base = evaluator.preparedSamples(contract,seen,plan,List.of(),1,true);
      assertSame(base,evaluator.preparedSamples(contract,seen,plan,List.of(),1,true));
      System.setProperty(key,"true");
      var experiment = evaluator.preparedSamples(contract,seen,plan,List.of(),1,true);
      assertNotSame(base,experiment);
      assertSame(experiment,evaluator.preparedSamples(contract,seen,plan,List.of(),1,true));
      var exact = evaluator.preparedSamples(contract,seen,plan.withExactFriend(),List.of(),1,true);
      assertNotSame(experiment,exact);
      System.setProperty(key,"false");
      assertSame(base,evaluator.preparedSamples(contract,seen,plan,List.of(),1,true));
    } finally {
      if(previous==null)System.clearProperty(key); else System.setProperty(key,previous);
    }
  }
}
