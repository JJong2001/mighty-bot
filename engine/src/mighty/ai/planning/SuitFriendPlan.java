package mighty.ai.planning;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import mighty.ai.analysis.HoldingControl;
import mighty.ai.bidding.BiddingHand;
import mighty.game.friend.CardFriend;
import mighty.game.friend.FriendSelection;
import mighty.game.friend.SpecialFriend;
import mighty.game.rule.Rules;
import mighty.model.Card;
import mighty.model.Rank;
import mighty.model.StandardCard;
import mighty.model.Suit;
import mighty.model.Trump;

/** 기루·부기루의 막힌 상위 제거와 반환 지원을 실제 패의 통제 자원으로 설계합니다. */
public record SuitFriendPlan(FriendSelection selection, Suit openingSuit, int connectedWinners) {

  public record Promotion(StandardCard opening, StandardCard blocker, int promotedPoints) {}

  public static Optional<StandardCard> promotionLead(
      List<Card> kept, List<Card> seen, Trump trump, FriendSelection friend) {
    if (trump == Trump.NO_TRUMP || !kept.contains(Rules.mighty(trump))) return Optional.empty();
    return promotions(kept, seen, trump).stream()
        .filter(plan -> friend == SpecialFriend.FIRST_TRICK
            || friend instanceof CardFriend f && f.card().equals(plan.blocker()))
        .map(Promotion::opening).findFirst();
  }

  /** 확정 탑 아래의 점수도 본다. 묻은 카드는 승격 대상도 외부 장벽도 아니다. */
  public static List<Promotion> promotions(List<Card> kept, List<Card> seen, Trump trump) {
    if (trump == Trump.NO_TRUMP) return List.of();
    var mighty = Rules.mighty(trump);
    var result = new ArrayList<Promotion>();
    for (var suit : Suit.values()) {
      if (trump.matches(suit)) continue;
      var low = kept.stream().filter(StandardCard.class::isInstance).map(StandardCard.class::cast)
          .filter(c -> c.suit() == suit && c.points() == 0 && !c.equals(Rules.gun(trump)))
          .min(Comparator.comparingInt(c -> c.rank().value()));
      if (low.isEmpty()) continue;
      StandardCard blocker = null;
      int promoted = 0;
      var ranks = Rank.values();
      for (int i = ranks.length - 1; i >= 0; i--) {
        var card = new StandardCard(suit, ranks[i]);
        if (card.points() == 0) break;
        if (card.equals(mighty)) continue;
        if (!seen.contains(card)) {
          if (blocker != null) break;
          blocker = card;
        } else if (blocker != null && kept.contains(card)) {
          promoted++;
        }
      }
      if (promoted > 0) result.add(new Promotion(low.get(), blocker, promoted));
    }
    result.sort(Comparator.comparingInt(Promotion::promotedPoints).reversed());
    return result;
  }

  public static Optional<SuitFriendPlan> choose(
      BiddingHand hand, Collection<? extends Card> buried, Trump trump) {
    if (trump == Trump.NO_TRUMP || !hand.hasMighty(trump)) {
      return Optional.empty();
    }
    List<Card> owned = new ArrayList<>();
    for (Suit suit : Suit.values()) {
      for (var rank : hand.holding(suit).ranks()) {
        owned.add(new StandardCard(suit, rank));
      }
    }
    if (hand.hasJoker()) {
      Suit primary =
          java.util.Arrays.stream(Suit.values()).filter(trump::matches).findFirst().orElseThrow();
      var control = HoldingControl.analyze(owned, List.copyOf(buried), trump, primary);
      boolean sideControlled =
          java.util.Arrays.stream(Suit.values())
              .filter(suit -> suit != primary)
              .allMatch(
                  suit ->
                      hand.ordinaryTopRunLength(suit, trump)
                          == hand.ordinaryHolding(suit, trump).size());
      // 마쪼만으로 제거할 수 있는 상위라면 별도 지정 프렌드를 낭비하지 않습니다.
      if (control.blockers() <= 2 || control.length() <= control.blockers() || !sideControlled)
        return Optional.empty();
      return highestMissing(owned, buried, trump, primary)
          .map(
              top ->
                  new SuitFriendPlan(new CardFriend(top), primary, control.possibleWinners() + 2));
    }
    if (!hand.hasGun(trump)) return Optional.empty();
    List<SuitFriendPlan> candidates = new ArrayList<>();
    for (Suit suit : Suit.values()) {
      if (trump.matches(suit)) {
        continue;
      }
      var cards =
          owned.stream()
              .map(StandardCard.class::cast)
              .filter(card -> card.suit() == suit && !card.equals(Rules.mighty(trump)))
              .toList();
      if (cards.size() < 3
          || cards.stream()
              .noneMatch(card -> card.points() == 0 && !card.equals(Rules.gun(trump)))) {
        continue;
      }
      var control = HoldingControl.analyze(owned, List.copyOf(buried), trump, suit);
      if (control.blockers() == 0 || control.connected() < 2) {
        continue;
      }
      // 조커프는 한 구를 보탭니다. 지원 뒤 두 장 이상 이어지는 부기루를 비교합니다.
      if (control.blockers() == 1) {
        highestMissing(owned, buried, trump, suit)
            .ifPresent(
                card ->
                    candidates.add(
                        new SuitFriendPlan(new CardFriend(card), suit, control.connected())));
      }
      candidates.add(
          new SuitFriendPlan(
              SpecialFriend.FIRST_TRICK,
              suit,
              control.connected() - Math.max(0, control.blockers() - 1)));
    }
    return candidates.stream()
        .filter(plan -> plan.connectedWinners() >= 2)
        .max(
            Comparator.comparingInt(SuitFriendPlan::connectedWinners)
                .thenComparingInt(plan -> plan.selection() instanceof CardFriend ? 1 : 0));
  }

  private static Optional<StandardCard> highestMissing(
      List<Card> own, Collection<? extends Card> buried, Trump trump, Suit suit) {
    return java.util.Arrays.stream(mighty.model.Rank.values())
        .map(rank -> new StandardCard(suit, rank))
        .filter(
            card ->
                !own.contains(card) && !buried.contains(card) && !card.equals(Rules.mighty(trump)))
        .max(Comparator.comparingInt(card -> card.rank().value()));
  }
}
