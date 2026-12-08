package mighty.ai.bidding;

import java.util.Arrays;
import java.util.Collection;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import mighty.model.Card;
import mighty.model.Trump;

/** 자기 패의 운영 자원을 후보별로 분석한 후 기루와 노기루를 독립 평가합니다. */
public final class BiddingHandEvaluator {

  public List<BidAssessment> assess(BiddingHand hand) {
    return assess(hand, List.of());
  }

  public BidAssessment suited(BiddingHand hand, Trump trump) {
    return SuitBidEvaluator.assess(CandidateResources.from(hand, trump));
  }

  /** 바닥을 보기 전후 모두 보유 여부만으로 검증할 수 있는 노기루 진입 조건입니다. */
  public static boolean hasNoTrumpControl(BiddingHand hand) {
    Trump trump = Trump.NO_TRUMP;
    return hand.hasMighty(trump) || hand.hasJoker() || hand.hasGun(trump);
  }

  /** 버리기 이후에는 주공만 아는 세 장도 후보 제거와 프렌드 계획에 반영합니다. */
  public List<BidAssessment> assess(
      BiddingHand hand, Collection<? extends Card> excluded) {
    return assess(hand, excluded, EnumSet.allOf(Trump.class));
  }

  public List<BidAssessment> assess(
      BiddingHand hand, Collection<? extends Card> excluded,
      Set<Trump> shortlist) {
    return Arrays.stream(Trump.values())
        .filter(shortlist::contains)
        .map(
            trump -> {
              CandidateResources resources = CandidateResources.from(hand, trump);
              return trump == Trump.NO_TRUMP
                  ? NoTrumpBidEvaluator.assess(resources, excluded)
                  : SuitBidEvaluator.assess(resources);
            })
        .toList();
  }
}
