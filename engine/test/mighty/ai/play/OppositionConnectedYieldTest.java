package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import mighty.game.Seat;
import mighty.game.friend.NoFriend;
import mighty.game.friend.SpecialFriend;
import mighty.model.StandardCard;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;

class OppositionConnectedYieldTest {
  private static final Trump TRUMP = Trump.DIAMOND;

  @Test
  void winsWithTheLowerConnectedTrumpAndKeepsTheNextWinner() {
    var first = row(1, TRUMP, p(0, "SA"), p(1, "S2"), p(2, "S3"), p(3, "S4"), p(4, "JK"));
    for (String cards : List.of("DA DK", "DK DQ", "DQ DJ")) {
      var high = cards.split(" ")[0];
      var low = cards.split(" ")[1];
      String earlier = high.equals("DA") ? "D10" : "DA";
      String second = high.equals("DQ") ? "DK" : "D3";
      var next = row(2, TRUMP, p(0, earlier), p(1, second), p(2, "D4"), p(3, "D5"), p(4, "D6"));
      var view = view(4, 0, TRUMP, 16, cards + " H4 H5 H6 C4 C5 C6", "",
          SpecialFriend.NONE, NoFriend.INSTANCE, List.of(first, next),
          List.of(p(0, "D9"), p(1, "D7"), p(2, "D8"), p(3, "C8")));
      var decision = new RulePlayPolicy().recommend(view);
      assertEquals(card(low), decision.action().card(), decision.reason());
    }
  }

  @Test
  void seesThePassedAceOnlyInTheKingFirstHistory() {
    var first = row(1, TRUMP, p(0, "SA"), p(1, "S2"), p(2, "S3"), p(3, "S4"), p(4, "JK"));
    for (String won : List.of("DA", "DK")) {
      var hit = row(2, TRUMP, p(0, "D2"), p(1, "D4"), p(2, "D5"), p(3, "D6"), p(4, won));
      var recovery = row(3, TRUMP,
          p(4, "C4"), p(0, "CA"), p(1, "C5"), p(2, "C6"), p(3, "C7"));
      var view = view(3, 0, TRUMP, 16, "DT D3 ST HA H5 C8 C9", "",
          SpecialFriend.NONE, NoFriend.INSTANCE, List.of(first, hit, recovery),
          List.of(p(0, "D7"), p(1, "S6"), p(2, "S7")));
      var facts = new PlayFacts(view);
      var ace = (StandardCard) card("DA");
      if (won.equals("DK")) {
        assertTrue(facts.behavior().declarerPassedTrumpHonor(ace));
        assertTrue(facts.locations().possibleHolders(ace).contains(new Seat(0)));
        assertTrue(facts.locations().behavioralWeight(new Seat(0), ace)
            < facts.locations().behavioralWeight(new Seat(4), ace));
      } else {
        assertTrue(facts.locations().possibleHolders(ace).isEmpty());
      }
      var decision = new RulePlayPolicy().recommend(view);
      System.out.printf("Second draw after %s: %s (%s), A holders=%s%n", won,
          decision.action().card(), decision.reason(), facts.locations().possibleHolders(ace));
      assertEquals(card("DT"), decision.action().card(),
          decision.reason());
    }
  }

