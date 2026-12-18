package mighty.ai.play.opposition;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;
import mighty.ai.play.PlayDecision;
import mighty.ai.play.PlayFacts;
import mighty.ai.play.TrickContinuation;
import mighty.data.ActionConverter;
import mighty.data.CardParser;
import mighty.game.GameMode;
import mighty.game.PlayOrder;
import mighty.game.Seat;
import mighty.game.TableLayout;
import mighty.game.TrickNumber;
import mighty.game.action.JokerLead;
import mighty.game.bidding.Bid;
import mighty.game.friend.CardFriend;
import mighty.game.friend.RevealedFriend;
import mighty.game.observation.Context;
import mighty.game.observation.NonDeclarerInfo;
import mighty.game.observation.ObservationFactory;
import mighty.game.observation.View;
import mighty.game.rule.Rules;
import mighty.game.trick.PublicPlay;
import mighty.game.trick.PublicTrick;
import mighty.model.Suit;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;

class OppositionAttackRefreshTest {
  private static final List<Seat> SEATS = IntStream.range(0, 5).mapToObj(Seat::new).toList();
  private static final PlayOrder ORDER =
      PlayOrder.from(new TableLayout(GameMode.FIVE_PLAYER, SEATS), Set.copyOf(SEATS));

  static View afterCashingSideTop(int contract) {
    var history = new ArrayList<PublicTrick>();
    for (String row : List.of(
        "0:S5 1:SA 2:S6 3:S3 4:S4",
        "1:CK 2:C2 3:C10 4:C7 0:C5",
        "1:CQ 2:C4 3:D2 4:CJ 0:C6",
        "1:C3 2:C9 3:D3 4:H8 0:CA",
        "0:JK:HEART 1:HJ 2:H2 3:H7 4:HA",
        "0:H5 1:H3 2:S10 3:HK 4:SK",
        "3:DA 4:D7 0:DQ 1:D5 2:D4")) {
      var plays = Arrays.stream(row.split(" ")).map(token -> {
        var x = token.split(":");
        return new PublicPlay(SEATS.get(Integer.parseInt(x[0])),
            x.length == 3 ? new JokerLead(Suit.valueOf(x[2])) : ActionConverter.decode(x[1]));
      }).toList();
      var n = new TrickNumber(history.size() + 1);
      var won = Rules.currentWinner(Trump.CLUB,n,plays).orElseThrow();
      history.add(new PublicTrick(n,plays,won.seat()));
    }
    return ObservationFactory.create(SEATS.get(3),
        new NonDeclarerInfo(CardParser.parseList("D9 HQ H4")), new Bid(contract,Trump.CLUB),
        new CardFriend(CardParser.parse("SA")),
        new Context(ORDER,SEATS.get(0),new RevealedFriend(SEATS.get(1)),history),List.of());
  }

  @Test
  void scoringChangesTheValueOfTheTopWhenTheAlliedRuffIsOnlyPossible() {
    var v = afterCashingSideTop(15);
    var f = new PlayFacts(v);
    var low = ActionConverter.decode("H4");
    var prior = new PlayDecision(low,"baseline");
    var hypothetical = new TrickContinuation(v,f).alliedLeadAfter(low).orElseThrow();
    assertFalse(f.locations().guaranteedInHand(hypothetical.ally(),hypothetical.control()));
    var next = OppositionFutureForecast.refreshAfterAttack(v,f,f.legalActions(),prior);
    assertEquals(ActionConverter.decode("HQ"), next.action());
    // The newly preferred attack is not promoted to a proof: the last unseen trump
    // can still be with an opponent, so it could ruff either height of heart.
    assertFalse(OppositionFutureForecast.inspect(v,f,List.of(next.action())).get(0).guaranteesSetNow());
  }

  @Test
  void sameScoringHistoryDoesNotSpendTheTopWhenItCannotReachTheFailureLine() {
    var v = afterCashingSideTop(14);
    var f = new PlayFacts(v);
    var low = new PlayDecision(ActionConverter.decode("H4"),"baseline");
    assertSame(low, OppositionFutureForecast.refreshAfterAttack(v,f,f.legalActions(),low));
  }

  @Test
  void followDecisionsDoNotEnterTheLeadRefresh() {
    var pre = afterCashingSideTop(15);
    var v = new View(SEATS.get(4), new NonDeclarerInfo(CardParser.parseList("D8 S9 SQ")),
        pre.role(), pre.contract(), pre.friendSelection(), pre.context(),
        List.of(new PublicPlay(SEATS.get(3),ActionConverter.decode("H4"))));
    var f = new PlayFacts(v);
    var prior = new PlayDecision(ActionConverter.decode("D8"), "baseline");
    assertSame(prior, OppositionFutureForecast.refreshAfterAttack(v,f,f.legalActions(),prior));
  }
}
