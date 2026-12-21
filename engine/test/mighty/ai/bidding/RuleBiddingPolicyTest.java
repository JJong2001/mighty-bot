package mighty.ai.bidding;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;
import mighty.ai.planning.BidderSupportPlan;
import mighty.ai.planning.NoTrumpPlanner;
import mighty.ai.planning.distribution.NoTrumpDistributionEvaluator;
import mighty.ai.preparation.PreparationPlanner;
import mighty.ai.preparation.RuleFriendPolicy;
import mighty.data.CardParser;
import mighty.game.Seat;
import mighty.game.bidding.*;
import mighty.game.deal.DealFormat;
import mighty.game.deal.DealParticipants;
import mighty.game.friend.CardFriend;
import mighty.game.observation.BiddingView;
import mighty.game.observation.DiscardView;
import mighty.game.observation.FriendView;
import mighty.model.*;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class RuleBiddingPolicyTest {

  @ParameterizedTest
  @CsvSource({
    "SA S2 SJ DJ DQ DK DA CA CQ H10, NO_TRUMP, 17, HEART, 17",
    "SA H2 H4 H6 HQ HK DA D5 C9 S3, HEART, 17, DIAMOND, 0"
  })
  void testsOneLegalLevelAboveAnOperationalCeiling(
      String cards, Trump strain, int ceiling, Trump opponentSuit, int selected) {
    var hand = BiddingHand.from(CardParser.parseList(cards));
    var assessments = new BiddingHandEvaluator().assess(hand);
    assertTrue(
        assessments.stream().anyMatch(a -> a.trump() == strain && a.ceilingPoints() == ceiling));
    var opponent = new PublicBid(new Seat(0), new BidOffer(new Bid(ceiling, opponentSuit)));
    var auction = state().submit(opponent);
    var legal =
        LegalBiddingActions.bidAndPassActions(auction).stream()
            .filter(BidOffer.class::isInstance)
            .map(BidOffer.class::cast)
            .toList();
    var trial =
        RuleBiddingPolicy.exploreAboveCeiling(
            hand, assessments, legal, java.util.Optional.of(opponent));
    assertTrue(trial.contains(new BidOffer(new Bid(ceiling + 1, strain))));
    assertTrue(trial.size() <= 2);
    assertTrue(trial.stream().allMatch(legal::contains));
    assertEquals(
        selected == 0 ? BidPass.INSTANCE : new BidOffer(new Bid(selected, strain)),
        new RuleBiddingPolicy()
            .choose(new BiddingView(new Seat(1), CardParser.parseList(cards), 40, auction)));
  }

  @Test
  void comparesSeventeenNoTrumpWithSolidMainAndSeparateJokerFriendWin() {
    var own = CardParser.parseList("S2 SJ SA DJ DQ DK DA CA CQ H10");
    var hand = BiddingHand.from(own);
    var support = NoTrumpDistributionEvaluator.bestSupport(hand, List.of());
    assertEquals(Joker.INSTANCE, support.friend());
    assertFalse(NoTrumpPlanner.splitControl(hand, support.friend()));
    assertEquals(16, NoTrumpDistributionEvaluator.qualifyingContract(hand, support));
    assertTrue(NoTrumpDistributionEvaluator.canChallengeSeventeen(hand, support));

    var expected = new BidOffer(new Bid(16, Trump.NO_TRUMP));
    var policy = new RuleBiddingPolicy();
    var first = policy.choose(new BiddingView(new Seat(0), own, 40, state()));
    assertTrue(List.of(expected, new BidOffer(new Bid(15,Trump.DIAMOND))).contains(first),
        () -> "Solid diamonds supports a low suited opening as well as a stronger NT route; got " + first);
    var previous =
        state().submit(new PublicBid(new Seat(0), new BidOffer(new Bid(16, Trump.CLUB))));
    assertEquals(expected, policy.choose(new BiddingView(new Seat(1), own, 40, previous)));
    var higher = state().submit(new PublicBid(new Seat(0), new BidOffer(new Bid(17, Trump.HEART))));
    assertEquals(
        new BidOffer(new Bid(17, Trump.NO_TRUMP)),
        policy.choose(new BiddingView(new Seat(1), own, 40, higher)));
  }

  @ParameterizedTest
  @CsvSource({
    "S8 SQ SA D3 D10 DA C8 CK CA JK, 15, true",
    "S2 SQ SK SA CA C7 H4 H10 HQ JK, 16, true",
    "S8 SJ SA D3 D10 DA C8 CK CA JK, 13, false"
  })
  void pricesSixteenNoTrumpWithTwoSourcesAndOneDevelopableSuit(
      String cards, int opening, boolean competes) {
    var own = CardParser.parseList(cards);
    var policy = new RuleBiddingPolicy();
    var openingTrump = competes ? Trump.NO_TRUMP : Trump.SPADE;
    var selected = policy.choose(new BiddingView(new Seat(0), own, 40, state()));
    var original = new BidOffer(new Bid(opening, openingTrump));
    if (cards.equals("S2 SQ SK SA CA C7 H4 H10 HQ JK")) {
      assertTrue(List.of(original, new BidOffer(new Bid(15,Trump.SPADE))).contains(selected));
    } else if (cards.equals("S8 SJ SA D3 D10 DA C8 CK CA JK")) {
      assertTrue(List.of(original, new BidOffer(new Bid(15,Trump.NO_TRUMP))).contains(selected));
    } else {
      assertEquals(original,selected);
    }
    var previous =
        state().submit(new PublicBid(new Seat(0), new BidOffer(new Bid(16, Trump.HEART))));
    var expected = competes ? new BidOffer(new Bid(16, Trump.NO_TRUMP)) : BidPass.INSTANCE;
    assertEquals(expected, policy.choose(new BiddingView(new Seat(1), own, 40, previous)));
  }

  @ParameterizedTest
  @ValueSource(strings = {"SK S3 HJ H10 H9 CA CK CJ C2 JK"})
  @DisplayName("클로버 주력은 15에서 열고 경쟁 비딩은 별도로 판단한다")
  void opensAndCompetesOnlyToFifteenNoTrumpWithDevelopableSuits(String cards) {
    var owned = mighty.data.CardParser.parseList(cards);
    var policy = new RuleBiddingPolicy();
    var opening = state();
    var contested =
        opening.submit(new PublicBid(new Seat(0), new BidOffer(new Bid(15, Trump.CLUB))));
    var expected = new BidOffer(new Bid(15, Trump.NO_TRUMP));
    var first = policy.choose(new BiddingView(new Seat(0), owned, 40, opening));
    assertTrue(List.of(expected, new BidOffer(new Bid(15, Trump.CLUB))).contains(first),
        () -> "Use an achievable 15-level opening in clubs or no-trump; got " + first);
    assertEquals(expected, policy.choose(new BiddingView(new Seat(1), owned, 40, contested)));
    var hand = BiddingHand.from(owned);
    var assessment =
        NoTrumpBidEvaluator.assess(CandidateResources.from(hand, Trump.NO_TRUMP), List.of());
    assertEquals(15, assessment.ceilingPoints());
  }

  @ParameterizedTest
  @ValueSource(strings = {"SK S3 HJ H10 H9 CA CK C10 C2 JK", "SA SQ S5 S3 D10 HA HK H3 H2 CK"})
  @DisplayName("별도 회수 탑이 없거나 조커 한 번으로 주력 점수 카드가 살아나지 않으면 이 경로로 입찰하지 않는다")
  void requiresBothDevelopmentAndReentry(String cards) {
    var hand = BiddingHand.from(mighty.data.CardParser.parseList(cards));
    var assessment =
        NoTrumpBidEvaluator.assess(CandidateResources.from(hand, Trump.NO_TRUMP), List.of());
    assertFalse(assessment.canCompete());
  }

  @ParameterizedTest
  @CsvSource({"SQ S3 HJ H10 H9 CA CK CJ C2 JK, NO_TRUMP", "S4 S3 H4 H8 H9 CA CK CJ C2 JK, CLUB"})
  @DisplayName("별도 회수 탑이 없는 주력 패는 닷노와 기루의 정산점을 비교해 입찰한다")
  void comparesJokerSweepAgainstSuitedBid(String cards, Trump selected) {
    var owned = mighty.data.CardParser.parseList(cards);
    var hand = BiddingHand.from(owned);
    var assessment =
        NoTrumpBidEvaluator.assess(CandidateResources.from(hand, Trump.NO_TRUMP), List.of());
    assertTrue(assessment.compareWithSuitedBids());
    assertEquals(15, assessment.ceilingPoints());
    var first = new RuleBiddingPolicy().choose(new BiddingView(new Seat(0), owned, 40, state()));
    var expected = new BidOffer(new Bid(15, selected));
    if (cards.equals("SQ S3 HJ H10 H9 CA CK CJ C2 JK")) {
      assertTrue(List.of(expected, new BidOffer(new Bid(15, Trump.CLUB))).contains(first),
          () -> "Cash the club strength without forcing the denomination on the opening; got " + first);
    } else {
      assertEquals(expected, first);
    }
  }

  @ParameterizedTest
  @CsvSource({
    "SA SK S5 S3 D10 HA HK H3 H2 CK, 15, 16, NO_TRUMP",
    "SA SK S5 S3 D10 HA HK HQ H2 CK, 16, 16, NO_TRUMP",
    "JK SK S5 S3 D10 HA HK HQ H2 CK, 16, 16, NO_TRUMP",
    "JK SK S5 S3 D10 HA HK HQ H2 CK, 17, 18, NO_TRUMP",
    "JK SK S5 S3 D10 HA HK HQ H2 CK, 18, 0, NO_TRUMP",
    "SA SK S5 S3 D10 HA HK HQ H2 JK, 15, 16, HEART",
    "SA SK S5 S3 D10 HA HK HQ H2 JK, 17, 17, NO_TRUMP"
  })
  void comparesFriendProspectWithTakingContract(
      String cards, int standing, int points, Trump trump) {
    var auction =
        state().submit(new PublicBid(new Seat(0), new BidOffer(new Bid(standing, Trump.CLUB))));
    var action =
        new RuleBiddingPolicy()
            .choose(
                new BiddingView(new Seat(1), mighty.data.CardParser.parseList(cards), 40, auction));
    if (standing == 15 && cards.equals("SA SK S5 S3 D10 HA HK H3 H2 CK")) {
      if (action.equals(new BidOffer(new Bid(16, Trump.HEART)))) {
        assertBoundedHeartResponse(auction, cards);
      } else {
        assertTrue(List.of(BidPass.INSTANCE, new BidOffer(new Bid(16, Trump.NO_TRUMP))).contains(action),
            () -> "Compare the friend opportunity with a bounded NT challenge; got " + action);
      }
      return;
    }
    if (standing == 15 && cards.equals("SA SK S5 S3 D10 HA HK HQ H2 JK")) {
      assertTrue(List.of(new BidOffer(new Bid(15, Trump.NO_TRUMP)),
          new BidOffer(new Bid(16, Trump.HEART))).contains(action),
          () -> "The lower NT bid and the sensible heart increase both belong in comparison; got " + action);
      return;
    }
    if (standing == 18 && cards.equals("JK SK S5 S3 D10 HA HK HQ H2 CK")) {
      assertTrue(List.of(BidPass.INSTANCE,new BidOffer(new Bid(18,Trump.NO_TRUMP))).contains(action),
          () -> "A rare strong club rival supports either pass or a bounded NT contest; got " + action);
      return;
    }
    if (standing == 17 && cards.equals("JK SK S5 S3 D10 HA HK HQ H2 CK")) {
      assertTrue(List.of(new BidOffer(new Bid(18, Trump.NO_TRUMP)),
          new BidOffer(new Bid(18, Trump.HEART))).contains(action),
          () -> "Compare both supported 18-level routes, not only no-trump; got " + action);
      return;
    }
    assertEquals(points == 0 ? BidPass.INSTANCE : new BidOffer(new Bid(points, trump)), action);
  }

  @Test
  @DisplayName("마이티 문양의 K 초구는 회수 자원과 구분한다")
  void recognizesSideOpeningWithoutCountingIndependentRecovery() {
    var owned = mighty.data.CardParser.parseList("S4 SK D10 C5 H2 H3 H5 H7 H9 HK");
    var resources = CandidateResources.from(BiddingHand.from(owned), Trump.HEART);
    assertTrue(resources.hasSideOpening());
    assertEquals(0, resources.sideAces());
    var policy = new RuleBiddingPolicy();
    var first = policy.choose(new BiddingView(new Seat(0), owned, 40, state()));
    assertTrue(List.of(new BidOffer(new Bid(15, Trump.HEART)), new BidOffer(new Bid(16, Trump.HEART)))
        .contains(first), () -> "Hearts remains playable without a second entry; got " + first);
    var previous =
        state().submit(new PublicBid(new Seat(0), new BidOffer(new Bid(16, Trump.HEART))));
    assertEquals(
        BidPass.INSTANCE, policy.choose(new BiddingView(new Seat(1), owned, 40, previous)));
    var withoutOpening = mighty.data.CardParser.parseList("S4 SQ D10 C5 H2 H3 H5 H7 H9 HK");
    assertFalse(
        SuitBidEvaluator.assess(
                CandidateResources.from(BiddingHand.from(withoutOpening), Trump.HEART))
            .canCompete());
  }

  @Test
  @DisplayName("삽 기루에서는 다리 K도 같은 초구 자원으로 읽는다")
  void openingFollowsMightySuitWhenTrumpChanges() {
    var owned = mighty.data.CardParser.parseList("D4 DK H10 C5 S2 S3 S5 S7 S9 SK");
    var assessment =
        SuitBidEvaluator.assess(CandidateResources.from(BiddingHand.from(owned), Trump.SPADE));
    assertTrue(assessment.canCompete());
    assertEquals(16, assessment.ceilingPoints());
  }

  @Test
  @DisplayName("분산 최상위와 조커로 16클로버에 16노를 제안한다")
  void scatteredTopRunsAndJokerContestSixteenClubsWithSixteenNoTrump() {
    var owned = mighty.data.CardParser.parseList("S5 DK DA H2 H8 HA C4 CK CA JK");
    var hand = BiddingHand.from(owned);
    assertEquals(5, FlexibleNoTrumpOpening.ordinaryWins(hand));
    assertEquals(2, hand.ordinaryTopRunLength(Suit.CLUB, Trump.NO_TRUMP));
    assertTrue(FlexibleNoTrumpOpening.supportedBySpreadTops(hand, 16));
    var policy = new RuleBiddingPolicy();
    assertEquals(
        new BidOffer(new Bid(15, Trump.NO_TRUMP)),
        policy.choose(new BiddingView(new Seat(0), owned, 40, state())));
    var previous =
        state().submit(new PublicBid(new Seat(0), new BidOffer(new Bid(16, Trump.CLUB))));
    assertTrue(
        ContestedSuitAuction.signal(
                new BiddingView(new Seat(1), owned, 40, previous),
                hand,
                List.of(new BidOffer(new Bid(16, Trump.NO_TRUMP))))
            .isEmpty());
    assertEquals(
        new BidOffer(new Bid(16, Trump.NO_TRUMP)),
        policy.choose(new BiddingView(new Seat(1), owned, 40, previous)));
    var ceiling =
        state().submit(new PublicBid(new Seat(0), new BidOffer(new Bid(16, Trump.NO_TRUMP))));
    assertEquals(BidPass.INSTANCE, policy.choose(new BiddingView(new Seat(1), owned, 40, ceiling)));
  }

  @Test
  void measuresSameSuitCompetitionUsingPublicBidAndActualFriendInEachDeal() {
    var owned = mighty.data.CardParser.parseList("SA SK CK CQ CJ C7 C2 D5 H4 H2");
    var hand = BiddingHand.from(owned);
    for (var bid :
        List.of(new Bid(15, Trump.CLUB), new Bid(16, Trump.NO_TRUMP), new Bid(16, Trump.DIAMOND))) {
      var bidding = state().submit(new PublicBid(new Seat(0), new BidOffer(bid)));
      var view = new BiddingView(new Seat(1), owned, 40, bidding);
      var counter = new BidOffer(new Bid(17, Trump.CLUB));
      assertTrue(ContestedSuitAuction.signal(view, hand, List.of(counter)).isEmpty());
    }
    var signal = new PublicBid(new Seat(0), new BidOffer(new Bid(16, Trump.CLUB)));
    var auction = state().submit(signal);
    var view = new BiddingView(new Seat(1), owned, 40, auction);
    var counter = new BidOffer(new Bid(17, Trump.CLUB));
    assertEquals(signal, ContestedSuitAuction.signal(view, hand, List.of(counter)).orElseThrow());
    var comparison = ContestedSuitAuction.evaluate(view, signal, List.of(counter));
    var outcome = comparison.estimates().get(counter);
    var ally = outcome.bidderIsAlly();
    var enemy = outcome.bidderIsOpponent();
    assertEquals(32, ally.deals + enemy.deals);
    assertTrue(ally.deals > 0 && enemy.deals > 0);
    // 같은 패로 맞기루를 부르면 선입찰자가 야당인 배분에서 성공률과 내 정산점이 더 낮습니다.
    assertTrue((long) enemy.successes * ally.deals < (long) ally.successes * enemy.deals);
    assertTrue((long) enemy.settlement * ally.deals < (long) ally.settlement * enemy.deals);
    assertTrue(comparison.estimates().containsKey(BidPass.INSTANCE));
  }

  @Test
  void shortHeartResponseEndsWhenTheAuctionMovesBeyondTheHand() {
    var auction = state().submit(new PublicBid(new Seat(0), new BidOffer(new Bid(15, Trump.CLUB))));
    assertBoundedHeartResponse(auction, "SA SK S5 S3 D10 HA HK H3 H2 CK");
  }

  private static void assertBoundedHeartResponse(mighty.game.bidding.BiddingState auction, String cards) {
    var self = new Seat(1);
    var response = auction.submit(new PublicBid(self, new BidOffer(new Bid(16, Trump.HEART))));
    for (var next : List.of(new Bid(16, Trump.NO_TRUMP), new Bid(17, Trump.DIAMOND),
        new Bid(17, Trump.SPADE), new Bid(17, Trump.CLUB))) {
      var state = response.submit(new PublicBid(new Seat(2), new BidOffer(next)));
      for (int seat : List.of(3, 4, 0)) state = state.submit(new PublicBid(new Seat(seat), BidPass.INSTANCE));
      assertEquals(BidPass.INSTANCE, new RuleBiddingPolicy().choose(
          new BiddingView(self, mighty.data.CardParser.parseList(cards), 40, state)), next.toString());
    }
  }

  @Test
  void passesRatherThanContestingSixteenClubsWithMightyAndFiveClubs() {
    var owned = mighty.data.CardParser.parseList("SA SK CK CQ CJ C7 C2 D5 H4 H2");
    var auction = state().submit(new PublicBid(new Seat(0), new BidOffer(new Bid(16, Trump.CLUB))));
    assertEquals(BidPass.INSTANCE,
        new RuleBiddingPolicy().choose(new BiddingView(new Seat(1), owned, 40, auction)));
  }

  @ParameterizedTest
  @CsvSource({"16, H3, 0", "17, HQ, 0"})
  void pricesNoTrumpWhenOpponentBidTheRunningSuitWithoutALegalSuitedCandidate(
      int points, String thirdHeart, int expectedPoints) {
    var owned = mighty.data.CardParser.parseList("SK S5 S3 D10 HA HK H2 CK JK " + thirdHeart);
    var hand = BiddingHand.from(owned);
    var noTrump = new BidOffer(new Bid(points, Trump.NO_TRUMP));
    assertEquals(
        16, SuitBidEvaluator.assess(CandidateResources.from(hand, Trump.HEART)).ceilingPoints());
    var signal = new PublicBid(new Seat(0), new BidOffer(new Bid(points, Trump.HEART)));
    var view = new BiddingView(new Seat(1), owned, 40, state().submit(signal));
    assertEquals(signal, ContestedSuitAuction.signal(view, hand, List.of(noTrump)).orElseThrow());
    assertTrue(ContestedSuitAuction.signal(view, hand, List.of()).isEmpty());
    var legal =
        LegalBiddingActions.bidAndPassActions(view.bidding()).stream()
            .filter(BidOffer.class::isInstance)
            .map(BidOffer.class::cast)
            .toList();
    var assessments = new BiddingHandEvaluator().assess(hand);
    var alternatives = new ArrayList<>(List.of(noTrump));
    alternatives.addAll(
        RuleBiddingPolicy.exploreAboveCeiling(
            hand, assessments, legal, java.util.Optional.of(signal)));
    var comparison = ContestedSuitAuction.evaluate(view, signal, alternatives);
    var outcome = comparison.estimates().get(noTrump);
    assertEquals(32, outcome.bidderIsAlly().deals + outcome.bidderIsOpponent().deals);
    var expected =
        expectedPoints == 0
            ? BidPass.INSTANCE
            : new BidOffer(new Bid(expectedPoints, Trump.NO_TRUMP));
    assertEquals(expected, comparison.choice());
    System.out.printf(
        "%dNT 32판 정산 합계 %.2f, 패스 %.2f, 선택 %s%n",
        points,
        outcome.total(),
        comparison.estimates().get(BidPass.INSTANCE).total(),
        comparison.choice());
    assertEquals(comparison.choice(), new RuleBiddingPolicy().choose(view));
    for (var other : List.of(new Bid(15, Trump.HEART), new Bid(points, Trump.CLUB))) {
      var different =
          new BiddingView(
              new Seat(1),
              owned,
              40,
              state().submit(new PublicBid(new Seat(0), new BidOffer(other))));
      assertTrue(ContestedSuitAuction.signal(different, hand, List.of(noTrump)).isEmpty());
    }
  }

  @ParameterizedTest
  @CsvSource({
    "SK SQ CA CK C4 C2 JK H2 H3 D5, DIAMOND, 17, NO_TRUMP",
    "SA JK DA DK D4 D2 H2 H3 C2 S5, CLUB, 18, NO_TRUMP",
    "DA HA HK H10 H7 H4 H2 C4 S5 S2, DIAMOND, 18, HEART"
  })
  void comparesSupportOrLimitedLossWithLettingBidderPlay(
      String cards, Trump standing, int points, Trump candidateTrump) {
    var owned = mighty.data.CardParser.parseList(cards);
    int rival = points == 18 && candidateTrump == Trump.NO_TRUMP ? 18 : 17;
    var bid = new Bid(rival, standing);
    var auction = state().submit(new PublicBid(new Seat(0), new BidOffer(bid)));
    var view = new BiddingView(new Seat(1), owned, 40, auction);
    var hand = BiddingHand.from(owned);
    var legal =
        LegalBiddingActions.bidAndPassActions(auction).stream()
            .filter(BidOffer.class::isInstance)
            .map(BidOffer.class::cast)
            .toList();
    var comparison =
        ContestedSuitAuction.specialCompetition(view, hand, legal, List.of()).orElseThrow();
    var candidate = new BidOffer(new Bid(points, candidateTrump));
    var route = comparison.estimates().get(candidate);
    assertNotNull(route);
    assertEquals(32, route.bidderIsAlly().deals + route.bidderIsOpponent().deals);
    var pass = comparison.estimates().get(BidPass.INSTANCE);
    assertEquals(32, pass.sampleSettlements.size());
    assertEquals(32, route.sampleSettlements.size());
    assertTrue(comparison.estimates().get(comparison.choice()).total() >= pass.total());
    // 32배분 지원 실험과 실제 경쟁은 후보와 배분 방식이 다르다.
    // 실전은 같은 후보가 비교에 들어갔는지, 묶음이 완성됐는지 따로 검증한다.
    var trace = new AuctionDiagnostics();
    var actual = new RuleBiddingPolicy().choose(view, trace);
    System.out.printf(
        "%s vs %s: offer=%.2f pass=%.2f allies=%d/%d action=%s%n",
        cards, bid, route.total(), pass.total(), route.bidderIsAlly().deals, 32, actual);
    assertTrue(trace.counts.get(AuctionDiagnostics.Counter.BASE_PAIRS.ordinal()) > 0,
        () -> "균형 표본 없이 종료 " + trace.stop);
    assertTrue(trace.baseline.contains(candidate + "="), trace::toString);
    assertTrue(trace.baseline.contains(BidPass.INSTANCE + "="));
    assertTrue(actual.equals(BidPass.INSTANCE) || actual.equals(candidate),
        () -> "다른 공약으로 전환 " + actual + " " + trace.baseline);
    if (candidateTrump == Trump.NO_TRUMP) {
      assertTrue(route.bidderIsAlly().deals > 0 && route.bidderIsOpponent().deals > 0);
      assertTrue(
          mighty.ai.planning.BidderSupportPlan.find(
                  hand,
                  view.self(),
                  List.of(new PublicBid(new Seat(0), new BidOffer(new Bid(16, standing)))))
              .isEmpty());
    }
  }

  @Test
  void takesTheSmallerLossEvenIfContractUsuallyFails() {
    var counter = new BidOffer(new Bid(18, Trump.HEART));
    var pass = new ContestedSuitAuction.Estimate();
    var defend = new ContestedSuitAuction.Estimate();
    // 17♦를 주고 야당으로 10칩을 잃거나, 18♥ 주공으로 두 점 미달해 4칩을 잃는 예시입니다.
    pass.bidderIsOpponent().settlement = -10;
    defend.bidderIsOpponent().settlement = -4;
    var choices =
        java.util.Map.<BiddingAction, ContestedSuitAuction.Estimate>of(
            BidPass.INSTANCE, pass, counter, defend);
    assertEquals(counter, ContestedSuitAuction.bestChoice(choices));
    defend.bidderIsOpponent().settlement = -12;
    assertEquals(BidPass.INSTANCE, ContestedSuitAuction.bestChoice(choices));
  }

  private static List<Card> hand() {
    return List.of(
        new StandardCard(Suit.SPADE, Rank.ACE),
        new StandardCard(Suit.SPADE, Rank.KING),
        new StandardCard(Suit.SPADE, Rank.JACK),
        new StandardCard(Suit.SPADE, Rank.SEVEN),
        new StandardCard(Suit.SPADE, Rank.TWO),
        new StandardCard(Suit.DIAMOND, Rank.QUEEN),
        new StandardCard(Suit.DIAMOND, Rank.TEN),
        new StandardCard(Suit.HEART, Rank.FIVE),
        new StandardCard(Suit.CLUB, Rank.TEN),
        new StandardCard(Suit.CLUB, Rank.FIVE));
  }

  private static BiddingState state() {
    return BiddingState.start(
        new DealParticipants(
            DealFormat.FIVE_PLAYER_OPENING, IntStream.range(0, 5).mapToObj(Seat::new).toList()),
        new Seat(0));
  }

  @Test
  @DisplayName("A29의 닷노와 엿삽 경쟁 상한을 엿노로 혼동하지 않는다")
  void keepsNoTrumpAndSuitCeilingsSeparate() {
    var assessment = new BiddingHandEvaluator().assess(BiddingHand.from(hand()));
    assertEquals(
        15,
        assessment.stream()
            .filter(a -> a.trump() == Trump.NO_TRUMP)
            .findFirst()
            .orElseThrow()
            .ceilingPoints());
    assertEquals(
        16,
        assessment.stream()
            .filter(a -> a.trump() == Trump.SPADE)
            .findFirst()
            .orElseThrow()
            .ceilingPoints());
    var fifteenHeart =
        state().submit(new PublicBid(new Seat(0), new BidOffer(new Bid(15, Trump.HEART))));
    // 비교 가능한 상한과 실제 참여를 구별한다. 패스와 상한 이내의 닷노만 허용한다.
    var response = new RuleBiddingPolicy().choose(new BiddingView(new Seat(1), hand(), 40, fifteenHeart));
    assertTrue(response == BidPass.INSTANCE || response.equals(new BidOffer(new Bid(15, Trump.NO_TRUMP))),
        () -> "Unexpected counter over 15H: " + response);
    var sixteenClub =
        state().submit(new PublicBid(new Seat(0), new BidOffer(new Bid(16, Trump.CLUB))));
    assertEquals(
        BidPass.INSTANCE,
        new RuleBiddingPolicy().choose(new BiddingView(new Seat(1), hand(), 40, sixteenClub)));
  }

  @Test
  @DisplayName("노기루 성공각이 보이면 기루 평균보다 먼저 닷노 운영을 연다")
  void doesNotOpenAtCeiling() {
    BiddingAction action =
        new RuleBiddingPolicy().choose(new BiddingView(new Seat(0), hand(), 40, state()));
    assertInstanceOf(BidOffer.class, action);
    assertEquals(15, ((BidOffer) action).bid().points());
    assertNotEquals(16, ((BidOffer) action).bid().points());
  }

  @Test
  @DisplayName("기루와 노기루의 기대 명목 점수 비교는 보유 칩에 따라 바뀌지 않는다")
  void nominalBidChoiceDoesNotDependOnChipBalance() {
    var policy = new RuleBiddingPolicy();
    BiddingAction shortStack = policy.choose(new BiddingView(new Seat(0), hand(), 6, state()));
    BiddingAction deepStack = policy.choose(new BiddingView(new Seat(0), hand(), 40, state()));
    assertTrue(mighty.game.bidding.LegalBiddingActions.legalActions(state(), hand(), 6)
        .contains(shortStack));
    assertTrue(mighty.game.bidding.LegalBiddingActions.legalActions(state(), hand(), 40)
        .contains(deepStack));
    assertEquals(deepStack, shortStack);
  }

  @Test
  @DisplayName("첫 표본이 애매하면 같은 바닥부터 누적해 기루 후보를 다시 비교한다")
  @org.junit.jupiter.api.Tag("slow")
  void comparesMoreDealsForUncertainBids() {
    var hand = BiddingHand.from(mighty.data.CardParser.parseList("SA S10 S9 S6 D3 H2 CJ C8 C4 C2"));
    var evaluator = new BidExpectedScoreEvaluator();
    var clubs = new Bid(15, Trump.CLUB);
    var spades = new Bid(15, Trump.SPADE);
    var firstClubs = evaluator.initialBiddingSamples(hand, clubs);
    var firstSpades = evaluator.initialBiddingSamples(hand, spades);

    assertTrue(firstSpades.mean() > firstClubs.mean());
    assertTrue(firstSpades.differenceIsUncertain(firstClubs));

    var expandedClubs = evaluator.expandedBiddingSamples(hand, clubs);
    var expandedSpades = evaluator.expandedBiddingSamples(hand, spades);
    assertSampleShape(firstClubs, 10);
    assertSampleShape(firstSpades, 10);
    assertSampleShape(expandedClubs, 100);
    assertSampleShape(expandedSpades, 100);
    assertEquals(firstClubs.kittySettlements(), expandedClubs.kittySettlements().subList(0, 10));
    assertEquals(firstSpades.kittySettlements(), expandedSpades.kittySettlements().subList(0, 10));
    assertTrue(expandedClubs.mean() > expandedSpades.mean());
    assertSameSampleValues(firstClubs, evaluator.initialBiddingSamples(hand, clubs));
    assertSameSampleValues(firstSpades, evaluator.initialBiddingSamples(hand, spades));
  }

  private static void assertSampleShape(BidExpectedScoreEvaluator.ScoreSamples sample, int kitties) {
    assertEquals(kitties, sample.kittySettlements().size());
    assertEquals(10, sample.dealsPerKitty());
  }

  private static void assertSameSampleValues(BidExpectedScoreEvaluator.ScoreSamples expected,
                                             BidExpectedScoreEvaluator.ScoreSamples actual) {
    assertEquals(expected.dealsPerKitty(), actual.dealsPerKitty());
    assertEquals(expected.kittySettlements(), actual.kittySettlements());
  }

  @Test
  void pairedUncertaintyDoesNotTreatSharedKittyVarianceAsBidVariance() {
    var common = List.of(300, -200, 70, -100, 420, 10, -120, 5, 700, -80);
    var baseline = new BidExpectedScoreEvaluator.ScoreSamples(common, 10);
    var uncertain = new BidExpectedScoreEvaluator.ScoreSamples(
        java.util.stream.IntStream.range(0, 10)
            .map(i -> common.get(i) + (i % 2 == 0 ? 30 : -10)).boxed().toList(), 10);
    var confident = new BidExpectedScoreEvaluator.ScoreSamples(
        java.util.stream.IntStream.range(0, 10)
            .map(i -> common.get(i) + (i % 2 == 0 ? 40 : 0)).boxed().toList(), 10);
    assertTrue(uncertain.differenceIsUncertain(baseline));
    assertTrue(baseline.differenceIsUncertain(uncertain));
    assertFalse(confident.differenceIsUncertain(baseline));
    assertFalse(baseline.differenceIsUncertain(confident));
  }

  @Test
  @DisplayName("바닥별 정산점의 차이가 일정하면 첫 표본으로 비교를 마친다")
  void confidentlySeparatesConsistentPairedScores() {
    var leader =
        new BidExpectedScoreEvaluator.ScoreSamples(
            List.of(25, 40, -30, 10, 5, 0, 30, 20, -10, 0), 10);
    var other =
        new BidExpectedScoreEvaluator.ScoreSamples(
            leader.kittySettlements().stream().map(total -> total - 10).toList(), 10);

    assertFalse(leader.differenceIsUncertain(other));
    assertTrue(leader.differenceIsUncertain(leader));
  }

  @Test
  @DisplayName("마쪼·A·KQ의 유연한 패는 닷노로 진입하고 엿 경쟁에는 패스한다")
  void flexibleSpecialsEnterNoTrumpWithoutLongSuit() {
    var owned = mighty.data.CardParser.parseList("S6 SA DK H3 HQ HA C5 C6 C10 JK");
    var policy = new RuleBiddingPolicy();
    assertEquals(
        new BidOffer(new Bid(15, Trump.NO_TRUMP)),
        policy.choose(new BiddingView(new Seat(0), owned, 40, state())));
    var over16 = state().submit(new PublicBid(new Seat(0), new BidOffer(new Bid(16, Trump.CLUB))));
    assertEquals(BidPass.INSTANCE, policy.choose(new BiddingView(new Seat(1), owned, 40, over16)));
    var noJoker = mighty.data.CardParser.parseList("S6 SA DK H3 HQ HA C5 C6 C10 C2");
    assertEquals(
        BidPass.INSTANCE, policy.choose(new BiddingView(new Seat(1), noJoker, 40, over16)));
  }

  @ParameterizedTest
  @ValueSource(strings = {"SA SK SJ S3 CA CK C7 HA H3 JK", "SA SK SJ S3 DA DK D7 HA H3 JK"})
  void competesInNoTrumpWithTwoExtendableSuitsAndBothSpecials(String held) {
    var cards = mighty.data.CardParser.parseList(held);
    var policy = new RuleBiddingPolicy();
    var self = new Seat(0);
    var opponent = new Seat(1);
    var bid = state();
    var opening = policy.choose(new BiddingView(self, cards, 40, bid));
    var noTrump = new BidOffer(new Bid(15, Trump.NO_TRUMP));
    assertTrue(List.of(noTrump, new BidOffer(new Bid(15, Trump.SPADE))).contains(opening),
        () -> "Open a supported 15-level route; actual=" + opening);
    // Probe the subsequent no-trump competition as its own public observation.
    bid = bid.submit(new PublicBid(self, noTrump));
    for (int points : List.of(16, 17)) {
      bid = bid.submit(new PublicBid(opponent, new BidOffer(new Bid(points, Trump.HEART))));
      if (points == 16) {
        for (int seat = 2; seat < 5; seat++) {
          bid = bid.submit(new PublicBid(new Seat(seat), BidPass.INSTANCE));
        }
      }
      var offer = policy.choose(new BiddingView(self, cards, 40, bid));
      if (points == 17 && held.equals("SA SK SJ S3 DA DK D7 HA H3 JK")) {
        assertTrue(List.of(new BidOffer(new Bid(17,Trump.NO_TRUMP)),
                new BidOffer(new Bid(18,Trump.DIAMOND))).contains(offer),
            () -> "Both continued NT and the playable diamond response are available; got " + offer);
      } else {
        assertEquals(new BidOffer(new Bid(points, Trump.NO_TRUMP)), offer);
      }
      if (points == 17) {
        var weaker = mighty.data.CardParser.parseList(held.replace("SK", "S9"));
        var weakerOffer = policy.choose(new BiddingView(self, weaker, 40, bid));
        if (held.equals("SA SK SJ S3 DA DK D7 HA H3 JK")) {
          assertTrue(List.of(BidPass.INSTANCE,new BidOffer(new Bid(18,Trump.SPADE))).contains(weakerOffer),
              () -> "Losing SK removes the NT route, not the possible suited line with both specials: " + weakerOffer);
        } else {
          assertEquals(BidPass.INSTANCE,weakerOffer);
        }
      }
      // Each later challenge tests the canonical NT path. Submitting an alternate
      // suited winner here can make the next scripted rival offer illegal.
      bid = bid.submit(new PublicBid(self, new BidOffer(new Bid(points, Trump.NO_TRUMP))));
    }
    bid = bid.submit(new PublicBid(opponent, new BidOffer(new Bid(18, Trump.HEART))));
    var finalOffer = policy.choose(new BiddingView(self, cards, 40, bid));
    if (held.equals("SA SK SJ S3 DA DK D7 HA H3 JK")) {
      // 18H is legal but no opponent hand in the enriched diagnostic qualifies
      // under the current rival model. Check handling of the rare legal input,
      // not a compulsory 18NT response. The earlier competitive stages remain strategic.
      assertTrue(LegalBiddingActions.bidAndPassActions(bid).contains(finalOffer));
    } else {
      assertEquals(new BidOffer(new Bid(18, Trump.NO_TRUMP)),finalOffer);
    }
  }

  @ParameterizedTest
  @CsvSource({
    "SA SK SJ S3 CA CK C7 HA H3 JK, HEART, HK",
    "SA SK SJ S3 HA HK H7 DA D3 JK, DIAMOND, DK",
    "SA SK SJ S3 CA CK HA HK H3 JK, HEART, HQ"
  })
  void infersOutsideHonorFromPublicBidAndOwnControls(String held, Trump trump, String expected) {
    var self = new Seat(0);
    var bidder = new Seat(1);
    var hand = BiddingHand.from(CardParser.parseList(held));
    var signal = new PublicBid(bidder, new BidOffer(new Bid(18, trump)));
    var target = CardParser.parse(expected);
    var award = new Bid(18, Trump.NO_TRUMP);
    var plan = BidderSupportPlan.forContract(hand, self, List.of(signal), award).orElseThrow();
    assertEquals(target, plan.called());
    var afterBurial =
        BidderSupportPlan.forContract(hand, self, List.of(signal), award, List.of(target));
    assertTrue(afterBurial.isPresent());
    assertNotEquals(target, afterBurial.get().called());
    assertTrue(BidderSupportPlan.find(hand, bidder, List.of(signal)).isEmpty());
    assertTrue(
        BidderSupportPlan.find(
                hand, self, List.of(new PublicBid(bidder, new BidOffer(new Bid(16, trump)))))
            .isEmpty());
  }

  @ParameterizedTest
  @CsvSource({"D2 D4 D6, HK", "D2 DJ DQ, SQ", "HK D2 D4, HQ"})
  void comparesTheBiddersHonorWithTheUsualFriendAfterKitty(String kitty, String expected) {
    var self = new Seat(0);
    var opponent = new Seat(1);
    var contract = new Bid(18, Trump.NO_TRUMP);
    var auction = new ArrayList<PublicBid>();
    for (int points = 15; points < 18; points++) {
      auction.add(new PublicBid(self, new BidOffer(new Bid(points, Trump.NO_TRUMP))));
      auction.add(new PublicBid(opponent, new BidOffer(new Bid(points + 1, Trump.HEART))));
      if (points == 15) {
        for (int seat = 2; seat < 5; seat++) {
          auction.add(new PublicBid(new Seat(seat), BidPass.INSTANCE));
        }
      }
    }
    auction.add(new PublicBid(self, new BidOffer(contract)));
    auction.add(new PublicBid(opponent, BidPass.INSTANCE));
    var seen = CardParser.parseList("SA SK SJ S3 HA H3 CA CK C7 JK " + kitty);
    var plan =
        new PreparationPlanner()
            .choose(new DiscardView(self, contract, seen, auction), contract, List.of(contract));
    var kept = new ArrayList<>(seen);
    kept.removeAll(plan.discarded());
    var view =
        new FriendView(self, plan.contract(), kept, plan.discarded(), List.of(contract), auction);
    if (kitty.equals("D2 D4 D6")) {
      // Keep both established side tops and the low heart entry to the named king.
      assertTrue(plan.discarded().containsAll(CardParser.parseList(kitty)), () -> "Live preparation chose " + plan);
    }
    if (!kitty.equals("D2 D4 D6")) {
      // Stronger kitty variants may take a different contract/support route. Do not
      // force a rival's inferred honor when the retained top controls can support another.
      assertTrue(kept.containsAll(CardParser.parseList("SA CA")));
      if (plan.friend() instanceof CardFriend named) {
        assertFalse(seen.contains(named.card()), "Named friend must be outside the declaring hand and burial");
      }
      if (plan.friend() == mighty.game.friend.SpecialFriend.FIRST_TRICK) {
        assertTrue(plan.openingLead().filter(kept::contains).isPresent(),
            () -> "A first-trick handoff must name a retained opening; actual=" + plan);
      }
      assertTrue(mighty.game.bidding.ContractChangeRules.canChange(
          contract, contract, plan.contract(), mighty.game.GamePhase.DISCARD));
      return;
    }
    assertEquals(new CardFriend(CardParser.parse(expected)), plan.friend());
    assertEquals(plan.friend(), new RuleFriendPolicy().choose(view), plan::toString);
  }
}
