package mighty.ai.preparation;

import java.util.*;
import mighty.game.rule.Rules;
import mighty.model.*;

/** 후보 공약의 13장 기준. 사이드의 연속 탑과 특수패는 버릴 물패로 세지 않는다. */
record TrumpDiscardGuard(Trump trump, int limit) {
  static TrumpDiscardGuard from(Trump trump, List<DiscardLine> lines) {
    int looseSides = lines.stream().filter(line -> !trump.matches(line.suit()))
        .mapToInt(DiscardLine::loose).sum();
    return new TrumpDiscardGuard(trump, Math.max(0, 3 - looseSides));
  }

  boolean allows(List<Card> discard) {
    if (trump == Trump.NO_TRUMP) return true;
    int count = 0;
    for (var card : discard) {
      if (card == Joker.INSTANCE || card.equals(Rules.mighty(trump))) return false;
      if (card instanceof StandardCard c && trump.matches(c.suit()) && ++count > limit)
        return false;
    }
    return true;
  }
}
