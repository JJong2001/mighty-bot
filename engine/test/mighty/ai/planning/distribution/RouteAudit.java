package mighty.ai.planning.distribution;

import java.util.*;
import mighty.ai.bidding.BiddingHand;
import mighty.ai.planning.*;
import mighty.game.Seat;
import mighty.model.*;

/** Score the exact same hidden deal with the opening and control model used for this audit. */
public final class RouteAudit {
  public static int predictedPoints(List<Card> own, List<Card> buried, List<Card> pool) {
    var hand = BiddingHand.from(own);
    var plan = NoTrumpOpeningPlanner.forCandidate(hand, buried, Joker.INSTANCE, 0, List.of());
    Map<Seat, List<Card>> hands = new HashMap<>();
    hands.put(new Seat(0), own);
    for (int i = 0; i < 4; i++) hands.put(new Seat(i+1), pool.subList(i*10, i*10+10));
    var deal = new ConditionalDeal(hands, buried, 1 + pool.indexOf(Joker.INSTANCE)/10);
    if (plan.purpose() != NoTrumpOpeningPlan.Purpose.RUN_PRIMARY && plan.finalHand()
        && plan.opening().isPresent()) deal = deal.afterOpening(plan.opening().get());
    var control = NoTrumpControlPlan.analyze(own, buried, NoTrumpPlanner.signallingSuit(hand));
    var finalDeal = deal;
    return 20 - ControlRoute.longLine(deal, plan, control)
        .map(ControlRoute.LineOutcome::lostPoints)
        .orElseGet(() -> ControlRoute.pointsLost(finalDeal, Joker.INSTANCE, plan, control));
  }
}
