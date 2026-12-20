import java.util.List;
import java.util.Optional;
import mighty.ai.evaluation.PreparedRoundEvaluator;
import mighty.ai.preparation.PreparationPlan;
import mighty.data.CardParser;
import mighty.game.bidding.Bid;
import mighty.game.friend.CardFriend;
import mighty.model.StandardCard;
import mighty.model.Trump;

// Same seen cards and therefore identical shuffled opponents for both contracts.
class CompareCall {
  public static void main(String[] args) {
    var seen = CardParser.parseList("D6 C3 H4 H8 HQ HA DA HJ CK D9 C9 H7 SA");
    var current = new Bid(17, Trump.NO_TRUMP);
    var evaluator = new PreparedRoundEvaluator();
    for (int points : List.of(17, 20)) {
      var plan = new PreparationPlan(new Bid(points, Trump.NO_TRUMP),
          CardParser.parseList("D6 D9 C9"), new CardFriend(CardParser.parse("CA")), "CALL_JOKER",
          Optional.of((StandardCard) CardParser.parse("DA")),
          Optional.of((StandardCard) CardParser.parse("C3")));
      System.out.println(points + " " + evaluator.report(current, seen, plan, List.of()));
      System.out.println(points + " mean128=" + evaluator.confirmedMean(current, seen, plan));
    }
  }
}
