package mighty.ai.preparation;

import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import java.util.stream.Stream;
import mighty.ai.bidding.*;
import mighty.data.CardParser;
import mighty.game.*;
import mighty.game.bidding.*;
import mighty.game.friend.CardFriend;
import mighty.game.observation.*;
import mighty.game.rule.Rules;
import mighty.model.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.*;

class PreparationFeedbackTest {

  @ParameterizedTest
  @CsvSource({
    "SA S3 S4 S6 SJ DA DK C6 CK H2 H4 H6 H8, C6 CK SJ, C6 CK DA",
    "SA H3 H4 H6 HJ CA CK D6 DK S2 S4 S5 S8, D6 DK HJ, D6 DK CA",
    "SA S2 S3 S4 SJ DA DK C6 CK H2 H4 H6 H8, C6 CK SJ, C6 CK DK"
  })
  void preservesEstablishedTopsOverBlockedOrMerelyConnectedSide(
      String seen, String keepTops, String keepLength) {
    var own = cards(seen);
    var safeDiscard = cards(keepTops);
    var riskDiscard = cards(keepLength);
    var safe = new ArrayList<>(own);
    safe.removeAll(safeDiscard);
    var risk = new ArrayList<>(own);
    risk.removeAll(riskDiscard);
    var evaluator = new RetainedHandEvaluator();
    var established = evaluator.assess(safe, safeDiscard, Trump.NO_TRUMP);
    var blocked = evaluator.assess(risk, riskDiscard, Trump.NO_TRUMP);
    assertEquals(0, blocked.development());
    assertTrue(established.topCards() > blocked.topCards());
    assertTrue(established.mighty() && blocked.mighty());
    assertFalse(established.joker() || blocked.joker());
    assertEquals(2, established.topCards());
    // A를 묻으면 K가 승격되고 K를 묻으면 A가 남는다.
    assertEquals(1, blocked.topCards());
  }

  @Test
  void creditsDevelopmentWhenJokerAndSeparateRecoveryCanPromoteTheSide() {
    var hand = cards("JK DA DK CQ CK C4 H2 H4 S3 S5");
    var buried = cards("D2 D3 H8");
    var assessment = new RetainedHandEvaluator().assess(hand, buried, Trump.NO_TRUMP);
    assertEquals(2, assessment.topCards());
    assertEquals(2, assessment.development());
  }

  @Test
  void buriesIsolatedSidePointWithoutSpendingRecoveryAce() {
    var view =
        new DiscardView(
            new Seat(0),
            new Bid(16, Trump.DIAMOND),
            cards("S4 S8 D3 D4 D5 D6 D9 DQ DK C10 CA JK H3"));
    var plan = new PreparationPlanner().choose(view);
    assertTrue(Set.of(view.contract(), new Bid(17, Trump.NO_TRUMP)).contains(plan.contract()),
        () -> "Either stay in playable diamonds or convert with support without losing the recovery ace: " + plan);
    assertTrue(plan.discarded().contains(CardParser.parse("C10")));
    assertFalse(plan.discarded().contains(CardParser.parse("CA")));
    assertFalse(
        plan.discarded().stream()
            .anyMatch(card -> card instanceof StandardCard c && c.suit() == Suit.DIAMOND));
  }

  @Test
  void doesNotCutProtectedSideJackToAvoidSingletonWater() {
    var view =
        new DiscardView(
            new Seat(0),
            new Bid(15, Trump.HEART),
            cards("S3 S4 D2 D3 DJ DK C2 C10 H2 H9 HJ HQ HK"));
    var discarded = new RuleDiscardPolicy().choose(view);
    assertTrue(Collections.disjoint(discarded, cards("D2 D3 DJ DK")));
    var chosen = new ArrayList<>(view.hand());
    chosen.removeAll(discarded);
    assertEquals(10, chosen.size());
    assertTrue(chosen.containsAll(cards("H2 H9 HJ HQ HK")));
    assertTrue(discarded.contains(CardParser.parse("C10")), discarded::toString);
    assertEquals(1, chosen.stream().filter(cards("S3 S4 C2")::contains).count());
  }

