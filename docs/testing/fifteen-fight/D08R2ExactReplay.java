package mighty.ai.play;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import mighty.ai.evaluation.PreparedRoundEvaluator;
import mighty.ai.preparation.PreparationPlan;
import mighty.data.CardParser;
import mighty.game.GamePhase;
import mighty.game.deal.DeckFactory;
import mighty.game.friend.SpecialFriend;
import mighty.game.round.ChipEvaluation;
import mighty.game.setting.SettingProof;
import mighty.game.trick.PublicPlay;
import static mighty.ai.play.D15IndependentReplay.*;

/** Fixed preparation, original allocation; only the current declarer receives the switch. */
public final class D08R2ExactReplay {
  public static void main(String[] args) {
    long seed = 2076122314L;
    var deck = new ArrayList<>(DeckFactory.create());
    Collections.shuffle(deck, new Random(seed));
    var prep = new PreparationPlan(NT, CardParser.parseList("H10 H4 H5"), SpecialFriend.FIRST_TRICK,
        "archived sampled preparation", java.util.Optional.of((mighty.model.StandardCard) CardParser.parseList("C4").get(0)));
    for (boolean trial : List.of(false, true)) for (boolean enabled : List.of(false, true)) {
      var r = start(deck);
      opts(0);
      PreparedRoundEvaluator.applyPreparation(r, prep);
      var plays = new ArrayList<String>();
      int changed = 0;
      long nanos = 0;
      try (var ledger = ChipEvaluation.bind(CASH, ME)) {
        while (r.phase() == GamePhase.PLAY) {
          var v = r.currentView();
          if (SettingProof.canDeclare(v)) { r.declareSetting(v.self()); continue; }
          boolean own = v.self().equals(ME);
          System.setProperty(NoTrumpMightyJokerRotation.OPTION, Boolean.toString(own && enabled));
          long t = System.nanoTime();
          var a = choice(v, trial);
          if (own) nanos += System.nanoTime() - t;
          if (own && enabled) {
            System.clearProperty(NoTrumpMightyJokerRotation.OPTION);
            if (!a.equals(choice(v, trial))) changed++;
          }
          plays.add(v.self().index() + ":" + a);
          r.play(new PublicPlay(v.self(), a));
        }
        var end = r.result().orElseThrow();
        System.out.printf("%s\t%b\t%d\t%d\t%d\t%d\t%s%n", trial?"trial":"live", enabled,
            end.teamPoints(), ChipEvaluation.projection(end,false,ME).immediate(), changed, nanos, plays);
      }
    }
  }
}
