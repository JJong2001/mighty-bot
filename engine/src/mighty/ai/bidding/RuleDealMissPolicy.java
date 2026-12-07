package mighty.ai.bidding;

import java.util.Arrays;
import mighty.game.GameMode;
import mighty.game.bidding.DealMissRules;
import mighty.game.observation.BiddingView;
import mighty.model.*;

/** 선언 자격과 현재 패의 지원·회수 능력을 분리합니다. 재배분의 운은 평가하지 않습니다. */
public final class RuleDealMissPolicy {

  public boolean shouldDeclare(BiddingView view) {
    return assess(view).declare();
  }

  public record Assessment(boolean declare, String reason, int protectedPoints) {}

  public Assessment assess(BiddingView view) {
    if (!DealMissRules.canDeclare(view.bidding(), view.hand(), view.playerScore())) {
      return new Assessment(false, "딜미스 선언 자격이 없습니다.", 0);
    }
    var hand = BiddingHand.from(view.hand());
    boolean mighty = hand.hasMighty(Trump.NO_TRUMP);
    boolean joker = hand.hasJoker();
    // 마쪼는 바닥에 맞춘 주공 운영과 프렌드 지원 모두 가능하므로 다른 평가가 뒤집지 않습니다.
    if (mighty && joker) {
      return new Assessment(false, "마이티와 조커의 개발·회수 및 프렌드 지원 선택권을 유지합니다.", 0);
    }
    // 이번 전략 변경은 오마 기준입니다. 육마·육마 휴식 판의 기존 특수카드 유지 기준은 보존합니다.
    if (view.mode() == GameMode.SIX_PLAYER) {
      return new Assessment(!mighty && !joker, "육마의 기존 특수카드 유지 기준을 적용합니다.", 0);
    }
    if (mighty) {
      boolean covered = waterCount(hand, Suit.SPADE) > 0;
      return new Assessment(!covered,
          covered ? "삽 물패가 마이티의 강제 소모를 막아 프렌드 지원과 삽 기루의 A 공격을 남깁니다."
              : "마이티를 보호할 삽 물패가 없어 강제 소모 뒤의 지원이 취약합니다.", 0);
    }
    if (!joker) {
      return new Assessment(true, "직접 회수 수단과 점수 화력이 부족해 계속 진행하는 대신 5점 비용을 선택합니다.", 0);
    }
    int protectedPoints = Arrays.stream(Suit.values())
        .filter(suit -> waterCount(hand, suit) > 0)
        .mapToInt(suit -> (int) hand.holding(suit).ranks().stream()
            .filter(rank -> rank.value() >= Rank.TEN.value()).count())
        .sum();
    if (protectedPoints >= 2) {
      return new Assessment(false, "조커로 회수하고 물패가 보호하는 두 점 이상의 점수로 화력을 지원합니다.", protectedPoints);
    }
    // 일반 A는 지원 점수와 달리 독립 회수가 가능합니다. 단순히 다른 문양이 길다는 이유로
    // T/J 등의 노출된 점수를 같은 회수 카드로 평가하지 않습니다.
    boolean coveredAce = Arrays.stream(Suit.values()).anyMatch(suit ->
        hand.ordinaryHolding(suit, Trump.NO_TRUMP).contains(Rank.ACE)
            && waterCount(hand, suit) > 0);
    return new Assessment(!coveredAce,
        coveredAce ? "받침 있는 일반 A와 조커의 독립 회수 경로를 유지합니다."
            : "조커 외 회수 경로와 보호되는 점수 화력이 부족해 5점 비용을 선택합니다.", protectedPoints);
  }

  private static long waterCount(BiddingHand hand, Suit suit) {
    return hand.holding(suit).ranks().stream().filter(rank -> rank.value() < Rank.TEN.value()).count();
  }
}