  @ParameterizedTest
  @ValueSource(strings = {"D2", "D4", "D5", "D7", "D8", "D9"})
  void retainsLongSideInsteadOfScatteredWater(String extra) {
    var hand = cards("SJ SA D3 D6 DJ DA C3 C4 C5 C10 H3 H8 " + extra);
    var view = new DiscardView(new Seat(0), new Bid(16, Trump.DIAMOND), hand);
    assertEquals(
        new HashSet<>(cards("SJ H3 H8")), new HashSet<>(new RuleDiscardPolicy().choose(view)));
  }

  @Test
  void preservesLongSideAndSingletonGun() {
    var hand = cards("S2 S3 S8 SQ SK D2 D4 C3 C6 H2 H6 H10 HK");
    var view = new DiscardView(new Seat(0), new Bid(16, Trump.HEART), hand);
    var discarded = new RuleDiscardPolicy().choose(view);
    assertEquals(3, Set.copyOf(discarded).size());
    assertTrue(hand.containsAll(discarded));
    var kept = new HashSet<>(hand);
    kept.removeAll(discarded);
    assertTrue(kept.contains(Rules.gun(Trump.HEART)), "Keep the Joker-call option");
    assertTrue(kept.containsAll(cards("SQ SK")), "Keep the side-suit development cards");
    assertTrue(kept.stream().filter(c -> c instanceof StandardCard s && s.suit() == Suit.SPADE)
        .count() >= 4, "Do not cut the five-card side down to three");
  }

  private static List<Card> cards(String s) {
    return CardParser.parseList(s);
  }

  private static BidAssessment assess(String s, Trump trump) {
    return new BiddingHandEvaluator()
        .assess(BiddingHand.from(cards(s))).stream()
            .filter(a -> a.trump() == trump)
            .findFirst()
            .orElseThrow();
  }

  static Stream<Arguments> noTrumpFailures() {
    return Stream.of(
        Arguments.of("SA S3 S5 S7 S9 D5 D6 D8 C2 C5"),
        Arguments.of("SK SQ S10 S8 S6 S5 S4 S3 DA CA"),
        Arguments.of("SK SJ S7 S6 DA DK HA HK CA CK"),
        Arguments.of("D2 D4 D8 D9 DJ DQ DK CA CK C3"));
  }

  @ParameterizedTest
  @MethodSource("noTrumpFailures")
  @DisplayName("긴 숫자·사이드 AK·총만으로 노기루를 허용하지 않는다")
  void rejectsBrokenNoTrumpRoutes(String owned) {
    assertFalse(assess(owned, Trump.NO_TRUMP).canCompete());
  }

  @Test
  @DisplayName("긴 QJ 다리와 조커·별도 A는 곱노 운영 후보가 된다")
  void longJokerRoute() {
    var a = assess("D3 D6 D7 D8 D9 DJ DQ C6 CA JK", Trump.NO_TRUMP);
    assertTrue(a.canCompete());
    assertEquals(17, a.ceilingPoints());
  }

  @Test
  @DisplayName("주력 A 하나가 없으면 곱다리, 있으면 총과 연결한 풀노로 달라진다")
  void missingPrimaryAceChangesContract() {
    String original = "D2 D4 D8 D9 DJ DQ DK CA CK C3";
    assertEquals(17, assess(original, Trump.DIAMOND).ceilingPoints());
    var repaired = assess(original.replace("D2", "DA"), Trump.NO_TRUMP);
    assertTrue(repaired.canCompete());
    assertEquals(20, repaired.ceilingPoints());
  }

  @Test
  @DisplayName("여덟 삽과 다리 마이티는 엿삽 진입·풀삽 경쟁 한도를 갖는다")
  void eightSpadesAreNotAutomaticallyNoTrump() {
    var a = assess("SK SQ S10 S8 S6 S5 S4 S3 DA CA", Trump.SPADE);
    assertTrue(a.canCompete());
    assertEquals(16, a.openingPoints());
    assertEquals(20, a.ceilingPoints());
  }

