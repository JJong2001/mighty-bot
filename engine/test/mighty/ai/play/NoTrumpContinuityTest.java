package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;
import mighty.ai.play.declarer.NoTrumpTrial;
import mighty.data.ActionConverter;
import mighty.data.CardParser;
import mighty.game.action.JokerLead;
import mighty.game.bidding.Bid;
import mighty.game.bidding.BiddingResult;
import mighty.game.friend.RevealedFriend;
import mighty.game.friend.SpecialFriend;
import mighty.game.GameMode;
import mighty.game.observation.View;
import mighty.game.PlayOrder;
import mighty.game.round.RoundState;
import mighty.game.Seat;
import mighty.game.TableLayout;
import mighty.game.trick.PublicPlay;
import mighty.model.Card;
import mighty.model.Joker;
import mighty.model.Suit;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;

class NoTrumpContinuityTest {
  private static final Trump NT = Trump.NO_TRUMP;
  private final RulePlayPolicy policy = new RulePlayPolicy(true, new NoTrumpTrial(true, true, true));

  private View returned(String hand, int bid) {
    return view(0, 0, NT, bid, hand, "D9 C2 CQ", SpecialFriend.FIRST_TRICK,
        new RevealedFriend(new Seat(3)),
        List.of(row(1, NT, p(0, "S3"), p(1, "S5"), p(2, "S8"), p(3, "SK"), p(4, "S9"))),
        List.of(p(3, "S7"), p(4, "H5")));
  }

  private void expectBoth(View v, String expected) {
    var actual = policy.recommend(v);
    assertEquals(card(expected), actual.action().card(), actual.reason());
    assertEquals(card(expected), policy.chooseForContractTrial(v).card());
  }

  @Test
  void keepsJokerForTheOtherSuitAcrossContracts() {
    for (int bid = 16; bid <= 20; bid++) {
      expectBoth(returned("S6 SJ SA H8 H9 HQ HK HA JK", bid), "SA");
    }
  }

  @Test
  void drawsLastLowHeartBeforeRiskingAHostileReturn() {
    var v = view(0, 0, NT, 17, "S6 SJ H8 H9 HQ JK", "D9 C2 CQ",
        SpecialFriend.FIRST_TRICK, new RevealedFriend(new Seat(3)),
        List.of(row(1, NT, p(0, "S3"), p(1, "S5"), p(2, "S8"), p(3, "SK"), p(4, "S9")),
            row(2, NT, p(3, "S7"), p(4, "H5"), p(0, "SA"), p(1, "S2"), p(2, "S4")),
            row(3, NT, p(0, "HA"), p(1, "H2"), p(2, "H6"), p(3, "H7"), p(4, "H10")),
            row(4, NT, p(0, "HK"), p(1, "H3"), p(2, "D2"), p(3, "D3"), p(4, "D4"))),
        List.of());
    expectBoth(v, "HQ");
  }

  @Test
  void aBrokenSideSuitDoesNotGuaranteeTheLead() {
    var v = returned("S6 SJ SA H8 H9 HQ H7 H6 JK", 17);
    assertEquals(Joker.INSTANCE, policy.choose(v).card());
    assertEquals(Joker.INSTANCE, policy.chooseForContractTrial(v).card());
  }

  @Test
  void playsThroughSplitAndConcentratedSpadeHonors() {
    for (boolean split : List.of(true, false)) {
      var seats = IntStream.range(0, 5).mapToObj(Seat::new).toList();
      var order = PlayOrder.from(new TableLayout(GameMode.FIVE_PLAYER, seats), Set.copyOf(seats));
      var hands = new LinkedHashMap<Seat, List<Card>>();
      var texts = List.of(
          "S3 S6 SJ SA H8 H9 HQ HK HA JK",
          "S5 S2 H2 H3 H4 HJ SQ D5 C3 " + (split ? "C4" : "S10"),
          "S8 S4 H6 D2 D6 D7 C5 C6 C7 " + (split ? "S10" : "C4"),
          "SK S7 H7 D3 D8 D10 DJ C8 C9 C10",
          "S9 H5 H10 D4 DQ DK DA CJ CK CA");
      for (var seat : seats) {
        hands.put(seat, new ArrayList<>(CardParser.parseList(texts.get(seat.index()))));
      }
      var kitty = CardParser.parseList("D9 C2 CQ");
      var me = seats.get(0);
      var round = RoundState.start(order, new BiddingResult(me, new Bid(17, NT)), hands, kitty);
      round.takeKitty(me);
      round.discard(me, kitty);
      round.chooseFriend(me, SpecialFriend.FIRST_TRICK);
      // 제보 구간과 가정한 3~4구는 구분한다. 상대 패는 정책에 넘기지 않는다.
      var sequence = "S3 S5 S8 SK S9 S7 H5 SA S2 S4 HA H2 H6 H7 H10 HK H3 D2 D3 D4";
      int played = 0;
      for (var code : sequence.split(" ")) {
        var v = round.currentView();
        if (played == 7) expectBoth(v, "SA");
        round.play(new PublicPlay(v.self(), ActionConverter.decode(code)));
        played++;
      }
      expectBoth(round.currentView(), "HQ");
      // 하트 한 장과 스페이드 두 장이 남은 경우를 분리한다.
      for (var code : "HQ H4 D6 D8 DQ".split(" ")) {
        var v = round.currentView();
        round.play(new PublicPlay(v.self(), ActionConverter.decode(code)));
        played++;
      }
      var sixth = round.currentView();
      assertEquals(new JokerLead(Suit.HEART), policy.choose(sixth));
      assertEquals(new JokerLead(Suit.HEART), policy.chooseForContractTrial(sixth));
      while (played < 50) {
        var v = round.currentView();
        round.play(new PublicPlay(v.self(), policy.choose(v)));
        played++;
      }
      assertTrue(round.result().isPresent());
    }
  }

