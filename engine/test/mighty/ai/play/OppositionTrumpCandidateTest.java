package mighty.ai.play;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import mighty.data.ActionConverter;
import mighty.data.CardParser;
import mighty.game.Seat;
import mighty.game.bidding.Bid;
import mighty.game.bidding.BidOffer;
import mighty.game.bidding.BidPass;
import mighty.game.bidding.BiddingAction;
import mighty.game.bidding.PublicBid;
import mighty.game.friend.CardFriend;
import mighty.game.friend.RevealedFriend;
import mighty.game.friend.UnrevealedFriend;
import mighty.game.observation.Context;
import mighty.game.observation.View;
import mighty.game.trick.PublicPlay;
import mighty.game.trick.PublicTrick;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;

/** 기록에서 그 차례 야당이 볼 수 있었던 카드와 입찰만 복원합니다. */
class OppositionTrumpCandidateTest {

  @Test
  void savesAceInGame18() {
    assertChoice(game18("0=SQ"), "S10");
  }

  @Test
  void savesAceInGame29() {
    assertChoice(observation(
        16, Trump.SPADE, 2, 1, "CJ CK D7 C5 SJ D6 SA CA", "DA", 4,
        "3=13:HEART 4=15:HEART 0=PASS 1=16:SPADE 2=PASS 3=PASS 4=PASS",
        "1=H6 2=H3 3=H10 4=DA 0=H4 4=S9 0=SK 1=JK 2=S2 3=S4",
        "1=S7"), "SJ");
  }

  @Test
  void savesAceInGame56() {
    assertChoice(observation(
        16, Trump.SPADE, 1, 4, "SA D6 S2 S3 D7 D10 SJ", "DA", 0,
        "1=15:SPADE 2=PASS 3=PASS 4=16:SPADE 0=PASS 1=PASS",
        "4=C2 0=DA 1=CA 2=C7 3=C5 0=HA 1=H8 2=H2 3=JK 4=C8 3=HJ 4=S4 0=HK 1=H9 2=HQ",
        "4=S9 0=S6"), "SJ");
  }

  @Test
  void keepsHighTrumpToDrawUnrevealedFriend() {
    assertChoice(observation(
        17, Trump.SPADE, 0, 3, "S5 H5 D9 DQ H8 SK HA D6 C9", "DA", -1,
        "4=13:DIAMOND 0=PASS 1=15:SPADE 2=16:CLUB 3=17:SPADE 4=PASS 1=PASS 2=PASS",
        "3=CA 4=C4 0=C8 1=C5 2=C2",
        "3=S4 4=H6"), "SK");
  }

  @Test
  void keepsMiddlePointTrumpPressure() {
    assertChoice(observation(
        15, Trump.HEART, 2, 3, "H9 C5 HK D9 C8 S2 C10 S7 C2", "SA", 0,
        "1=13:DIAMOND 2=PASS 3=15:HEART 4=PASS 0=PASS 1=PASS",
        "3=D10 4=DA 0=SA 1=D2 2=D6",
        "0=H2 1=H4"), "HK");
  }

  @Test
  void keepsConnectedAceKingSignal() {
    assertChoice(observation(
        16, Trump.SPADE, 2, 3, "C2 D3 D6 SK D4 HA S9 SA C10", "DA", 1,
        "1=15:DIAMOND 2=PASS 3=16:SPADE 4=PASS 0=PASS 1=PASS",
        "3=H9 4=HK 0=H2 1=DA 2=H8",
        "1=S7"), "SA");
  }

  @Test
  void securesTrickWhenTwoHigherTrumpsCanStillBeBehind() {
    // 앞 야당이 3구에서 스페이드를 따르지 않아 외부 K·Q의 뒤자리 위험이 커집니다.
    var view = game18("0=C7");
    var facts = new PlayFacts(view);
    assertTrue(facts.cards().isVoid(new Seat(0), mighty.model.Suit.SPADE));
    assertChoice(view, "SA");
  }

