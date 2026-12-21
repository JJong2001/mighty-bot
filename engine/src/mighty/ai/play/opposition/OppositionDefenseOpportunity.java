package mighty.ai.play.opposition;

import mighty.ai.play.PlayFacts;
import mighty.game.observation.View;
import mighty.game.rule.Rules;
import mighty.model.StandardCard;
import mighty.model.Suit;
import mighty.model.Trump;

/** Distinguishes a complete stopper from access to an ordinary scoring round. */
final class OppositionDefenseOpportunity {
  static final String DEADLINE = "mighty.experimental.oppositionDefenseDeadline";
  static final String RESIDUAL = "mighty.experimental.oppositionResidualSuit";

  enum Access {
    NO_ENEMY_ORDINARY_ROUTE, POSSIBLE, PUBLIC_OPERATING_SIGNAL, COUNTED_HOLDING
  }

  record Window(int rounds, int forcingRounds, boolean ordinaryEnemyRoute, Access access) {
    boolean scoringRoundSurvives() {
      return rounds > forcingRounds && ordinaryEnemyRoute;
    }
  }

  private OppositionDefenseOpportunity() {}

  static Window assess(View view, PlayFacts facts, Suit suit, boolean joker, boolean mighty) {
    var declarer = view.context().declarer();
    var friend = facts.teams().friendSeat();
    var dec = facts.locations().countRange(declarer, suit);
    var fr = friend.map(seat -> facts.locations().countRange(seat, suit));
    boolean possible = dec.maximum() > 0 || fr.map(range -> range.maximum() > 0).orElse(false);
    boolean counted = dec.minimum() > 0 || fr.map(range -> range.minimum() > 0).orElse(false);
    var assessment = facts.declarerSuits().assess(suit);
    // A bid alone is the weaker type of evidence. A declared or called suit
    // reinforced by actual play is not interpreted as a guarantee of length.
    boolean signal = dec.maximum() > 0 && assessment.reinforced()
        && assessment.ordinaryLeads() > 0 && !releasedByDeclarer(view, facts, suit);
    Access access = !possible ? Access.NO_ENEMY_ORDINARY_ROUTE
        : counted ? Access.COUNTED_HOLDING : signal ? Access.PUBLIC_OPERATING_SIGNAL : Access.POSSIBLE;
    int rounds = 10 - view.trickNumber().value();
    // Joker cannot be used to force a winning round on the last trick.
    // Mighty itself is not evidence of an ordinary spade to cash afterward.
    int forcing = Math.min(rounds, (joker && rounds >= 2 ? 1 : 0)
        + (mighty && suit == Suit.SPADE && rounds >= 1 ? 1 : 0));
    return new Window(rounds, forcing, possible, access);
  }

  private static boolean releasedByDeclarer(View view, PlayFacts facts, Suit suit) {
    var declarer = view.context().declarer();
    var mighty = Rules.mighty(Trump.NO_TRUMP);
    for (var trick : view.context().history()) {
      var conditions = Rules.conditionsFor(Trump.NO_TRUMP, trick.number(), trick.cards().get(0).action());
      if (conditions.leadSuit() == suit || conditions.jokerCalled() || trick.number().isLast()) continue;
      if (trick.cards().stream().skip(1).anyMatch(p -> p.seat().equals(declarer)
          && p.action().card() instanceof StandardCard card && card.suit() == suit
          && !card.equals(mighty))) return true;
    }
    return facts.conditions().leadSuit() != suit && !facts.conditions().jokerCalled()
        && view.trick().stream().skip(1).anyMatch(p -> p.seat().equals(declarer)
            && p.action().card() instanceof StandardCard card && card.suit() == suit
            && !card.equals(mighty));
  }
}
