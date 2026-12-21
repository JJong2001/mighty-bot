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
    Optional<StandardCard> openingLead, Optional<StandardCard> secondLead, Optional<Suit> publicReturn,
    Optional<Suit> midTossRecovery, boolean exactFriend) {
  static final String MID_TOSS = "NO_TRUMP_MID_TOSS";

  public PreparationPlan(Bid contract, List<Card> discarded, FriendSelection friend, String reason,
      Optional<StandardCard> openingLead, Optional<StandardCard> secondLead, Optional<Suit> publicReturn,
      Optional<Suit> midTossRecovery) {
    this(contract, discarded, friend, reason, openingLead, secondLead, publicReturn, midTossRecovery, false);
  }

  /** Execute the friend selection that was priced with this preparation. */
  public PreparationPlan withExactFriend() {
    return new PreparationPlan(contract, discarded, friend, reason, openingLead, secondLead,
        publicReturn, midTossRecovery, true);
  }


  public PreparationPlan(Bid contract, List<Card> discarded, FriendSelection friend, String reason,
      Optional<StandardCard> openingLead, Optional<StandardCard> secondLead, Optional<Suit> publicReturn) {
    this(contract, discarded, friend, reason, openingLead, secondLead, publicReturn, Optional.empty());
  }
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

  public boolean requestsMidToss() { return midTossRecovery.isPresent(); }

  public Optional<mighty.model.Suit> lateTossMain() {
    return requestsNoTrumpToss() ? openingLead.map(StandardCard::suit) : midTossRecovery;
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