  @Test
  void game202RuffsWithFourWhenOnlyOppositionRemains() {
    assertChoice(
        observation(
            15, Trump.SPADE, 3, 2, "S4 D3 D6 CK D9 SK D8 S8", "DA", 1,
            "3=13:SPADE 4=PASS 0=PASS 1=PASS 2=15:SPADE 3=PASS",
            "2=CA 3=C5 4=C7 0=C2 1=CJ 2=S2 3=S3 4=S10 0=S7 1=DA",
            "1=HA 2=H10"),
        "S4");
  }

  @Test
  void game346PreservesBothPointTrumps() {
    assertChoice(game346(16, "HJ DJ HA H8 C9 DA H5"), "C9");
  }

  @Test
  void game346TakesTheTrickWhenItSetsTheContract() {
    assertChoice(game346(18, "HJ DJ HA H8 C9 DA H5"), "DJ");
  }

  @Test
  void game346RuffsWhenTheOutsideTopIsAboveBothOwnTrumps() {
    assertChoice(game346(16, "HJ DJ HA H8 C9 D4 H5"), "D4");
  }

  private static View game346(int bid, String hand) {
    return observation(
        bid, Trump.DIAMOND, 2, 1, hand, "SA", -1,
        "3=13:SPADE 4=PASS 0=15:CLUB 1=" + bid + ":DIAMOND 2=PASS 3=PASS 0=PASS",
        "1=S6 2=S10 3=S3 4=S4 0=SK 0=DK 1=D3 2=D9 3=D7 4=D2 "
            + "0=C2 1=C6 2=C8 3=CK 4=C10",
        "3=SJ 4=S7 0=S2 1=SQ");
  }

  private static View game18(String secondPlayOfThirdTrick) {
    return observation(
        16, Trump.SPADE, 3, 1, "C9 SA SJ H9 C4 C6 S10", "DA", 4,
        "0=15:CLUB 1=16:SPADE 2=PASS 3=PASS 4=PASS 0=PASS",
        "1=H2 2=HK 3=H5 4=DA 0=H4 4=DK 0=D2 1=H10 2=D8 3=D3 4=S7 "
            + secondPlayOfThirdTrick + " 1=JK 2=S4 3=S3",
        "1=S9 2=C3");
  }

  private static void assertChoice(View view, String expected) {
    var action = new RulePlayPolicy().choose(view);
    assertTrue(new PlayFacts(view).legalActions().contains(action));
    assertEquals(expected, ActionConverter.encode(action));
  }

  private static View observation(int points, Trump trump, int self, int declarer, String hand,
      String called, int friend, String auction, String history, String table) {
    var publicCards = plays(history);
    var completed = new ArrayList<PublicTrick>();
    for (int i = 0; i < publicCards.size(); i += 5) {
      completed.add(PlayTestFixture.row(i / 5 + 1, trump,
          publicCards.subList(i, i + 5).toArray(PublicPlay[]::new)));
    }
    var revealed = friend >= 0 ? new RevealedFriend(new Seat(friend)) : UnrevealedFriend.INSTANCE;
    var view = PlayTestFixture.view(self, declarer, trump, points, hand, "",
        new CardFriend(CardParser.parse(called)), revealed, completed, plays(table));
    var context = new Context(view.context().playOrder(), view.context().declarer(), revealed,
        completed, List.of(view.contract()), Arrays.stream(auction.split(" "))
            .map(OppositionTrumpCandidateTest::publicBid).toList());
    return new View(view.self(), view.privateInfo(), view.role(), view.contract(),
        view.friendSelection(), context, view.trick());
  }

  private static PublicBid publicBid(String token) {
    var fields = token.split("=");
    BiddingAction action = BidPass.INSTANCE;
    if (!fields[1].equals("PASS")) {
      var offer = fields[1].split(":");
      action = new BidOffer(new Bid(Integer.parseInt(offer[0]), Trump.valueOf(offer[1])));
    }
    return new PublicBid(new Seat(Integer.parseInt(fields[0])), action);
  }

  private static List<PublicPlay> plays(String text) {
    return Arrays.stream(text.split(" ")).map(token -> {
      var fields = token.split("=");
      return new PublicPlay(new Seat(Integer.parseInt(fields[0])), ActionConverter.decode(fields[1]));
    }).toList();
  }
}
