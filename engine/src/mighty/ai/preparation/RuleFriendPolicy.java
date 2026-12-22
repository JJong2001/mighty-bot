package mighty.ai.preparation;

import java.util.Objects;
import mighty.ai.bidding.BiddingHand;
import mighty.ai.bidding.ContestedSuitAuction;
import mighty.ai.planning.HighNoTrumpPlan;
import mighty.ai.planning.MightyDrawPlan;
import mighty.ai.planning.RecoverySequence;
import mighty.ai.planning.TumbleNoTrumpPlan;
import mighty.ai.planning.BidderSupportPlan;
import mighty.ai.planning.NoTrumpPlanner;
import mighty.ai.planning.NoTrumpSoloPlan;
import mighty.ai.planning.SuitFriendPlan;
import mighty.ai.planning.distribution.NoTrumpDistributionEvaluator;
import mighty.game.friend.CardFriend;
import mighty.game.friend.FriendSelection;
import mighty.game.friend.SpecialFriend;
import mighty.game.observation.FriendView;
import mighty.game.rule.Rules;
import mighty.model.Card;
import mighty.model.Joker;
import mighty.model.Trump;

/** 기루의 마이티 확보와 노기루 공통 운영 계획의 지원 카드를 구분합니다. */
public final class RuleFriendPolicy implements FriendPolicy {

  @Override
  public FriendSelection choose(FriendView view) {
    Objects.requireNonNull(view);
    var selected = chooseBaseline(view);
    return PreparationPlanner.developmentFriendPlan(view,selected)
        .map(PreparationPlan::friend).orElse(selected);
  }

  FriendSelection chooseBaseline(FriendView view) {
    var selected = chooseRaw(view);
    return NoTrumpJokerOpening.requiresWinner(view.contract(), selected)
            && NoTrumpJokerOpening.winner(view.hand(), view.discardedCards()).isEmpty()
        ? SpecialFriend.FIRST_TRICK : selected;
  }

  private FriendSelection chooseRaw(FriendView view) {
    // 외부 마이티를 부를 수 있으면 별도 지원 후보의 기대값 비교보다 우선합니다.
    var mighty = Rules.mighty(view.contract().trump());
    if (!owns(view, mighty)) {
      if (view.contract().trump() == Trump.NO_TRUMP
          && !NoTrumpJokerOpening.requiresWinner(view.contract(), new CardFriend(Joker.INSTANCE))
          && RecoverySequence.mightyFriendOpening(view.hand(), view.discardedCards()).isEmpty()
          && MightyDrawPlan.find(view.hand(), view.discardedCards())
              .filter(path -> path.allows(view.contract())).isPresent()) {
        return new CardFriend(Joker.INSTANCE);
      }
      return new CardFriend(mighty);
    }
    if (NoTrumpSoloPlan.find(view.hand(), view.discardedCards(), view.contract()).isPresent()) {
      return SpecialFriend.NONE;
    }
    var hand = BiddingHand.from(view.hand());
    var support = bidderEntry(view, hand);
    if (support.isPresent()) return support.get();
    var retained = chooseExisting(view, hand);
    return NoTrumpDistributionEvaluator.bestSupport(
        hand, view.discardedCards(), view.contract(), view.contractHistory(), retained);
  }

  static java.util.Optional<CardFriend> bidderEntry(FriendView view, BiddingHand hand) {
    if (!hand.hasJoker() || !hand.hasMighty(Trump.NO_TRUMP)) return java.util.Optional.empty();
    return BidderSupportPlan.forContract(hand, view.self(), view.auction(), view.contract(),
        view.discardedCards()).filter(BidderSupportPlan::callsNextHonor)
        .filter(p -> p.called().rank() == mighty.model.Rank.KING && !owns(view, p.called()))
        .filter(p -> hand.holding(p.transfer()).contains(mighty.model.Rank.ACE)
            && hand.holding(p.transfer()).size() == 2)
        .map(p -> new CardFriend(p.called()));
  }

  private FriendSelection chooseExisting(FriendView view, BiddingHand hand) {
    if (hand.hasMighty(Trump.NO_TRUMP)) {
      var support =
          BidderSupportPlan.forContract(
                  hand, view.self(), view.auction(), view.contract(), view.discardedCards())
              .filter(plan -> !owns(view, plan.called()));
      if (support.isPresent()) {
        var plan = support.get();
        return plan.callsNextHonor()
            ? ContestedSuitAuction.preferredFriend(view, plan, chooseUsual(view, hand))
            : new CardFriend(plan.called());
      }
    }
    return chooseUsual(view, hand);
  }

  private FriendSelection chooseUsual(FriendView view, BiddingHand hand) {
    if (view.contract().trump() == Trump.NO_TRUMP) {
      var tumble = TumbleNoTrumpPlan.find(hand, view.discardedCards(), view.contract());
      if (tumble.isPresent()) {
        return new CardFriend(tumble.get().friend());
      }
      if (view.contract().points() == 16
          || view.contract().points() == 17
          || view.contract().points() == 20) {
        var support =
            HighNoTrumpPlan.find(hand)
                .filter(plan -> view.contract().points() != 20 || plan.canRun(hand))
                .flatMap(plan -> plan.support(view, hand))
                .filter(card -> !view.discardedCards().contains(card));
        if (support.isPresent()) {
          return new CardFriend(support.get());
        }
      }
      if ((hand.hasJoker()
              || hand.hasGun(Trump.NO_TRUMP)
              || hand.ordinaryTopRunLength(NoTrumpPlanner.signallingSuit(hand), Trump.NO_TRUMP)
                  >= 5)
          && view.contract().points() >= 18
          && NoTrumpDistributionEvaluator.soloCeiling(
                  NoTrumpDistributionEvaluator.evaluateSolo(hand, view.discardedCards()))
              >= view.contract().points()) {
        return SpecialFriend.NONE;
      }
      var plan = NoTrumpPlanner.analyze(hand, view.discardedCards());
      if (plan.available()) {
        var support =
            NoTrumpDistributionEvaluator.bestSupport(
                hand, view.discardedCards(), view.contract().points(), view.contractHistory());
        return support.plan().selection();
      }
    }
    var side = SuitFriendPlan.choose(hand, view.discardedCards(), view.contract().trump());
    if (side.isPresent()) {
      return side.get().selection();
    }
    if (!owns(view, Joker.INSTANCE)) {
      return new CardFriend(Joker.INSTANCE);
    }
    return SpecialFriend.FIRST_TRICK;
  }

  /** 자기 손패와 자기 버린 카드만 확인하며 실제 상대 소유자는 조회하지 않습니다. */
  private static boolean owns(FriendView view, Card card) {
    return view.hand().contains(card) || view.discardedCards().contains(card);
  }
}
