package mighty.ai.preparation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import mighty.ai.bidding.BiddingHand;
import mighty.ai.bidding.BiddingHandEvaluator;
import mighty.data.CardParser;
import mighty.game.Seat;
import mighty.game.bidding.Bid;
import mighty.game.observation.DiscardView;
import mighty.model.Trump;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class PreparationPlannerContractChoiceTest {

  @ParameterizedTest
  @CsvSource({
    "S6 SA DK H3 HQ HA C5 C6 C10 JK, 15, NO_TRUMP",
    "SK S3 HJ H10 H9 CA CK CJ C2 JK, 15, NO_TRUMP",
    "SA SK S5 S3 D10 HA HK H3 H2 CK, 15, NO_TRUMP",
    "SA SJ S8 S3 DJ D5 D4 D2 H10 C4, 16, DIAMOND",
    "S2 S3 S7 D4 D8 H5 H9 HJ C6 C8, 15, NO_TRUMP"
  })
  @DisplayName("닷노 낙찰 후 바닥 전에는 노기루 성공 길과 확정된 주력 문양을 차례로 본다")
  void choosesBeforeKittyFromNoTrumpRouteAndSingleMainSuit(String hand, int points, Trump trump) {
    var award = new Bid(15, Trump.NO_TRUMP);
    var actual = new PreparationPlanner().beforeKittyContract(CardParser.parseList(hand), award, award);
    if (hand.equals("SK S3 HJ H10 H9 CA CK CJ C2 JK")) {
      assertTrue(mighty.game.bidding.ContractChangeRules.canChange(
          award,award,actual,mighty.game.GamePhase.BEFORE_KITTY));
      assertTrue(java.util.Set.of(award,new Bid(16,Trump.CLUB)).contains(actual),
          () -> "Keep the 15NT award or take the bounded club conversion; got " + actual);
    } else {
      assertEquals(new Bid(points, trump),actual);
    }
  }

  @ParameterizedTest
  @CsvSource({"D2 H2 S5, 15, NO_TRUMP", "S2 S3 S4, 17, SPADE"})
  @DisplayName("같은 닷노 낙찰 패도 실제 바닥에 따라 닷노 유지와 곱기루 전환이 달라진다")
  void reevaluatesSameNoTrumpHandWithActualKitty(String kitty, int points, Trump trump) {
    var award = new Bid(15, Trump.NO_TRUMP);
    var hand = CardParser.parseList("S6 SA DK H3 HQ HA C5 C6 C10 JK " + kitty);
    var plan = new PreparationPlanner().choose(new DiscardView(new Seat(0), award, hand), award);
    assertEquals(new Bid(points, trump), plan.contract());
  }

  @Test
  @DisplayName("바닥 뒤 노기루가 경쟁 불가면 가능한 기루 공약으로 전환한다")
  void offersLegalDiamondRecoveryWhenTheAwardedNoTrumpHasNoRoute() {
    var seen = CardParser.parseList("SA SJ S8 S3 DJ D5 D4 D2 H10 C4 D3 H2 C2");
    var award = new Bid(15, Trump.NO_TRUMP);
    var view = new DiscardView(new Seat(0), award, seen);
    var candidate = new Bid(17, Trump.DIAMOND);
    assertTrue(mighty.game.bidding.ContractChangeRules.canChange(
        award, award, candidate, mighty.game.GamePhase.DISCARD));
    var options = new DiscardPlanExplorer().explore(view, award).stream()
        .map(DiscardPlanExplorer.Candidate::plan).toList();
    assertTrue(options.stream().anyMatch(p -> p.contract().equals(candidate)
            && p.friend().equals(new mighty.game.friend.CardFriend(mighty.model.Joker.INSTANCE))
            && p.discarded().stream().noneMatch(c -> c instanceof mighty.model.StandardCard s
                && s.suit() == mighty.model.Suit.DIAMOND)),
        () -> "Admit the legal, five-diamond Joker-friend route for comparison; generated plans=" + options);
  }
}
