package mighty.ai.play;

import mighty.game.observation.View;
import mighty.game.rule.Rules;
import mighty.model.*;

/** 자기 패와 공개 카운팅으로 기루가 외부 상위 소모를 버틸 장수를 계산합니다. */
public final class TrumpSurvival {

  private final View view;
  private final PlayFacts facts;

  public TrumpSurvival(View view, PlayFacts facts) {
    this.view = view;
    this.facts = facts;
  }

  /** 탑을 소비하면 승격되는 외부 카드와 제거 수단에 버틸 받침을 함께 셉니다. */
  public record GuardOutlook(int lowerCover, int removalThreats, int promotedOutside) {
    public boolean hasRepeatedControl() {
      return lowerCover > removalThreats + 1 && promotedOutside > 0;
    }
  }

  public GuardOutlook guardOutlook(StandardCard card) {
    var own = new TrumpControl(view, facts).own();
    int cover = (int) own.stream().filter(c -> c.rank().value() < card.rank().value()).count();
    int promoted =
        (int)
            facts.cards().trumps().outside().stream()
                .filter(c -> c.rank().value() < card.rank().value())
                .filter(
                    c ->
                        own.stream()
                            .noneMatch(
                                held ->
                                    !held.equals(card) && held.rank().value() > c.rank().value()))
                .count();
    return new GuardOutlook(cover, threatsAbove(card), promoted);
  }

  /** 미소모 마이티·활성 조커·더 높은 일반 기루를 중복 없이 셉니다. */
  public int threatsAbove(StandardCard card) {
    Card mighty = Rules.mighty(view.contract().trump());
    return (int)
        facts.cards().outsideCards().stream()
            .filter(
                outside ->
                    outside.equals(mighty)
                        || (outside instanceof Joker && view.trickNumber().value() < 10)
                        || (outside instanceof StandardCard higher
                            && !higher.equals(mighty)
                            && higher.suit() == card.suit()
                            && higher.rank().value() > card.rank().value()))
            .count();
  }

  /** 상대 상위가 순서대로 소모되어도 해당 높이의 공격 기회를 남길 장수인지 확인합니다. */
  public boolean survives(StandardCard card) {
    return survivesAfterSpending(card, 0);
  }

  /** 다른 기루를 먼저 간에 쓴 뒤에도 점수 기루를 지킬 받침이 남는지 확인합니다. */
  public boolean survivesAfterSpending(StandardCard card, int spentTrumps) {
    if (!view.contract().trump().matches(card.suit())) {
      return false;
    }
    return new TrumpControl(view, facts).own().size() - spentTrumps > threatsAbove(card);
  }

  /** 일반 상위에 막힌 점수는 받침 하나를 먼저 쓰면 잃을 수 있습니다. 특수카드만 남은 일반 탑카의 기존 장수 수비와 구분합니다. */
  public boolean canPreserveWhenRuffing(StandardCard card) {
    boolean ordinaryBlocker =
        facts.cards().trumps().outside().stream()
            .anyMatch(higher -> higher.rank().value() > card.rank().value());
    if (!ordinaryBlocker) {
      return survives(card);
    }
    // 더 높은 자기 점수는 이 카드 대신 희생할 받침이 아닙니다.
    long lowerCover =
        new TrumpControl(view, facts)
            .own().stream().filter(held -> held.rank().value() < card.rank().value()).count();
    return lowerCover - 1 >= threatsAbove(card);
  }
}
