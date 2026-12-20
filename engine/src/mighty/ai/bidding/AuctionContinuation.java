package mighty.ai.bidding;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CancellationException;
import java.util.function.Function;
import mighty.game.Seat;
import mighty.game.bidding.Bid;
import mighty.game.bidding.BidOffer;
import mighty.game.bidding.BidPass;
import mighty.game.bidding.BiddingAction;
import mighty.game.bidding.BiddingResult;
import mighty.game.bidding.BiddingState;
import mighty.game.bidding.LegalBiddingActions;
import mighty.game.bidding.PublicBid;
import mighty.game.observation.BiddingView;
import mighty.model.Card;
import mighty.model.Trump;

/** 가상 입찰에서 상대의 첫 상향과 평가 중인 자리의 한 번의 대응을 진행합니다. */
final class AuctionContinuation {
  record Outcome(BiddingState bidding, BiddingResult award, boolean opponentRaised) {}

  private AuctionContinuation() {}

  static AuctionContinuation.Outcome finishSplitEntry(
      BiddingView focus, BidOffer first, Map<Seat, List<Card>> hands) {
    var state = focus.bidding().submit(new PublicBid(focus.self(), first));
    var policy = lightPolicy(focus.self(), AuctionContinuation::pairedEntryRoll);
    boolean raised = false;
    while (!state.isFinished()) {
      if (Thread.currentThread().isInterrupted()) throw new CancellationException();
      var actor = state.currentSeat().orElseThrow();
      var action = actor.equals(focus.self()) ? BidPass.INSTANCE
          : policy.apply(new BiddingView(actor, hands.get(actor), 0, state, focus.mode()));
      raised |= action instanceof BidOffer;
      state = state.submit(new PublicBid(actor, action));
    }
    return new Outcome(state, (BiddingResult) state.result().orElseThrow(), raised);
  }

  // Use the same disguise roll for the same opponent's nth decision on paired boards.
  // The public auction still determines which offers are legal and which bands apply.
  static int pairedEntryRoll(BiddingView view) {
    var cards = view.hand().stream().map(Card::toCode).sorted().toList();
    long ownActions = view.bidding().history().stream()
        .filter(entry -> entry.seat().equals(view.self())).count();
    return RuleBiddingPolicy.openingRoll(java.util.Objects.hash(cards, view.self().index(), ownActions));
  }

  static Outcome allPass(BiddingView focus, BiddingAction first) {
    return finish(focus, first, Map.of(), null);
  }

  static Outcome finish(
      BiddingView focus,
      BiddingAction first,
      Map<Seat, List<Card>> hands,
      Function<BiddingView, BiddingAction> policy) {
    var state = focus.bidding().submit(new PublicBid(focus.self(), first));
    boolean raised = false;
    boolean answered = false;
    while (!state.isFinished()) {
      if (Thread.currentThread().isInterrupted()) throw new CancellationException();
      var seat = state.currentSeat().orElseThrow();
      var standing = state.highestBid().orElseThrow();
      boolean mayBid = !standing.seat().equals(seat)
          && (seat.equals(focus.self()) ? raised && !answered : !raised);
      BiddingAction action = BidPass.INSTANCE;
      if (mayBid && policy != null) {
        var hand = hands.get(seat);
        var seen = new BiddingView(
            seat, hand, seat.equals(focus.self()) ? focus.playerScore() : 0, state, focus.mode());
        AuctionDiagnostics.count(AuctionDiagnostics.Counter.REACTION_CALLS, 1);
        long start = AuctionDiagnostics.start();
        try {
          action = policy.apply(seen);
        } finally {
          AuctionDiagnostics.end(AuctionDiagnostics.Phase.REACTION, start);
        }
        if (seat.equals(focus.self())) {
          answered = true;
        } else if (action instanceof BidOffer) {
          raised = true;
        }
      }
      // 첫 상향 이후에는 평가 대상의 응답까지 기다리고 추가 경쟁은 패스로 닫습니다.
      state = state.submit(new PublicBid(seat, action));
    }
    return new Outcome(state, (BiddingResult) state.result().orElseThrow(), raised);
  }

  static Function<BiddingView, BiddingAction> lightPolicy() {
    return lightPolicy(null);
  }

  static Function<BiddingView, BiddingAction> lightPolicy(Seat focus) {
    return lightPolicy(focus, RuleBiddingPolicy::openingRoll);
  }

  private static Function<BiddingView, BiddingAction> lightPolicy(
      Seat focus, java.util.function.ToIntFunction<BiddingView> roll) {
    Map<List<Card>, EarlyAuctionPlan.HandPlan> early = new HashMap<>();
    Map<List<Card>, List<BidAssessment>> full = new HashMap<>();
    var evaluator = new BiddingHandEvaluator();
    return view -> {
      var standing = (BidOffer) view.bidding().highestBid().orElseThrow().action();
      if (view.self().equals(focus)) {
        var entry = PersonalSuitEntry.decision(view, BiddingHand.from(view.hand()));
        if (entry.isPresent()) return entry.get();
      }
      if (view.self().equals(focus) && standing.bid().points() <= 16) {
        var legal = LegalBiddingActions.bidAndPassActions(view.bidding()).stream()
            .filter(BidOffer.class::isInstance).map(BidOffer.class::cast).toList();
        return new FirstBidPolicy(BiddingHand.from(view.hand())).genuineOffers(legal).stream()
            .<BiddingAction>map(offer -> offer).findFirst().orElse(BidPass.INSTANCE);
      }
      if (standing.bid().points() <= 16) {
        var plan = early.computeIfAbsent(
            view.hand(), cards -> EarlyAuctionPlan.assess(BiddingHand.from(cards)));
        if (plan.applies()) {
          return plan.select(standing.bid(), roll.applyAsInt(view))
              .<BiddingAction>map(BidOffer::new).orElse(BidPass.INSTANCE);
        }
      }
      var assessments = full.computeIfAbsent(
          view.hand(), cards -> evaluator.assess(BiddingHand.from(cards)));
      Bid best = null;
      int preference = Integer.MIN_VALUE;
      for (var legal : LegalBiddingActions.bidAndPassActions(view.bidding())) {
        if (!(legal instanceof BidOffer offer)) continue;
        var suit = assessments.stream()
            .filter(assessment -> assessment.trump() == offer.bid().trump()).findFirst().orElseThrow();
        if (suit.canCompete() && suit.ceilingPoints() >= offer.bid().points()
            && (best == null || offer.bid().points() < best.points()
                || offer.bid().points() == best.points() && suit.preference() > preference)) {
          best = offer.bid();
          preference = suit.preference();
        }
      }
      return best == null ? BidPass.INSTANCE : new BidOffer(best);
    };
  }
}