  @Test
  @DisplayName("긴 삽에 총이 생기면 조커의 시점을 통제하는 풀노 후보가 된다")
  void gunChangesJokerTiming() {
    var a = assess("SK SQ S10 S8 S6 S5 S4 S3 CA C3", Trump.NO_TRUMP);
    assertTrue(a.canCompete());
    assertEquals(20, a.ceilingPoints());
  }

  @Test
  @DisplayName("강한 AK 사이드라도 삽 네 장의 노기루와 풀삽 한도는 구분한다")
  void strongHandStillNeedsTrump() {
    var a = assess("SK SJ S7 S6 DA DK HA HK CA CK", Trump.SPADE);
    assertEquals(16, a.openingPoints());
    assertEquals(20, a.ceilingPoints());
  }

  @Test
  @DisplayName("숫자들이 A 아래 있는 문양보다 K를 보호하는 부기루를 남긴다")
  void keepsProtectedSideKing() {
    var view =
        new DiscardView(
            new Seat(0), new Bid(16, Trump.HEART), cards("H2 H3 H4 H5 H6 H7 CA C2 C3 C4 DK D5 D8"));
    assertEquals(Set.copyOf(cards("C2 C3 C4")), Set.copyOf(new RuleDiscardPolicy().choose(view)));
  }

  @Test
  @DisplayName("16하트에서 막힌 클로버 KQ보다 선을 회수할 다이아 AK를 남긴다")
  void keepsDiamondRecoveryTopsOverBlockedClubHonors() {
    var view =
        new DiscardView(
            new Seat(0),
            new Bid(16, Trump.HEART),
            cards("H5 H7 H8 H10 HJ HQ DA DK C4 C6 CQ CK JK"));
    var discarded = new RuleDiscardPolicy().choose(view);
    assertEquals(3, Set.copyOf(discarded).size());
    assertTrue(discarded.containsAll(cards("CQ CK")));
    assertTrue(discarded.contains(CardParser.parse("C4")) || discarded.contains(CardParser.parse("C6")));
  }

  @Test
  @DisplayName("강한 다리 패의 물패를 묻되 빵을 남기고 잘못된 노기루로 바꾸지 않는다")
  void discardAndContractAgree() {
    var view =
        new DiscardView(
            new Seat(0),
            new Bid(17, Trump.DIAMOND),
            cards("D2 D4 D8 D9 DJ DQ DK H2 H4 C3 C8 CK CA"));
    var plan = new PreparationPlanner().choose(view);
    assertNotEquals(new Bid(20, Trump.NO_TRUMP), plan.contract(),
        "The gun does not also remove the outside diamond ace");
    assertEquals(Set.copyOf(cards("H2 H4 C8")), Set.copyOf(plan.discarded()));
    assertEquals(new CardFriend(CardParser.parse("SA")), plan.friend());
  }

  @Test
  @DisplayName("바닥 뒤 다리 길이와 클로버 회수 수단을 보존한다")
  void keepsTheDiamondRunAndRecoveryWhenComparingContractsAfterKitty() {
    var view = new DiscardView(new Seat(0), new Bid(16, Trump.DIAMOND),
        cards("D3 D6 D7 D8 D9 DJ DQ C6 CA JK H2 H4 S2"));
    var plan = new PreparationPlanner().choose(view);
    assertTrue(plan.contract().trump() == Trump.DIAMOND || plan.contract().trump() == Trump.NO_TRUMP,
        () -> "Choose an eligible denomination without discarding the primary diamond run: " + plan);
    assertTrue(ContractChangeRules.canChange(view.contract(), view.contract(), plan.contract(), GamePhase.DISCARD));
    assertTrue(Collections.disjoint(plan.discarded(), cards("D3 D6 D7 D8 D9 DJ DQ CA JK")));
  }
  @Test
  @DisplayName("변경 비용이 상한을 넘으면 바닥 뒤 문양을 억지로 바꾸지 않는다")
  void respectsRevisionCost() {
    var view =
        new FriendView(
            new Seat(0),
            new Bid(17, Trump.DIAMOND),
            cards("D3 D6 D7 D8 D9 DJ DQ C6 CA JK"),
            cards("H2 H4 S2"));
    assertEquals(view.contract(), new PreparationPlanner().finalContract(view, view.contract()));
  }

