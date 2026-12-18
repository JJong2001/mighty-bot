package mighty.ai.play.opposition;

import static mighty.ai.play.opposition.OppositionAttackPlanTest.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import mighty.ai.play.PlayDecision;
import mighty.ai.play.PlayFacts;
import mighty.data.CardParser;
import mighty.game.Seat;
import mighty.game.friend.NoFriend;
import mighty.game.friend.SpecialFriend;
import mighty.model.Suit;
import org.junit.jupiter.api.Test;

class OppositionFutureForecastTest {
  @Test
  void aScoreCardCannotFeedTwoSeats() {
    var ten = CardParser.parse("S10");
    var jack = CardParser.parse("SJ");
    var seat1 = new Seat(1);
    var seat2 = new Seat(2);
    assertEquals(1, OppositionFutureForecast.matchingPoints(Map.of(seat1, List.of(ten), seat2, List.of(ten))));
    var linked = new LinkedHashMap<Seat, List<mighty.model.Card>>();
    linked.put(seat1, List.of(ten, jack));
    linked.put(seat2, List.of(ten));
    // A greedy first match would miss the reassignment and count only one.
    assertEquals(2, OppositionFutureForecast.matchingPoints(linked));
  }

  @Test
  void lastSeatMustTakeTheProvenSettingPointInsteadOfSavingAnHonor() {
    var one = trick(1,p(1,"D6"),p(2,"D10"),p(3,"D8"),p(4,"D9"),p(0,"DK"));
    var two = trick(2,p(0,"S9"),p(1,"S2"),p(2,"S3"),p(3,"S4"),p(4,"SA"));
    var three = trick(3,p(4,"C6"),p(0,"C8"),p(1,"CQ"),p(2,"C9"),p(3,"C10"));
    var atSet = view(1, SpecialFriend.NONE, NoFriend.INSTANCE, 17,
        "HA H2 C3 CA H10 H9 H8", List.of(one,two,three),
        p(1,"C7"),p(2,"C2"),p(3,"C4"),p(4,"C5"));
    var facts = new PlayFacts(atSet);
    var legal = List.<mighty.game.action.Action>of(play("C3"),play("CA"));
    var forecasts = OppositionFutureForecast.inspect(atSet, facts, legal);
    var capture = forecasts.get(1);
    assertEquals(1,capture.needed());
    assertEquals(1,capture.now().guaranteedPoints());
    assertEquals(OppositionFutureForecast.Lead.SELF,capture.now().lead());
    assertFalse(capture.securedLater().contains(play("CA").card()));
    assertTrue(capture.securedLater().stream().distinct().count()==capture.securedLater().size());
    assertTrue(capture.guaranteesSetNow());
    assertFalse(forecasts.get(0).guaranteesSetNow());
    var hold = new PlayDecision(play("C3"), "baseline");
    var take = new PlayDecision(play("CA"), "baseline");
    assertEquals(play("CA"),OppositionFutureForecast.improve(atSet,facts,legal,hold).action());
    assertSame(take,OppositionFutureForecast.improve(atSet,facts,legal,take));
  }

  @Test
  void aWitnessAfterLosingTheLeadIsNotAddedToGuaranteedScore() {
    var action = play("C3");
    var q = play("SQ").card();
    var k = play("SK").card();
    var win = new OppositionFutureForecast.Window(q,
        OppositionFutureForecast.Entry.DECLARER_RETURNS_SUIT, Suit.SPADE, Set.of(k), false, false);
    var alternate = new OppositionFutureForecast.ScoreRoute(q, Suit.SPADE, new Seat(0),
        Map.of(q,new Seat(1),k,new Seat(0)),2,false);
    var now = new OppositionFutureForecast.Current(0,1,OppositionFutureForecast.Lead.CONTESTED,
        null,Set.of(action.card()),Set.of(new Seat(0)),Optional.empty(),Set.of(),Set.of(),1);
    var forecast = new OppositionFutureForecast.Forecast(action,2,now,List.of(),List.of(win),null,2,
        OppositionFutureForecast.AfterLoss.CONDITIONAL_ROUTE,List.of(alternate),false);
    assertEquals(0,forecast.securedPoints());
    assertEquals(2,forecast.lossRoutes().get(0).possiblePoints());
    assertFalse(forecast.guaranteesSetWithinHorizon());
  }

  @Test
  void takeNowDoesNotDiscardAnAlreadyProvenTwoTrickSettingLine() {
    var seq = List.of(
        "0:DA 1:D3 2:D2 3:D5 4:D4",
        "0:S5 1:JK 2:H5 3:S2 4:H4",
        "1:SK 2:H8 3:S3 4:H6 0:S6",
        "1:S10 2:H9 3:C2 4:C4 0:S8",
        "1:S9 2:D10 3:C6 4:C7 0:SQ",
        "0:SJ 1:S7 2:CJ 3:C3 4:C9",
        "0:H3 1:C5 2:H10 3:HK 4:DJ",
        "3:C10 4:D8 0:SA 1:CK 2:CQ");
    var seats = java.util.stream.IntStream.range(0,5).mapToObj(Seat::new).toList();
    var order = mighty.game.PlayOrder.from(new mighty.game.TableLayout(mighty.game.GameMode.FIVE_PLAYER,seats),
        Set.copyOf(seats));
    var history = new ArrayList<mighty.game.trick.PublicTrick>();
    for (String row : seq) {
      var cards=Arrays.stream(row.split(" ")).map(x -> p(Integer.parseInt(x.substring(0,1)),
          x.substring(2))).toList();
      var number = new mighty.game.TrickNumber(history.size()+1);
      var winner = mighty.game.rule.Rules.currentWinner(mighty.model.Trump.NO_TRUMP, number,cards)
          .orElseThrow().seat();
      history.add(new mighty.game.trick.PublicTrick(number,cards,winner));
    }
    var v = mighty.game.observation.ObservationFactory.create(seats.get(4),
        new mighty.game.observation.NonDeclarerInfo(CardParser.parseList("DK D9")),
        new mighty.game.bidding.Bid(16,mighty.model.Trump.NO_TRUMP),
        new mighty.game.friend.CardFriend(mighty.model.Joker.INSTANCE),
        new mighty.game.observation.Context(order,seats.get(0),
            new mighty.game.friend.RevealedFriend(seats.get(1)),history),
        List.of(p(0,"D7"),p(1,"C8"),p(2,"HJ"),p(3,"H2")));
    var f = new PlayFacts(v);
    var forecasts = OppositionFutureForecast.inspect(v,f,f.legalActions());
    var keep = forecasts.stream().filter(x -> x.action().equals(play("D9"))).findFirst().orElseThrow();
    var take = forecasts.stream().filter(x -> x.action().equals(play("DK"))).findFirst().orElseThrow();
    assertEquals(1,keep.now().guaranteedPoints());
    assertEquals(List.of(play("DK").card()), keep.securedLater());
    assertFalse(keep.guaranteesSetNow());
    assertTrue(keep.guaranteesSetWithinHorizon());
    assertTrue(take.guaranteesSetNow());
    var baseline = new PlayDecision(play("D9"),"baseline");
    assertSame(baseline, OppositionFutureForecast.improve(v,f,f.legalActions(),baseline));
  }
}
