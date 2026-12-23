package mighty.ai.play.declarer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.IntStream;
import mighty.ai.play.PlayDecision;
import mighty.ai.play.PlayFacts;
import mighty.ai.play.RulePlayPolicy;
import mighty.data.ActionConverter;
import mighty.data.CardParser;
import mighty.game.GameMode;
import mighty.game.PlayOrder;
import mighty.game.Seat;
import mighty.game.TableLayout;
import mighty.game.bidding.Bid;
import mighty.game.bidding.BiddingResult;
import mighty.game.friend.CardFriend;
import mighty.game.round.RoundState;
import mighty.game.rule.Rules;
import mighty.game.trick.PublicPlay;
import mighty.model.Card;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;

class NoTrumpJokerExposureTest {
  private static final Seat DECLARER = new Seat(1);
  private static final String[] HANDS = {
    "SK D7 H3 DJ SQ H4 H8 HQ S9 H9",
    "C9 CK D10 JK S8 D5 DA SA D2 H5",
    "D9 C10 S7 S10 C7 C8 D8 DQ S4 S5",
    "CA D6 HA CQ S6 H2 S3 HK C5 HJ",
    "DK S2 D3 C3 H7 SJ C2 H6 C6 D4"
  };
  private static final String HISTORY =
      "1=C9 2=C10 3=CA 4=C2 0=S9 "
          + "3=HA 4=H7 0=H4 1=H5 2=C7 "
          + "3=HK 4=H6 0=H3 1=S8 2=C8 "
          + "3=CQ 4=C6 0=H8 1=CK 2=D9 "
          + "1=SA 2=S5 3=S6 4=S2 0=SQ "
          + "1=DA 2=D8 3=D6 4=D3 0=DJ";

  @Test
  void protectingJokerDoesNotAlsoPayForASecondReturn() {
    var hands = HANDS.clone();
    swap(hands, 1, "D5", 0, "SK");
    var pos = position(round(hands, HISTORY.replace("1=SA", "1=SK"), "CA"));
    assertEquals(1, NoTrumpLossTiming.independentReturns(pos.view(), pos.facts(), Set.of()));
    assertEquals(0, NoTrumpLossTiming.independentReturns(pos.view(), pos.facts(),
        Set.of(CardParser.parse("SA"))));
    assertEquals(1, NoTrumpLossTiming.independentReturns(pos.view(), pos.facts(),
        Set.of(CardParser.parse("JK"))));
  }

  @Test
  void twoDistinctRecoveriesNeedTheGunRemovedAndBothCardsFree() {
    var hands = HANDS.clone();
    swap(hands, 1, "D5", 0, "SK");
    swap(hands, 1, "D2", 4, "C3");
    var pos = position(round(hands, HISTORY.replace("1=SA", "1=SK"), "CA"));
    assertEquals(2, NoTrumpLossTiming.independentReturns(pos.view(), pos.facts(), Set.of()));
    assertEquals(1, NoTrumpLossTiming.independentReturns(pos.view(), pos.facts(),
        Set.of(CardParser.parse("SA"))));
    assertEquals(0, NoTrumpLossTiming.independentReturns(pos.view(), pos.facts(),
        Set.of(CardParser.parse("SA"), CardParser.parse("JK"))));
  }

  @Test
  void anOrdinarySurrenderAllowsTheWinnerToCallAndForceJoker() {
    var round = round(HANDS, HISTORY, "CA");
    assertEquals("D2", action(DeclarerLeadStrategy.choose(position(round))));
    submit(round, "1=D2 2=DQ 3=H2 4=DK 0=D7 4=C3:CALL 0=H9");
    var view = round.currentView();
    assertEquals(DECLARER, view.self());
    assertEquals(8, view.trickNumber().value());
    var facts = new PlayFacts(view);
    assertTrue(facts.conditions().jokerCalled());
    assertEquals(List.of(ActionConverter.decode("JK")), facts.legalActions());
  }

  @Test
  void leadsJokerInTheIntendedSuitBeforeGivingTheCallerTheLead() {
    var round = round(HANDS, HISTORY, "CA");
    assertEquals("JK:D", ActionConverter.encode(new RulePlayPolicy().choose(round.currentView())));
  }

  @Test
  void keepsTheChoiceWhenTheDeclarerHasMighty() {
    var hands = HANDS.clone();
    swap(hands, 1, "D5", 0, "SK");
    var round = round(hands, HISTORY.replace("1=SA", "1=SK"), "CA");
    assertEquals("D2", action(NoTrumpJokerExposure.avoidCall(position(round), plannedLow())));
  }

  @Test
  void heldOrPublicGunCannotBeCalledByTheNextLeader() {
    var held = HANDS.clone();
    swap(held, 1, "D5", 4, "C3");
    assertEquals(
        "D2", action(NoTrumpJokerExposure.avoidCall(position(round(held, HISTORY, "CA")), plannedLow())));
    var played = HANDS.clone();
    played[4] = played[4].replace("C3 ", "C2 ").replace(" C2 H6", " C3 H6");
    assertEquals(
        "D2",
        action(NoTrumpJokerExposure.avoidCall(
            position(round(played, HISTORY.replace("4=C2", "4=C3"), "CA")), plannedLow())));
  }

