package mighty.ai.preparation;

import java.util.*;
import mighty.game.rule.Rules;
import mighty.model.*;

/** 후보 공약의 13장 기준. 마이티와 조커를 제외한 사이드가 모자랄 때만 최소한의 기루 손실을 계산한다. */
record TrumpDiscardGuard(Trump trump, int limit) {
  static TrumpDiscardGuard from(Trump trump, List<DiscardLine> lines) {
    int ordinarySides = lines.stream().filter(line -> !trump.matches(line.suit()))
        .mapToInt(DiscardLine::size).sum();
    return new TrumpDiscardGuard(trump, Math.max(0, 3 - ordinarySides));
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
