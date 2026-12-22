package mighty.application.round;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import mighty.ai.preparation.FriendPolicy;
import mighty.ai.preparation.NoTrumpJokerOpening;
import mighty.ai.preparation.PreparationPlanner;
import mighty.ai.preparation.PreparationDeclarations;
import mighty.ai.preparation.PreparationPlan;
import mighty.game.bidding.Bid;
import mighty.game.friend.FriendSelection;
import mighty.game.round.RoundState;
import mighty.model.Card;

/** 공약 변경을 적용한 뒤 해당 준비 단계의 행동을 제출합니다. */
public final class RoundPreparation {

  private final PreparationPlanner planner;
  private final FriendPolicy friendPolicy;
  private final Map<RoundState, PreparationPlan> pending =
      Collections.synchronizedMap(new WeakHashMap<>());

  public RoundPreparation(PreparationPlanner planner, FriendPolicy friendPolicy) {
    this.planner = planner;
    this.friendPolicy = friendPolicy;
  }

  public <E extends Exception> void beforeKitty(RoundState round, Submission<Bid, E> revise)
      throws E {
    var actor = round.currentSeat().orElseThrow();
    var history = round.contractHistory();
    var hand = round.beforeKittyHand(actor);
    Bid selected = planner.beforeKittyContract(hand, history.get(0), round.contract(), actor,
        round.publicBids());
    if (!selected.equals(round.contract())) {
      revise.apply(selected);
    }
  }

  public <E extends Exception> void discard(
      RoundState round, Submission<Bid, E> revise, Submission<List<Card>, E> submit) throws E {
    var actor = round.currentSeat().orElseThrow();
    var history = round.contractHistory();
    var view = round.discardView(actor);
    var plan = planner.choose(view, history.get(0), history);
    applyDiscardPlan(round, plan, revise, submit);
    pending.put(round, plan);
  }

  public static <E extends Exception> void applyDiscardPlan(
      RoundState round, PreparationPlan plan,
      Submission<Bid, E> revise, Submission<List<Card>, E> submit) throws E {
    var actor = round.currentSeat().orElseThrow();
    var history = round.contractHistory();
    for (var bid :
        PreparationDeclarations.discardDeclarations(
            round.discardView(actor), history.get(0), history, plan)) {
      revise.apply(bid);
    }
    submit.apply(plan.discarded());
  }

  public <E extends Exception> void chooseFriend(
      RoundState round, Submission<Bid, E> revise, Submission<FriendSelection, E> submit) throws E {
    var actor = round.currentSeat().orElseThrow();
    var history = round.contractHistory();
    var view = round.friendView(actor);
    var pendingPlan = pending.get(round);
    var plan = pendingPlan != null && pendingPlan.contract().equals(view.contract())
        ? NoTrumpJokerOpening.finish(pendingPlan, view.hand()) : pendingPlan;
    if (plan != null) {
      if (!Set.copyOf(plan.discarded()).equals(Set.copyOf(view.discardedCards()))) {
        throw new IllegalStateException("선택한 버림과 공약이 실제 준비 상태와 다릅니다.");
      }
      if (!plan.contract().equals(view.contract())) {
        // 버림 이후 합법적으로 바뀐 공약에는 이전 프렌드와 선출 계획을 쓰지 않는다.
        applyFriendDeclarations(round, List.of(), revise, submit);
      } else if (plan.exactFriend() || plan.openingLead().isPresent() || plan.contract().trump() == mighty.model.Trump.NO_TRUMP) {
        var declarations = PreparationDeclarations.declarationSequence(
            view, history.get(0), history, plan);
        for (var bid : declarations) revise.apply(bid);
        submit.apply(plan.friend());
        plan.openingLead().ifPresent(card -> round.planOpeningLeads(actor, card, plan.secondLead(), plan.lateTossMain()));
      } else {
        choosePreparedFriend(round, plan.contract(), revise, submit);
      }
    } else {
      applyFriendDeclarations(
          round, planner.declarations(view, history.get(0), history), revise, submit);
    }
    pending.remove(round);
  }

  public <E extends Exception> void choosePreparedFriend(
      RoundState round, Bid selected,
      Submission<Bid, E> revise, Submission<FriendSelection, E> submit) throws E {
    var actor = round.currentSeat().orElseThrow();
    var history = round.contractHistory();
    var resolved =
        planner.resolvePreparedContract(round.friendView(actor), history.get(0), history, selected);
    applyFriendDeclarations(round, resolved.declarations(), revise, submit);
  }

  private <E extends Exception> void applyFriendDeclarations(
      RoundState round, List<Bid> declarations,
      Submission<Bid, E> revise, Submission<FriendSelection, E> submit) throws E {
    var actor = round.currentSeat().orElseThrow();
    for (var bid : declarations) {
      revise.apply(bid);
    }
    // 최종 공약을 적용한 뒤의 관측으로 프렌드를 선택합니다.
    var view = round.friendView(actor);
    if (view.contract().trump() == mighty.model.Trump.NO_TRUMP) {
      var plan = planner.finalNoTrumpFriend(view);
      submit.apply(plan.friend());
      plan.openingLead().ifPresent(card -> round.planOpeningLeads(actor, card, plan.secondLead(), plan.lateTossMain()));
    } else {
      var development=planner.finalDevelopmentFriend(view);
      if(development.isPresent()) {
        var plan=development.get();
        submit.apply(plan.friend());
        plan.openingLead().ifPresent(card->round.planOpeningLeads(actor,card,plan.secondLead(),plan.lateTossMain()));
      } else submit.apply(friendPolicy.choose(view));
    }
  }

  @FunctionalInterface
  public interface Submission<T, E extends Exception> {

    void apply(T value) throws E;
  }
}
