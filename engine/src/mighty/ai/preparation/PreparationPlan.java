package mighty.ai.preparation;

import java.util.List;
import java.util.Optional;
import mighty.game.bidding.Bid;
import mighty.game.friend.FriendSelection;
import mighty.model.Card;
import mighty.model.StandardCard;
import mighty.model.Suit;

/** 주공 자기 13장으로 비교한 공약·버리기·프렌드의 일관된 선택입니다. */
public record PreparationPlan(
    Bid contract, List<Card> discarded, FriendSelection friend, String reason,
    Optional<StandardCard> openingLead, Optional<StandardCard> secondLead, Optional<Suit> publicReturn) {
  public PreparationPlan(Bid contract, List<Card> discarded, FriendSelection friend, String reason,
      Optional<StandardCard> openingLead, Optional<StandardCard> secondLead) {
    this(contract, discarded, friend, reason, openingLead, secondLead, Optional.empty());
  }
  public PreparationPlan(Bid contract, List<Card> discarded, FriendSelection friend, String reason,
      Optional<StandardCard> openingLead) {
    this(contract, discarded, friend, reason, openingLead, Optional.empty());
  }

  public PreparationPlan(Bid contract, List<Card> discarded, FriendSelection friend, String reason) {
    this(contract, discarded, friend, reason, Optional.empty());
  }


  public boolean requestsOneTrickShedding() {
    return "ONE_TRICK_SHEDDING".equals(reason);
  }

  public boolean requestsNoTrumpToss() {
    return "NO_TRUMP_TOSS".equals(reason);
  }

  public Optional<mighty.model.Suit> lateTossMain() {
    return requestsNoTrumpToss() ? openingLead.map(StandardCard::suit) : Optional.empty();
  }

  public boolean requestsNoTrumpSupportTrial() {
    return requestsOneTrickShedding() || requestsNoTrumpToss();
  }

  public PreparationPlan {
    discarded = List.copyOf(discarded);
    if (secondLead.isPresent() && (openingLead.isEmpty() || secondLead.equals(openingLead)))
      throw new IllegalArgumentException("2구 선출에는 별도의 초구 카드가 필요합니다.");
  }
}