  @Test
  @DisplayName("삽 기루에서 자기 다리 마이티 아래 K를 잘못 묻지 않는다")
  void preservesKingBelowOwnedMighty() {
    var view =
        new DiscardView(
            new Seat(0), new Bid(17, Trump.SPADE), cards("SK SJ S7 S6 DA DK D8 HA HK H9 H8 CA CK"));
    var plan = new PreparationPlanner().choose(view);
    assertEquals(new Bid(17, Trump.SPADE), plan.contract());
    assertEquals(Set.copyOf(cards("D8 H9 H8")), Set.copyOf(plan.discarded()));
    assertEquals(new CardFriend(CardParser.parse("JK")), plan.friend());
  }

  @Test
  @DisplayName("다리 A를 보강해도 외부 조커콜 승리와 다리 반환이 불확실한 현재 선택을 기록한다")
  void finalFullNoTrumpRequiresControlOfBothSpecials() {
    var view =
        new DiscardView(
            new Seat(0),
            new Bid(17, Trump.DIAMOND),
            cards("DA D4 D8 D9 DJ DQ DK H2 H4 C3 C8 CK CA"));
    var plan = new PreparationPlanner().choose(view);
    assertNotEquals(new Bid(20, Trump.NO_TRUMP), plan.contract(),
        "The call is available, but neither its winner nor a diamond return is guaranteed");
  }

  @ParameterizedTest
  @ValueSource(strings = {"D", "H"})
  @DisplayName("주력 A 단절 판단은 다리뿐 아니라 하트에도 동일하게 적용한다")
  void primaryGapIsNotDiamondSpecific(String suit) {
    String original =
        String.join(
                " ",
                List.of("2", "4", "8", "9", "J", "Q", "K").stream().map(n -> suit + n).toList())
            + " CA CK C3";
    Trump trump = suit.equals("D") ? Trump.DIAMOND : Trump.HEART;
    assertFalse(assess(original, Trump.NO_TRUMP).canCompete());
    assertEquals(17, assess(original, trump).ceilingPoints());
    assertEquals(
        20, assess(original.replace(suit + "2", suit + "A"), Trump.NO_TRUMP).ceilingPoints());
  }

  @Test
  @DisplayName("풀노 직행 낙찰도 풀삽·풀노 공개 선언으로 반환 문양을 알려준다")
  void fullNoTrumpSignalsPrimarySuit() {
    var view =
        new FriendView(
            new Seat(0),
            new Bid(20, Trump.NO_TRUMP),
            cards("SK SQ S10 S8 S6 S5 S4 JK CA C3"),
            cards("D2 H2 H3"));
    var planner = new PreparationPlanner();
    var path = planner.declarations(view, view.contract(), List.of(view.contract()));
    assertEquals(List.of(new Bid(20, Trump.SPADE), view.contract()), path);
    assertTrue(
        planner
            .declarations(view, view.contract(), List.of(view.contract(), path.get(0), path.get(1)))
            .isEmpty());
  }

  @Test
  @DisplayName("AKQJ 여섯 삽과 마이티는 물패 세 장이어도 곱노 후보로 평가한다")
  void solidSpadesUseJokerFriendForWater() {
    var a = assess("S3 S6 SJ SQ SK SA DA H2 C2 D2", Trump.NO_TRUMP);
    assertTrue(a.canCompete());
    assertEquals(17, a.ceilingPoints());
    assertEquals(17, a.openingPoints());
  }

  @Test
  @DisplayName("마쪼의 AQ 문양은 K 프렌드로 연결할 수 있다")
  void flexibleSpecialsCanCompleteAceQueen() {
    var view =
        new FriendView(
            new Seat(0),
            new Bid(15, Trump.NO_TRUMP),
            cards("S6 SA DK H3 HQ HA C5 C6 C10 JK"),
            cards("D2 H2 H4"));
    assertEquals(new CardFriend(CardParser.parse("HK")), new RuleFriendPolicy().choose(view));
  }

