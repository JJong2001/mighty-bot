package mighty.game.observation;

import java.util.List;
import java.util.Optional;
import mighty.model.Card;
import mighty.model.StandardCard;

public record DeclarerInfo(
    List<Card> hand, List<Card> discardedCards, Optional<StandardCard> openingLead) implements PrivateInfo {
  public DeclarerInfo(List<Card> hand, List<Card> discardedCards) {
    this(hand, discardedCards, Optional.empty());
  }


  public DeclarerInfo {
    hand = List.copyOf(hand);
    discardedCards = List.copyOf(discardedCards);
    if (discardedCards.size() != 3) {
      throw new IllegalArgumentException("주공이 버린 카드는 3장이어야 합니다.");
    }
  }
}
