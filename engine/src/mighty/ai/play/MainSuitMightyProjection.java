package mighty.ai.play;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import mighty.ai.play.BoardInference.MainSuitMightyOutlook;
import mighty.game.Role;
import mighty.game.Seat;
import mighty.game.TrickNumber;
import mighty.game.action.Action;
import mighty.game.action.StandardPlay;
import mighty.game.friend.NoFriend;
import mighty.game.friend.RevealedFriend;
import mighty.game.observation.View;
import mighty.game.rule.Rules;
import mighty.model.StandardCard;
import mighty.model.Suit;

/** 자기 패와 공개 보유 후보로 주력 상위를 한 번 더 끌어낼 가치를 계산합니다. */
final class MainSuitMightyProjection {

  private MainSuitMightyProjection() {}

  static Optional<MainSuitMightyOutlook> assess(
      BoardInference board, View view, Action action, Suit primary) {
    if (view.role() != Role.DECLARER
        || view.hand().size() < 3
        || !(view.context().friendStatus() instanceof RevealedFriend
            || view.context().friendStatus() instanceof NoFriend)) {
      return Optional.empty();
    }
    var mighty = Rules.mighty(view.contract().trump());
    if (!action.card().equals(mighty)) {
      return view.hand().contains(mighty)
          ? Optional.of(new MainSuitMightyOutlook(mighty, 0, 0, 0, List.of()))
          : Optional.empty();
    }
    var rank = Comparator.comparingInt((StandardCard card) -> card.rank().value());
    var own =
        view.hand().stream()
            .filter(StandardCard.class::isInstance)
            .map(StandardCard.class::cast)
            .filter(card -> card.suit() == primary && !card.equals(mighty))
            .sorted(rank.reversed())
            .toList();
    var outside = board.cards().outsideCards(primary).stream().sorted(rank.reversed()).toList();
    if (own.size() < 2 || outside.isEmpty()) {
      return Optional.empty();
    }
    var recovery = own.get(0);
    var blocker = outside.get(0);
    var next = new TrickNumber(view.trickNumber().value() + 1);
    var conditions = Rules.conditionsFor(view.contract().trump(), next, new StandardPlay(recovery, false));
    int strength = Rules.strength(recovery, conditions);
    if (rank.compare(blocker, own.get(1)) <= 0
        || board.cards().outsideCards().stream()
            .filter(card -> Rules.strength(card, conditions) > strength)
            .anyMatch(card -> !board.locations().possibleHolders(card).isEmpty())) {
      return Optional.empty();
    }

    var lowerOutside = outside.subList(1, outside.size());
    var promoted = own.subList(1, own.size()).stream()
        .filter(card -> lowerOutside.stream().noneMatch(other -> rank.compare(other, card) > 0))
        .limit(view.hand().size() - 2L)
        .toList();
    var holders = board.locations().possibleHolders(blocker);
    if (promoted.isEmpty()
        || holders.isEmpty()
        || lowerOutside.stream()
            .anyMatch(card -> !board.locations().possibleHolders(card).equals(holders))) {
      return Optional.empty();
    }

    var trumps = board.cards().trumps();
    int spaces = holders.stream().mapToInt(trumps::remainingHand).sum();
    int lower = lowerOutside.size();
    double placements = combinations(spaces - 1, lower);
    if (placements == 0) {
      return Optional.empty();
    }
    double oppositionShare = 0;
    double clears = 0;
    double survives = 0;
    for (var holder : holders.stream().sorted(Comparator.comparingInt(Seat::index)).toList()) {
      if (board.knownAlly(view, holder)) {
        continue;
      }
      int hand = trumps.remainingHand(holder);
      double ownsBlocker = (double) hand / spaces;
      boolean stillToPlay = view.trick().stream().noneMatch(play -> play.seat().equals(holder));
      int drawsBeforeBlocker = stillToPlay ? 1 : 0;
      // 같은 공개 보유 후보를 갖는 문양 카드만 남은 손패 칸에 같은 가중치로 놓습니다.
      // 상대는 낮은 카드가 있으면 그 카드를 내고 상위를 보존한다고 가정합니다.
      double alreadyClears = stillToPlay ? combinations(spaces - hand, lower) / placements : 0;
      double clearsNext =
          combinations(hand - 1, drawsBeforeBlocker)
              * combinations(spaces - hand, lower - drawsBeforeBlocker)
              / placements;
      oppositionShare += ownsBlocker;
      clears += ownsBlocker * clearsNext;
      survives += ownsBlocker * Math.max(0, 1 - alreadyClears - clearsNext);
    }
    return Optional.of(
        new MainSuitMightyOutlook(recovery, oppositionShare, clears, survives, promoted));
  }

  private static double combinations(int available, int chosen) {
    if (chosen < 0 || chosen > available) {
      return 0;
    }
    double result = 1;
    for (int i = 0; i < chosen; i++) {
      result *= (double) (available - i) / (i + 1);
    }
    return result;
  }
}
