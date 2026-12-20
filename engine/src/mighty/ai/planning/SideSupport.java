package mighty.ai.planning;

import java.util.*;
import mighty.game.friend.*;
import mighty.game.rule.Rules;
import mighty.model.*;

/**
 * 부기루 상위를 유도할 때 한 장만 빠지면 승격하는 연결과 독립된 점수를 구분한다.
 */
public final class SideSupport {

  private SideSupport() {
  }

  private record Choice(StandardCard lead, int promoted, int length) {

  }

  public static Optional<StandardCard> opening(List<Card> hand, List<Card> buried, Trump trump,
      FriendSelection friend) {
    if (trump == Trump.NO_TRUMP) {
      return Optional.empty();
    }
    var mighty = Rules.mighty(trump);
    boolean feed = friend.equals(new CardFriend(mighty));
    boolean joker = friend.equals(new CardFriend(Joker.INSTANCE));
    if (!feed && !joker && friend != SpecialFriend.FIRST_TRICK) {
      return Optional.empty();
    }
    var seen = new HashSet<Card>(hand);
    seen.addAll(buried);
    var sides = hand.stream().filter(StandardCard.class::isInstance).map(StandardCard.class::cast)
        .filter(c -> !trump.matches(c.suit()) && !c.equals(mighty)).toList();
    boolean ace = sides.stream().anyMatch(c -> c.rank() == Rank.ACE);
    if (joker && (ace || hand.contains(mighty)) ||
        feed && ace && hand.contains(Rules.gun(trump)) && !seen.contains(Joker.INSTANCE)) {
      return Optional.empty();
    }
    var choices = new ArrayList<Choice>();
    for (var suit : Suit.values()) {
      var held = sides.stream().filter(c -> c.suit() == suit)
          .sorted(Comparator.comparingInt(c -> c.rank().value())).toList();
      var low = held.stream().filter(c -> c.points() == 0 && !c.equals(Rules.gun(trump)))
          .findFirst();
      if (low.isEmpty()) {
        continue;
      }
      var exposed = new ArrayList<StandardCard>();
      int promoted = 0;
      int barriers = 0;
      for (var card : held) {
        if (card.points() == 0) {
          continue;
        }
        int gap = 0;
        for (var rank : Rank.values()) {
          if (rank.value() <= card.rank().value()) {
            continue;
          }
          var higher = new StandardCard(suit, rank);
          if (!higher.equals(mighty) && !seen.contains(higher)) {
            gap++;
          }
        }
        if (gap == 1) {
          promoted++;
        }
        if (gap > 1) {
          exposed.add(card);
          barriers = gap;
        }
      }
      if (promoted == 0 && exposed.isEmpty()) {
        continue;
      }
      if (feed && ace && held.stream().noneMatch(c -> c.rank() == Rank.ACE)) {
        continue;
      }
      // 외부 상위가 문양 길이보다 많으면 한 회전 한 장씩 빼는 수순으로는 부족하다.
      // 한 장만 승격 대상이면 A로 먼저 확보하고 기루를 정리한 뒤 지원을 받는다.
      if (feed && promoted == 1 && exposed.isEmpty() && !seen.contains(Joker.INSTANCE)
          && held.stream().filter(c -> c.points() > 0).count() == 2
          && held.get(held.size() - 1).rank() == Rank.ACE
          && hand.stream().filter(c -> c instanceof StandardCard s && trump.matches(s.suit())).count() >= 5) {
        return Optional.of(held.get(held.size() - 1));
      }
      boolean spend = feed && !exposed.isEmpty() && (promoted > 0 || exposed.size() > 1
          || barriers > held.size());
      choices.add(new Choice(spend ? exposed.get(0) : low.get(), promoted, held.size()));
    }
    return choices.stream().max(Comparator.comparingInt(Choice::promoted)
        .thenComparingInt(Choice::length)).map(Choice::lead);
  }
}
