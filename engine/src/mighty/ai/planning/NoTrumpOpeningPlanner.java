package mighty.ai.planning;

import java.util.*;

import static mighty.ai.planning.NoTrumpOpeningPlan.Purpose.*;

import mighty.ai.analysis.HoldingControl;
import mighty.ai.bidding.BiddingHand;
import mighty.game.bidding.Bid;
import mighty.game.bidding.PublicContractHistory;
import mighty.game.deal.DeckFactory;
import mighty.game.friend.*;
import mighty.game.rule.Rules;
import mighty.model.*;

/** 공개 공약과 자기 카드만으로 초구의 지원 목적과 낼 카드를 함께 결정합니다. */
public final class NoTrumpOpeningPlanner {

  private NoTrumpOpeningPlanner() {}

  /** Keep the ace as a second entry when the king is already a winner. */
  public static Optional<StandardCard> sideKingForJoker(List<Card> own, Suit main) {
    var mighty = Rules.mighty(Trump.NO_TRUMP);
    if (!own.contains(mighty) || own.contains(Joker.INSTANCE)
        || own.stream().filter(c -> c instanceof StandardCard s && s.suit() == main
            && !c.equals(mighty)).count() < 5) return Optional.empty();
    return Arrays.stream(Suit.values()).filter(s -> s != main && s != mighty.suit())
        .filter(s -> own.contains(new StandardCard(s, Rank.ACE)))
        .map(s -> new StandardCard(s, Rank.KING)).filter(own::contains).findFirst();
  }

  public static NoTrumpOpeningPlan forCandidate(
      BiddingHand hand,
      Collection<? extends Card> buried,
      Card candidate,
      int points,
      List<Bid> history) {
    FriendSelection selection =
        hand.contains(candidate) ? SpecialFriend.FIRST_TRICK : new CardFriend(candidate);
    return plan(hand, buried, selection, points, history);
  }

