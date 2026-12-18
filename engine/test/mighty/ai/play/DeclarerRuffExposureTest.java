package mighty.ai.play;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;
import mighty.data.ActionConverter;
import mighty.data.CardParser;
import mighty.game.GameMode;
import mighty.game.PlayOrder;
import mighty.game.Role;
import mighty.game.Seat;
import mighty.game.TableLayout;
import mighty.game.TrickNumber;
import mighty.game.bidding.Bid;
import mighty.game.bidding.BidOffer;
import mighty.game.bidding.BidPass;
import mighty.game.bidding.PublicBid;
import mighty.game.friend.CardFriend;
import mighty.game.friend.RevealedFriend;
import mighty.game.observation.Context;
import mighty.game.observation.DeclarerInfo;
import mighty.game.observation.View;
import mighty.game.rule.Rules;
import mighty.game.trick.PublicPlay;
import mighty.game.trick.PublicTrick;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;

class DeclarerRuffExposureTest {

  private static final Bid CONTRACT = new Bid(16, Trump.DIAMOND);

  @Test
  void ruffsInsteadOfDiscardingThePromotableQueen() {
    assertEquals("D3", choose("D5 D3 D7 HQ D8 H8"));
  }

  @Test
  void stillShedsWhenThreeHigherHeartsBlockTheJack() {
    assertEquals("HJ", choose("D5 D3 D7 HJ D8 H8"));
  }

  @Test
  void stillShedsWhenNoLowHeartRemainsToDrawTheHonors() {
    assertEquals("HQ", choose("D5 D3 D7 HQ D8 C4"));
  }

  @Test
  void keepsLastTrumpUnderAnAlreadyWinningOppositionRuffWhenWaterIsFree() {
    var view = lateOppositionRuff("D4 C7 C6");
    var policy = new RulePlayPolicy();
    org.junit.jupiter.api.Assertions.assertTrue(
        Set.of("C6", "C7").contains(ActionConverter.encode(policy.choose(view))));
    org.junit.jupiter.api.Assertions.assertTrue(
        Set.of("C6", "C7").contains(ActionConverter.encode(policy.chooseForContractTrial(view))));
  }

  @Test
  void keepsLegalLosingTrumpsWhenThereIsNoSideDiscard() {
    var view = lateOppositionRuff("D4 D7 D8");
    var policy = new RulePlayPolicy();
    org.junit.jupiter.api.Assertions.assertTrue(
        Set.of("D4", "D7", "D8").contains(ActionConverter.encode(policy.choose(view))));
  }

  private static View lateOppositionRuff(String hand) {
    var self = new Seat(4);
    var seats = IntStream.range(0, 5).mapToObj(Seat::new).toList();
    var order = PlayOrder.from(new TableLayout(GameMode.FIVE_PLAYER, seats), Set.copyOf(seats));
    var history = List.of(
        completed(1, 4, "CA CQ D10 C10 SA"),
        completed(2, 3, "D3 D5 D6 JK DJ"),
        completed(3, 1, "HQ H4 H2 H3 H10"),
        completed(4, 1, "HJ H8 HK H5 HA"),
        completed(5, 0, "S4 S2 S10 SQ S5"),
        completed(6, 3, "S7 S9 SJ S6 CJ"),
        completed(7, 0, "H7 H6 C2 S8 C8"));
    var context = new Context(order, self, new RevealedFriend(new Seat(3)), history);
    var trick = List.of(
        new PublicPlay(new Seat(0), ActionConverter.decode("H9")),
        new PublicPlay(new Seat(1), ActionConverter.decode("DQ")),
        new PublicPlay(new Seat(2), ActionConverter.decode("C5")),
        new PublicPlay(new Seat(3), ActionConverter.decode("C3")));
    return new View(self,
        new DeclarerInfo(CardParser.parseList(hand), CardParser.parseList("C9 S3 SK")),
        Role.DECLARER, new Bid(15, Trump.DIAMOND),
        new CardFriend(CardParser.parse("SA")), context, trick);
  }

  private static String choose(String hand) {
    return ActionConverter.encode(new RulePlayPolicy().choose(observation(hand)));
  }

  // 21판 5구의 공개 진행과 주공 자신의 손패·버림만 재구성합니다.
  private static View observation(String hand) {
    var seats = IntStream.range(0, 5).mapToObj(Seat::new).toList();
    var order = PlayOrder.from(new TableLayout(GameMode.FIVE_PLAYER, seats), Set.copyOf(seats));
    var history = List.of(
        completed(1, 1, "H5 SA H2 H3 H4"),
        completed(2, 2, "DK D2 D6 D9 D10"),
        completed(3, 2, "D4 DA C10 DJ JK"),
        completed(4, 1, "S3 S4 S5 S2 SQ"));
    var bids = List.of(
        new PublicBid(new Seat(3), new BidOffer(new Bid(13, Trump.SPADE))),
        new PublicBid(new Seat(4), BidPass.INSTANCE),
        new PublicBid(new Seat(0), new BidOffer(new Bid(15, Trump.CLUB))),
        new PublicBid(new Seat(1), new BidOffer(CONTRACT)),
        new PublicBid(new Seat(2), BidPass.INSTANCE),
        new PublicBid(new Seat(3), BidPass.INSTANCE),
        new PublicBid(new Seat(0), BidPass.INSTANCE));
    var self = new Seat(1);
    var context = new Context(order, self, new RevealedFriend(new Seat(2)), history,
        List.of(CONTRACT), bids);
    return new View(
        self, new DeclarerInfo(CardParser.parseList(hand), CardParser.parseList("C2 C5 CJ")),
        Role.DECLARER, CONTRACT, new CardFriend(CardParser.parse("SA")), context,
        List.of(new PublicPlay(new Seat(0), ActionConverter.decode("SJ"))));
  }

  private static PublicTrick completed(int number, int leader, String cards) {
    var actions = Arrays.stream(cards.split(" ")).map(ActionConverter::decode).toList();
    var plays = IntStream.range(0, actions.size())
        .mapToObj(i -> new PublicPlay(new Seat((leader + i) % actions.size()), actions.get(i)))
        .toList();
    var trickNumber = new TrickNumber(number);
    var winner = Rules.currentWinner(CONTRACT.trump(), trickNumber, plays).orElseThrow().seat();
    return new PublicTrick(trickNumber, plays, winner);
  }
}