  @Test
  void keepsTheChoiceIfExternalMightyCanDefeatEveryAlternative() {
    var hands = HANDS.clone();
    swap(hands, 1, "SA", 0, "SK");
    var round = round(hands, HISTORY.replace("1=SA", "1=SK"), "CA");
    assertEquals("D2", action(NoTrumpJokerExposure.avoidCall(position(round), plannedLow())));
  }

  @Test
  void keepsJokerWhenLeadingItWouldLeaveOnlyUnestablishedLowCards() {
    String[] hands = {
      "SA D7 D9 DQ DK DA H3 H4 CA JK",
      "S2 C4 S5 S3 C3 CK D4 C10 S8 H6",
      "D8 S9 C8 D3 H9 H7 HK CQ HJ H8",
      "C7 DJ D2 C9 S6 D5 H10 SQ S10 HQ",
      "SK C6 S7 CJ D10 H5 D6 S4 HA SJ"
    };
    String history =
        "0=SA 1=S2 2=S9 3=S6 4=S4 0=DA 1=D4 2=D3 3=D5 4=D6 "
            + "0=DK 1=H6 2=D8 3=D2 4=D10 0=DQ 1=S3 2=C8 3=DJ 4=C6 "
            + "0=D9 1=S5 2=H8 3=C7 4=H5 0=D7 1=S8 2=H9 3=C9 4=S7 "
            + "0=CA 1=C4 2=CQ 3=H10 4=CJ";
    var position = position(round(new Seat(0), hands, history, "C2 C5 H2", "SK"));
    var planned = new PlayDecision(ActionConverter.decode("H3"), "흘리고 조커를 회수에 남김");
    assertEquals("H3", action(NoTrumpJokerExposure.avoidCall(position, planned)));
  }

  @Test
  void offersTheLeadToTheDesignatedFriendBeforeSpendingJoker() {
    var hands = HANDS.clone();
    swap(hands, 1, "D5", 4, "SJ");
    var round = round(hands, HISTORY, "SK");
    var decision = NoTrumpJokerExposure.avoidCall(position(round), plannedLow());
    assertEquals("SJ", action(decision));
    submit(round, "1=SJ 2=S7 3=S3 4=D4 0=SK");
    assertEquals(new Seat(0), round.currentView().self());
    assertTrue(round.currentView().publicCardHistory().hasBeenPlayed(CardParser.parse("SK")));
  }

  @Test
  void usesJokerWhenDuckWouldLeaveTheKnownCallerWithPointsAndLead() {
    var hands = HANDS.clone();
    swap(hands, 0, "SK", 2, "S4");
    var round = round(hands, HISTORY, "CA");
    submit(round, "1=D2 2=DQ 3=H2 4=DK 0=D7 4=SJ 0=S4");
    var position = position(round);
    assertTrue(position.facts().legalActions().contains(ActionConverter.decode("D5")));
    assertTrue(position.facts().locations().possibleHolders(Rules.gun(Trump.NO_TRUMP)).contains(new Seat(4)));
    // 상대가 이기는 후수에서는 별도 선출 계획 없이 이번 구의 실점과 선을 평가합니다.
    var duck = new PlayDecision(ActionConverter.decode("D5"), "후수 흘림");
    assertEquals("JK", action(NoTrumpJokerExposure.avoidCall(position, duck)));
  }

  private static PlayDecision plannedLow() {
    return new PlayDecision(ActionConverter.decode("D2"), "낮은 부기루로 흘림");
  }

  private static String action(PlayDecision decision) {
    return ActionConverter.encode(decision.action());
  }

  private static DeclarerPosition position(RoundState round) {
    var view = round.currentView();
    var facts = new PlayFacts(view);
    return new DeclarerPosition(view, facts, facts.legalActions());
  }

  private static void swap(String[] hands, int first, String give, int second, String take) {
    hands[first] = substitute(hands[first], give, take);
    hands[second] = substitute(hands[second], take, give);
  }

  private static String substitute(String hand, String from, String to) {
    return String.join(" ", java.util.Arrays.stream(hand.split(" "))
        .map(card -> card.equals(from) ? to : card).toList());
  }

  private static RoundState round(String[] texts, String history, String friend) {
    return round(DECLARER, texts, history, "C4 CJ H10", friend);
  }

  private static RoundState round(
      Seat declarer, String[] texts, String history, String buried, String friend) {
    var seats = IntStream.range(0, 5).mapToObj(Seat::new).toList();
    var order = PlayOrder.from(new TableLayout(GameMode.FIVE_PLAYER, seats), Set.copyOf(seats));
    Map<Seat, List<Card>> hands = new LinkedHashMap<>();
    for (Seat seat : seats) {
      hands.put(seat, new ArrayList<>(CardParser.parseList(texts[seat.index()])));
    }
    var kitty = CardParser.parseList(buried);
    var round =
        RoundState.start(order, new BiddingResult(declarer, new Bid(17, Trump.NO_TRUMP)), hands, kitty);
    round.takeKitty(declarer);
    round.discard(declarer, kitty);
    round.chooseFriend(declarer, new CardFriend(CardParser.parse(friend)));
    submit(round, history);
    return round;
  }

  private static void submit(RoundState round, String plays) {
    for (String play : plays.split(" ")) {
      var item = play.split("=");
      round.play(new PublicPlay(new Seat(Integer.parseInt(item[0])), ActionConverter.decode(item[1])));
    }
  }
}