  @Test
  void observesPossibleConcentrationBeforeSpendingJoker() {
    var v = view(0, 0, NT, 17, "S6 SJ H8 H9 JK", "D9 C2 CQ",
        SpecialFriend.FIRST_TRICK, new RevealedFriend(new Seat(3)),
        List.of(row(1, NT, p(0, "S3"), p(1, "S5"), p(2, "S8"), p(3, "SK"), p(4, "S9")),
            row(2, NT, p(3, "S7"), p(4, "H5"), p(0, "SA"), p(1, "S2"), p(2, "H3")),
            row(3, NT, p(0, "HA"), p(1, "H10"), p(2, "H4"), p(3, "HJ"), p(4, "H2")),
            row(4, NT, p(0, "HK"), p(1, "C7"), p(2, "H7"), p(3, "C3"), p(4, "H6")),
            row(5, NT, p(0, "HQ"), p(1, "D8"), p(2, "D4"), p(3, "S10"), p(4, "C5"))),
        List.of());
    var observe = new RulePlayPolicy(true, new NoTrumpTrial(true, true, true, true));
    var winners = Set.of(card("H8"), card("H9"));
    assertTrue(winners.contains(observe.choose(v).card()));
    assertTrue(winners.contains(observe.chooseForContractTrial(v).card()));
  }

  private final RulePlayPolicy early =
      new RulePlayPolicy(true, new NoTrumpTrial(false, false, false, false, true));

  private View third(String hand, String buried) {
    return view(0, 0, NT, 17, hand, buried, SpecialFriend.FIRST_TRICK,
        new RevealedFriend(new Seat(3)),
        List.of(row(1, NT, p(0, "S3"), p(1, "S5"), p(2, "S8"), p(3, "SK"), p(4, "S9")),
            row(2, NT, p(3, "S7"), p(4, "H5"), p(0, "SA"), p(1, "S2"), p(2, "S4"))),
        List.of());
  }

  @Test
  void yieldsOnlyWaterBeforeShowingHeartsWhenGunBuried() {
    var v = third("H10 HJ HQ HK HA CA D5 JK", "D9 C3 CQ");
    assertEquals(card("D5"), early.choose(v).card());
    assertEquals(card("D5"), early.chooseForContractTrial(v).card());
  }

  @Test
  void noForcedLossWithoutIndependentRecoveryOrWithTwoLosers() {
    for (var v : List.of(third("H10 HJ HQ HK HA CA D5 JK", "D9 C2 CQ"),
        third("H10 HJ HQ HK HA C4 D5 JK", "D9 C3 CQ"))) {
      assertEquals(new RulePlayPolicy().choose(v), early.choose(v));
      assertEquals(new RulePlayPolicy().chooseForContractTrial(v), early.chooseForContractTrial(v));
    }
  }

  @Test
  void doesNotStartEarlyLossAfterTwoPublicHeartLeads() {
    var v = view(0, 0, NT, 17, "H10 HJ HQ CA D5 JK", "D9 C3 CQ",
        SpecialFriend.FIRST_TRICK, new RevealedFriend(new Seat(3)),
        List.of(row(1, NT, p(0, "S3"), p(1, "S5"), p(2, "S8"), p(3, "SK"), p(4, "S9")),
            row(2, NT, p(3, "S7"), p(4, "H5"), p(0, "SA"), p(1, "S2"), p(2, "S4")),
            row(3, NT, p(0, "HA"), p(1, "H2"), p(2, "H7"), p(3, "H8"), p(4, "H9")),
            row(4, NT, p(0, "HK"), p(1, "H3"), p(2, "D2"), p(3, "D3"), p(4, "D4"))),
        List.of());
    assertEquals(new RulePlayPolicy().choose(v), early.choose(v));
    assertNotEquals(card("D5"), early.choose(v).card());
  }
}