  @Test
  void replaysTheSameDealWithEitherTrumpHonor() {
    var own = mighty.data.CardParser.parseList("SA D6 D7 CA H3 H4 C2 C3 S8 S9");
    var buried = mighty.data.CardParser.parseList("D9 H7 C9");
    var seeds = List.of("S2 D4 C5 S6", "S3 D5 C6 S7", "S4 D2 C7 DT D3 HA H5", "JK DA DK C4");
    var dealt = seeds.stream().map(mighty.data.CardParser::parseList)
        .map(java.util.ArrayList::new).toList();
    var remaining = new java.util.ArrayList<>(mighty.game.deal.DeckFactory.create());
    remaining.removeAll(own);
    remaining.removeAll(buried);
    dealt.forEach(remaining::removeAll);
    for (int seat = 0; seat < dealt.size(); seat++) {
      var hand = dealt.get(seat);
      while (hand.size() < 10) {
        var card = seat < 2 ? remaining.stream().filter(c ->
            c instanceof StandardCard s && s.suit() != mighty.model.Suit.DIAMOND).findFirst()
            .orElseThrow() : remaining.get(0);
        hand.add(card);
        remaining.remove(card);
      }
    }
    var pool = dealt.stream().flatMap(List::stream).toList();
    for (String firstHonor : List.of("DA", "DK")) {
      var round = mighty.ai.evaluation.PreparedRoundEvaluator.createRound(own,
          new mighty.game.bidding.Bid(16, TRUMP), buried, pool);
      round.takeKitty(new Seat(0));
      round.discard(new Seat(0), buried);
      round.chooseFriend(new Seat(0), SpecialFriend.NONE);
      for (var play : List.of(p(0, "SA"), p(1, "S2"), p(2, "S3"), p(3, "S4"), p(4, "JK"),
          p(0, "D6"), p(1, "D4"), p(2, "D5"), p(3, "D2"))) round.play(play);
      var strategy = new RulePlayPolicy();
      var actual = strategy.recommend(round.currentView());
      assertEquals(card("DK"), actual.action().card(), actual.reason());
      round.play(p(4, firstHonor));
      for (var play : List.of(p(4, "C4"), p(0, "CA"), p(1, "C5"), p(2, "C6"), p(3, "C7"),
          p(0, "D7"), p(1, "S6"), p(2, "S7"))) round.play(play);
      var follow = strategy.recommend(round.currentView());
      assertEquals(card(firstHonor.equals("DK") ? "DT" : "D3"), follow.action().card(),
          follow.reason());
      round.play(new mighty.game.trick.PublicPlay(new Seat(3), follow.action()));
      var result = mighty.application.round.RoundService.strategic().playToEnd(round);
      assertEquals(18, result.oppositionPoints());
      assertFalse(result.succeeded());
      System.out.printf("First %s; second support %s; success %s; result %s%n",
          firstHonor, follow, result.succeeded(), result);
    }
  }
  @Test
  void spendsTheCheaperSidePointWhenFiveOfSixCardsArePoints() {
    var first = row(1, TRUMP, p(0, "SA"), p(1, "S2"), p(2, "S3"), p(3, "S4"), p(4, "JK"));
    var second = row(2, TRUMP, p(0, "D2"), p(1, "D3"), p(2, "D4"), p(3, "D5"), p(4, "D6"));
    var third = row(3, TRUMP, p(4, "C4"), p(0, "CA"), p(1, "C5"), p(2, "C6"), p(3, "C7"));
    var fourth = row(4, TRUMP, p(0, "DQ"), p(1, "D7"), p(2, "D8"), p(3, "D9"), p(4, "DT"));
    var view = view(4, 0, TRUMP, 15, "HA HK HJ ST CK S7", "",
        SpecialFriend.NONE, NoFriend.INSTANCE, List.of(first, second, third, fourth),
        List.of(p(0, "C2"), p(1, "DA"), p(2, "C3"), p(3, "C8")));
    // 클로버를 따라야 하는 패라서 점수 제출이 강제됩니다.
    assertEquals(card("CK"), new RulePlayPolicy().choose(view).card());
    var voidView = view(4, 0, TRUMP, 15, "HA HK HJ ST SK S7", "",
        SpecialFriend.NONE, NoFriend.INSTANCE, List.of(first, second, third, fourth),
        List.of(p(0, "C2"), p(1, "DA"), p(2, "C3"), p(3, "C8")));
    var decision = new RulePlayPolicy().recommend(voidView);
    assertEquals(1, decision.action().card().points(), decision.reason());
    assertNotEquals(card("HA"), decision.action().card(), decision.reason());
  }
}