  public static NoTrumpOpeningPlan plan(
      BiddingHand hand,
      Collection<? extends Card> buried,
      FriendSelection selection,
      int points,
      List<Bid> history) {
    List<Card> own = DeckFactory.create().stream().filter(hand::contains).toList();
    var tumble =
        points == 15 || points == 16
            ? TumbleNoTrumpPlan.find(hand, buried, new Bid(points, Trump.NO_TRUMP))
                .filter(plan -> selection.equals(new CardFriend(plan.friend())))
            : Optional.<TumbleNoTrumpPlan>empty();
    if (tumble.isPresent()) {
      return new NoTrumpOpeningPlan(
          selection,
          Optional.of(tumble.get().opening()),
          Optional.empty(),
          buried.size() == 3,
          false,
          DEVELOP_SIDE_WITH_CONTROLS);
    }
    if (selection == SpecialFriend.NONE && hand.hasMighty(Trump.NO_TRUMP) && hand.hasJoker()) {
      var main = NoTrumpPlanner.signallingSuit(hand);
      var holding = HoldingControl.analyze(own, List.copyOf(buried), Trump.NO_TRUMP, main);
      if (holding.topRun() > 0 && holding.length() > holding.topRun()) {
        var opening =
            own.stream()
                .filter(StandardCard.class::isInstance)
                .map(StandardCard.class::cast)
                .filter(card -> card.suit() == main)
                .filter(card -> isTop(card, own, buried))
                .max(Comparator.comparingInt(card -> card.rank().value()));
        return new NoTrumpOpeningPlan(
            selection, opening, Optional.empty(), buried.size() == 3, false, DEVELOP_PRIMARY);
      }
    }
    if (!hand.hasMighty(Trump.NO_TRUMP)
        && !hand.hasJoker()
        && hand.hasGun(Trump.NO_TRUMP)
        && selection instanceof CardFriend friend
        && friend.card().equals(Rules.mighty(Trump.NO_TRUMP))) {
      var control = NoTrumpControlPlan.analyze(own, buried);
      if (control.hasIndependentReturn()
          && control.primary() != Rules.mighty(Trump.NO_TRUMP).suit()) {
        var opening =
            own.stream()
                .filter(StandardCard.class::isInstance)
                .map(StandardCard.class::cast)
                .filter(card -> card.suit() == control.primary())
                .filter(card -> isTop(card, own, buried))
                .max(Comparator.comparingInt(card -> card.rank().value()));
        var returned = control.returnEntries().stream().sorted().findFirst();
        return new NoTrumpOpeningPlan(
            selection, opening, returned, buried.size() == 3, false, FORCE_JOKER);
      }
    }
    if (selection instanceof CardFriend called
        && called.card().equals(Rules.mighty(Trump.NO_TRUMP))
        && !hand.hasMighty(Trump.NO_TRUMP)
        && (hand.hasJoker() || !hand.hasGun(Trump.NO_TRUMP))) {
      var main = NoTrumpPlanner.withFriend(hand, buried, called.card()).primary();
      var holding = HoldingControl.analyze(own, List.copyOf(buried), Trump.NO_TRUMP, main);
      var control = NoTrumpControlPlan.analyze(own, buried, main);
      if (points == Bid.MAX_POINTS && buried.size() == 3) {
        var requested = PublicContractHistory.fullNoTrumpReturns(history);
        Suit receiving = requested.isEmpty() ? main : requested.get(0);
        var handoff = fullMightyHandoff(own, List.copyOf(buried), receiving);
        if (handoff.isEmpty() && receiving != main) {
          receiving = main;
          handoff = fullMightyHandoff(own, List.copyOf(buried), receiving);
        }
        if (handoff.isPresent()) {
          return new NoTrumpOpeningPlan(
              selection, handoff, Optional.of(receiving), true, false, MIGHTY_HANDOFF);
        }
      }
      if (points >= 15 && points <= 16 && hand.hasJoker()
          && holding.topRun() > 0 && holding.length() > holding.topRun()
          && !control.runBeforeSupport()) {
        var low = lowest(hand, own.stream()
            .filter(StandardCard.class::isInstance).map(StandardCard.class::cast)
            .filter(card -> card.suit() == main && card.points() == 0)
            .filter(card -> !isTop(card, own, buried)).toList());
        if (low.isPresent()) {
          var safeSide = sideAce(hand, own, main)
              .filter(card -> !card.equals(Rules.mighty(Trump.NO_TRUMP)));
          return new NoTrumpOpeningPlan(selection, safeSide.or(() -> low), Optional.of(main),
              buried.size() == 3, true, MIGHTY_HANDOFF);
        }
      }
      if (control.runBeforeSupport()) {
        var opening =
            own.stream()
                .filter(StandardCard.class::isInstance)
                .map(StandardCard.class::cast)
                .filter(card -> card.suit() == main)
                .max(Comparator.comparingInt(card -> card.rank().value()));
        return new NoTrumpOpeningPlan(
            selection, opening, Optional.empty(), buried.size() == 3, false,
            points == Bid.MAX_POINTS ? RUN_TO_PROMOTE_PARTNER : RUN_PRIMARY);
      }
      if (holding.length() >= 5) {
        boolean hasEntry =
            own.stream()
                .filter(StandardCard.class::isInstance)
                .map(StandardCard.class::cast)
                .anyMatch(card -> card.suit() != main && isTop(card, own, buried));
        if (holding.topRun() == 0 && hasEntry) {
          var promotion =
              sideAce(hand, own, main)
                  .filter(
                      card -> points == Bid.MAX_POINTS && nextRankAvailable(card, hand, buried));
          var request =
              lowest(
                  hand,
                  own.stream()
                      .filter(StandardCard.class::isInstance)
                      .map(StandardCard.class::cast)
                      .filter(card -> card.suit() == main)
                      .toList());
          return new NoTrumpOpeningPlan(
              selection,
              promotion.or(() -> request),
              Optional.empty(),
              buried.size() == 3,
              false,
              promotion.isPresent() ? PROMOTE_PARTNER : REQUEST_FRIEND);
        }
      }
    }
    if (selection instanceof CardFriend called
        && called.card() instanceof Joker
        && hand.hasMighty(Trump.NO_TRUMP)) {
      var main = NoTrumpPlanner.withFriend(hand, buried, called.card()).primary();
      var holding = HoldingControl.analyze(own, List.copyOf(buried), Trump.NO_TRUMP, main);
      if (points == Bid.MAX_POINTS
          && PublicContractHistory.fullNoTrumpReturns(history).stream().findFirst().filter(main::equals).isPresent()
          && holding.topRun() > 0) {
        var sideLosers = own.stream()
            .filter(StandardCard.class::isInstance).map(StandardCard.class::cast)
            .filter(card -> card.suit() != main && !isTop(card, own, buried))
            .toList();
        var sideKing = sideLosers.size() == 1 && sideLosers.get(0).points() == 0
            ? own.stream().filter(StandardCard.class::isInstance).map(StandardCard.class::cast)
                .filter(card -> card.suit() != main && card.rank() == Rank.KING)
                .filter(card -> own.contains(new StandardCard(card.suit(), Rank.ACE)))
                .filter(card -> !card.suit().equals(Rules.mighty(Trump.NO_TRUMP).suit()))
                .findFirst()
            : Optional.<StandardCard>empty();
        if (sideKing.isPresent()) {
          return new NoTrumpOpeningPlan(selection, sideKing, Optional.of(main),
              buried.size() == 3, true, JOKER_SIDE_HANDOFF);
        }
      }
      boolean blockedSide =
          Arrays.stream(Suit.values())
              .filter(suit -> suit != main)
              .map(suit -> HoldingControl.analyze(own, List.copyOf(buried), Trump.NO_TRUMP, suit))
              .anyMatch(side -> side.length() > side.topRun() && side.blockers() > 0);
      if (holding.topRun() == holding.length() && holding.topRun() > 1 && blockedSide) {
        var opening =
            own.stream()
                .filter(StandardCard.class::isInstance)
                .map(StandardCard.class::cast)
                .filter(card -> card.suit() == main)
                .min(Comparator.comparingInt(card -> card.rank().value()));
        return new NoTrumpOpeningPlan(
            selection, opening, Optional.empty(), buried.size() == 3, false, PRESERVE_ENTRY);
      }
      var recoverySuit = points >= 17 ? PublicContractHistory.latestSuit(history)
          .filter(suit -> {
            var run = HoldingControl.analyze(own, List.copyOf(buried), Trump.NO_TRUMP, suit);
            return run.topRun() > 1 && run.topRun() < run.length() && own.stream()
                .anyMatch(card -> card instanceof StandardCard side && side.suit() != suit
                    && side.rank() == Rank.ACE && !side.equals(Rules.mighty(Trump.NO_TRUMP))
                    && isTop(side, own, buried));
          }) : Optional.<Suit>empty();
      if (recoverySuit.isPresent()) {
        var mainTop = own.stream()
            .filter(StandardCard.class::isInstance).map(StandardCard.class::cast)
            .filter(card -> card.suit() == recoverySuit.get() && isTop(card, own, buried))
            .max(Comparator.comparingInt(card -> card.rank().value()));
        return new NoTrumpOpeningPlan(
            selection, mainTop, Optional.empty(), buried.size() == 3, false, PRESERVE_ENTRY);
      }
      var opening = buried.size() == 3 && selection instanceof CardFriend target
              && target.card() == Joker.INSTANCE
          ? sideKingForJoker(own, main).or(() -> sideAce(hand, own, main))
          : sideAce(hand, own, main);
      if (opening.isPresent()) {
        return new NoTrumpOpeningPlan(
            selection, opening, Optional.empty(), buried.size() == 3, false, SECURE_FIRST_TRICK);
      }
    }
    if (selection == SpecialFriend.FIRST_TRICK) {
      Optional<Suit> returned =
          points == 0 || points == Bid.MAX_POINTS
              ? PublicContractHistory.fullNoTrumpReturns(history).stream().findFirst()
                  .or(() -> PublicContractHistory.latestSuit(history))
                  .or(() -> NoTrumpPlanner.openingFriendReturn(hand))
              : points >= 15 && points <= 16
                  ? NoTrumpPlanner.lowOpeningFriendReturn(hand, buried) : Optional.empty();
      // 풀노에서 앞으로 공개할 반환 문양도 같은 계획이 정합니다.
      if (points == Bid.MAX_POINTS && returned.isEmpty()) {
        returned = Optional.of(NoTrumpPlanner.signallingSuit(hand));
      }
      Optional<Suit> requestedReturn = returned;
      var offerings =
          own.stream()
              .filter(StandardCard.class::isInstance)
              .map(StandardCard.class::cast)
              .filter(card -> !card.equals(Rules.mighty(Trump.NO_TRUMP)))
              .filter(card -> !isTop(card, own, buried))
              .toList();
      var matching =
          offerings.stream()
              .filter(card -> card.points() == 0)
              .filter(card -> requestedReturn.filter(card.suit()::equals).isPresent())
              .toList();
      return new NoTrumpOpeningPlan(
          selection,
          lowest(hand, matching.isEmpty() ? offerings : matching),
          returned,
          buried.size() == 3,
          false,
          OPENING_FRIEND);
    }
    if (selection instanceof CardFriend called
        && called.card() instanceof StandardCard target
        && !target.equals(Rules.mighty(Trump.NO_TRUMP))
        && !hand.contains(target)) {
      var request =
          own.stream()
              .filter(StandardCard.class::isInstance)
              .map(StandardCard.class::cast)
              .filter(
                  card ->
                      card.suit() == target.suit() && card.rank().value() < target.rank().value())
              .toList();
      var opening = lowest(hand, request);
      int retainedGain =
          NoTrumpPlanner.connectionGain(hand, target) - opening.map(Card::points).orElse(0);
      boolean otherNeedsSupport =
          Arrays.stream(Suit.values())
              .filter(suit -> suit != target.suit())
              .map(suit -> HoldingControl.analyze(own, List.copyOf(buried), Trump.NO_TRUMP, suit))
              .anyMatch(control -> control.length() > control.topRun());
      int length = hand.ordinaryHolding(target.suit(), Trump.NO_TRUMP).size();
      long outside =
          DeckFactory.create().stream()
              .filter(StandardCard.class::isInstance)
              .map(StandardCard.class::cast)
              .filter(card -> card.suit() == target.suit())
              .filter(card -> !card.equals(Rules.mighty(Trump.NO_TRUMP)))
              .filter(card -> !hand.contains(card) && !buried.contains(card))
              .count();
      int specials = (hand.hasMighty(Trump.NO_TRUMP) ? 1 : 0) + (hand.hasJoker() ? 1 : 0);
      boolean longPrimary =
          target.suit() == NoTrumpPlanner.withFriend(hand, buried, target).primary()
              && length + specials >= outside;
      boolean connection =
          opening.isPresent() && retainedGain >= 2 && otherNeedsSupport && !longPrimary;
      boolean mayPullFriend =
          own.stream()
              .filter(StandardCard.class::isInstance)
              .map(StandardCard.class::cast)
              .anyMatch(
                  card ->
                      card.suit() == target.suit()
                          && !card.equals(Rules.mighty(Trump.NO_TRUMP))
                          && card.rank().value() > target.rank().value());
      return new NoTrumpOpeningPlan(
          selection,
          connection || mayPullFriend ? opening : Optional.empty(),
          Optional.empty(),
          buried.size() == 3,
          connection,
          REQUEST_FRIEND);
    }
    return new NoTrumpOpeningPlan(
        selection, Optional.empty(), Optional.empty(), buried.size() == 3, false, DEFER);
  }