  @Test
  @DisplayName("닷노 진입 후 실제 바닥 삽 보강이 생기면 합법 곱삽으로 재평가한다")
  void flexibleOpeningReevaluatesRealKitty() {
    var view =
        new DiscardView(
            new Seat(0),
            new Bid(15, Trump.NO_TRUMP),
            cards("S6 SA DK H3 HQ HA C5 C6 C10 JK S2 S3 S4"));
    var plan = new PreparationPlanner().choose(view);
    assertEquals(new Bid(17, Trump.SPADE), plan.contract());
    assertEquals(new CardFriend(CardParser.parse("DA")), plan.friend());
  }

  @Test
  @DisplayName("AKJ 다섯 다리·조커·전 문양 회수는 마이티 프렌드 풀노로 평가한다")
  void completeFiveCardRunWithFriendIsFullNoTrump() {
    String owned = "SK D4 D7 DJ DK DA HA CA CK JK";
    var a = assess(owned, Trump.NO_TRUMP);
    assertTrue(a.canCompete());
    assertEquals(20, a.openingPoints());
    assertEquals(20, a.ceilingPoints());
    assertFalse(assess(owned.replace("JK", "H2"), Trump.NO_TRUMP).canCompete());
    assertEquals(20, assess(owned.replace("HA", "H2"), Trump.NO_TRUMP).ceilingPoints());
    assertEquals(
        17, assess(owned.replace("HA", "H2").replace("CK", "H3"), Trump.NO_TRUMP).ceilingPoints());
  }

  @Test
  @DisplayName("아홉 장 주력과 마쪼는 K 고정 패턴에 없어도 풀노로 평가한다")
  void dominantNineCardsAreNotBlockedByMissingKingTemplate() {
    var a = assess("SA SQ SJ S10 S9 S8 S7 S6 S5 JK", Trump.NO_TRUMP);
    assertTrue(a.canCompete());
    assertEquals(20, a.ceilingPoints());
  }

  @Test
  void upgradedFullNoTrumpSignalsClubsForFirstTrickFriend() {
    var award = new Bid(15, Trump.NO_TRUMP);
    var view =
        new FriendView(
            new Seat(0), award, cards("SA H8 HK HA C2 C8 C9 CJ CA JK"), cards("S5 S8 S10"));
    assertEquals(
        List.of(new Bid(20, Trump.CLUB), new Bid(20, Trump.NO_TRUMP)),
        new PreparationPlanner().declarations(view, award, List.of(award)));
  }

  @Test
  void keepsHeartAceQueenJackWhenBuryingForClubs() {
    var hand = cards("S7 SA D2 H8 HJ HQ HA C2 C7 C8 C10 CQ CK");
    var view = new DiscardView(new Seat(0), new Bid(16, Trump.CLUB), hand);
    assertEquals(Set.copyOf(cards("S7 D2 H8")), Set.copyOf(new RuleDiscardPolicy().choose(view)));
  }

  @Test
  void comparesJokerFriendForLongDiamondsAndSoloForSelfControlledHand() {
    var award = new Bid(16, Trump.DIAMOND);
    var hand = cards("S6 S8 SA D3 D8 D9 D10 DJ DK DA");
    var buried = cards("C2 H2 H3");
    var planner = new PreparationPlanner();
    var finalBid = planner.finalContract(new FriendView(new Seat(0), award, hand, buried), award);
    assertEquals(new Bid(17, Trump.NO_TRUMP), finalBid);
    assertEquals(
        new CardFriend(Joker.INSTANCE),
        new RuleFriendPolicy().choose(new FriendView(new Seat(0), finalBid, hand, buried)));
    var solo =
        new FriendView(
            new Seat(0),
            new Bid(20, Trump.NO_TRUMP),
            cards("SA D3 D7 D8 D9 DJ DK DA HA JK"),
            buried);
    assertEquals(mighty.game.friend.SpecialFriend.NONE, new RuleFriendPolicy().choose(solo));
  }
}