  /** 한 구의 사이드 손실을 넘겨도 자기 탑과 조커로 주력을 이어갈 수 있는 패를 구분합니다. */
  private static Optional<StandardCard> fullMightyHandoff(
      List<Card> own, List<Card> buried, Suit main) {
    var control = NoTrumpControlPlan.analyze(own, buried, main);
    if (!control.runBeforeSupport()) {
      return Optional.empty();
    }
    var sideLosses = own.stream()
        .filter(StandardCard.class::isInstance)
        .map(StandardCard.class::cast)
        .filter(card -> card.suit() != main && !isTop(card, own, buried))
        .toList();
    if (sideLosses.size() != 1) {
      return Optional.empty();
    }
    var probe = sideLosses.get(0);
    return probe.points() == 0 ? Optional.of(probe) : Optional.empty();
  }

  private static Optional<StandardCard> sideAce(BiddingHand hand, List<Card> own, Suit main) {
    return lowest(
        hand,
        own.stream()
            .filter(StandardCard.class::isInstance)
            .map(StandardCard.class::cast)
            .filter(card -> card.suit() != main && card.rank() == Rank.ACE)
            .filter(card -> !card.equals(Rules.mighty(Trump.NO_TRUMP)))
            .toList());
  }

  private static boolean nextRankAvailable(
      StandardCard top, BiddingHand hand, Collection<? extends Card> buried) {
    return Arrays.stream(Rank.values())
        .filter(rank -> rank.value() < top.rank().value())
        .max(Comparator.comparingInt(Rank::value))
        .map(rank -> new StandardCard(top.suit(), rank))
        .filter(card -> !hand.contains(card) && !buried.contains(card))
        .isPresent();
  }

  private static Optional<StandardCard> lowest(BiddingHand hand, List<StandardCard> cards) {
    return cards.stream()
        .min(
            Comparator.comparingInt(StandardCard::points)
                .thenComparingInt(card -> hand.holding(card.suit()).size())
                .thenComparingInt(card -> card.rank().value())
                .thenComparing(Card::toCode));
  }

  private static boolean isTop(
      StandardCard card, List<Card> own, Collection<? extends Card> buried) {
    var control = HoldingControl.analyze(own, List.copyOf(buried), Trump.NO_TRUMP, card.suit());
    return own.stream()
            .filter(StandardCard.class::isInstance)
            .map(StandardCard.class::cast)
            .filter(
                held -> held.suit() == card.suit() && !held.equals(Rules.mighty(Trump.NO_TRUMP)))
            .filter(held -> held.rank().value() >= card.rank().value())
            .count()
        <= control.topRun();
  }
}
