package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.IntStream;
import mighty.data.CardParser;
import mighty.game.GameMode;
import mighty.game.PlayOrder;
import mighty.game.Seat;
import mighty.game.TableLayout;
import mighty.game.bidding.Bid;
import mighty.game.bidding.BiddingResult;
import mighty.game.friend.CardFriend;
import mighty.game.observation.View;
import mighty.game.round.RoundState;
import mighty.game.trick.PublicPlay;
import mighty.model.Card;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;

class OppositionRuffFailureLineTest {
  private static final List<Seat> SEATS = IntStream.range(0, 5).mapToObj(Seat::new).toList();
  private static final Seat DECLARER = SEATS.get(0);
  private static final Trump TRUMP = Trump.HEART;
  private static final PlayOrder ORDER =
      PlayOrder.from(new TableLayout(GameMode.FIVE_PLAYER, SEATS), Set.copyOf(SEATS));
  private static final RulePlayPolicy POLICY = new RulePlayPolicy();

  @Test
  void keepsLosingLowTrumpWhenAFreeSideDiscardIsAvailable() {
    var history = List.of(
        row(1, TRUMP, p(0, "C9"), p(1, "CA"), p(2, "C3"), p(3, "C4"), p(4, "D2")),
        row(2, TRUMP, p(1, "D3"), p(2, "D4"), p(3, "D5"), p(4, "D6"), p(0, "DA")));
    var view = view(4, 0, TRUMP, 18, "HA H2 H3 H5 H6 H7 H8 S7", "",
        new CardFriend(card("C4")), new mighty.game.friend.RevealedFriend(SEATS.get(3)), history,
        List.of(p(0, "C2"), p(1, "HK"), p(2, "S5"), p(3, "C5")));
    var facts = new PlayFacts(view);
    assertTrue(facts.allyRuffWinning());
    assertTrue(facts.isSecured(facts.currentWinner().orElseThrow()));
    var candidates = mighty.ai.play.opposition.OppositionStrategy.followCandidates(
        view, facts, facts.legalActions());
    assertTrue(candidates.stream().anyMatch(a -> a.card().equals(card("S7"))));
    assertTrue(candidates.stream().noneMatch(a -> a.card().equals(card("H2"))));
    assertTrue(candidates.contains(traced("secured higher allied ruff / free discard", view).action()));
  }

  @Test
  void leavesAceForAnotherTrickWhenTheAlliedLowRuffHasTheEmptyTrick() {
    var history = List.of(
        row(1, TRUMP, p(0, "C9"), p(1, "CA"), p(2, "C3"), p(3, "C4"), p(4, "D2")),
        row(2, TRUMP, p(1, "D3"), p(2, "D4"), p(3, "D5"), p(4, "D6"), p(0, "DA")));
    var view = view(4, 0, TRUMP, 18, "HA H3 H2 H5 H6 H7 H8 H9", "",
        new CardFriend(card("C4")), new mighty.game.friend.RevealedFriend(SEATS.get(3)), history,
        List.of(p(0, "C2"), p(1, "H4"), p(2, "S5"), p(3, "C5")));
    var played = traced("ace / empty secured trick", view).action().card();
    assertTrue(java.util.Set.of(card("H2"), card("H3")).contains(played),
        () -> "Expected H2 or H3, got " + played);
  }

  @Test
  void supportingPointCountsTheWinningTrumpItself() {
    var position = pairedPosition();
    var feed = at(position.hands(), position.buried(), position.bid(), position.prefix());
    var view = feed.currentView();
    var facts = new PlayFacts(view);
    assertTrue(facts.allyRuffWinning());
    assertFalse(facts.locations().mustHoldAny(SEATS.get(4),
        List.of(card("HA"), card("HK"), card("HQ"), card("HJ"), card("HT"))));
    assertEquals(card("DJ"), traced("feeder / point ruff", view).action().card());

    feed.play(p(2, "DJ"));
    feed.play(p(3, "C5"));
    var take = traced("ace owner / one point on table", feed.currentView());
    assertEquals(card("HA"), take.action().card());
    feed.play(p(4, "HA"));
    var won = feed.history().get(feed.history().size() - 1);
    assertEquals(SEATS.get(4), won.winner());
    assertEquals(2, won.points());

    var lowFeed = at(position.hands(), position.buried(), position.bid(), position.prefix());
    lowFeed.play(p(2, "S5"));
    lowFeed.play(p(3, "C5"));
    var hold = traced("ace owner / no point on table", lowFeed.currentView());
    assertEquals(card("H3"), hold.action().card());
    lowFeed.play(p(4, "H3"));
    var empty = lowFeed.history().get(lowFeed.history().size() - 1);
    assertEquals(SEATS.get(1), empty.winner());
    assertEquals(0, empty.points());
    assertTrue(lowFeed.currentView().context().history().stream()
        .flatMap(trick -> trick.cards().stream()).noneMatch(play -> play.action().card().equals(card("HA"))));

    var spendAceInEmpty = at(position.hands(), position.buried(), position.bid(), position.prefix());
    List.of(p(2, "S5"), p(3, "C5"), p(4, "HA")).forEach(spendAceInEmpty::play);
    var onePoint = spendAceInEmpty.history().get(spendAceInEmpty.history().size() - 1);
    assertEquals(SEATS.get(4), onePoint.winner());
    assertEquals(1, onePoint.points());

    var nonPointRuff = at(position.hands(), position.buried(), position.bid(), position.prefix());
    nonPointRuff.play(p(2, "DJ"));
    nonPointRuff.play(p(3, "C5"));
    nonPointRuff.play(p(4, "H9"));
    var lowWin = nonPointRuff.history().get(nonPointRuff.history().size() - 1);
    assertEquals(SEATS.get(4), lowWin.winner());
    assertEquals(1, lowWin.points());
  }

  private record Position(Map<Seat, List<Card>> hands, List<Card> buried, int bid, List<PublicPlay> prefix) {}

  private static Position pairedPosition() {
    var rows = List.of(
        List.of(p(0, "C9"), p(1, "C8"), p(2, "C7"), p(3, "SA"), p(4, "JK")),
        List.of(p(3, "H2"), p(4, "H5"), p(0, "D3"), p(1, "H6"), p(2, "S2")),
        List.of(p(1, "H7"), p(2, "S3"), p(3, "C3"), p(4, "H8"), p(0, "D4")),
        List.of(p(4, "D5"), p(0, "DA"), p(1, "D6"), p(2, "D7"), p(3, "D8")),
        List.of(p(0, "D9"), p(1, "DK"), p(2, "D2"), p(3, "DQ"), p(4, "D10")),
        List.of(p(1, "CK"), p(2, "CQ"), p(3, "CA"), p(4, "SK"), p(0, "C10")),
        List.of(p(3, "S9"), p(4, "SJ"), p(0, "SQ"), p(1, "S8"), p(2, "S10")));
    var reserve = List.of("C2 C4 S7", "H4 HK HQ", "DJ S5 S4", "C5 C6 CJ", "HA H3 H9")
        .stream().map(CardParser::parseList).toList();
    var prefix = new ArrayList<PublicPlay>();
    rows.forEach(prefix::addAll);
    var hands = new LinkedHashMap<Seat, List<Card>>();
    for (var seat : SEATS) {
      var cards = new ArrayList<>(reserve.get(seat.index()));
      prefix.stream().filter(play -> play.seat().equals(seat)).forEach(play -> cards.add(play.action().card()));
      hands.put(seat, cards);
    }
    prefix.addAll(List.of(p(0, "C2"), p(1, "H4")));
    return new Position(hands, CardParser.parseList("H10 HJ S6"), 16, prefix);
  }

  private static RoundState at(Map<Seat, List<Card>> hands, List<Card> buried, int bid, List<PublicPlay> prefix) {
    var round = RoundState.start(ORDER, new BiddingResult(DECLARER, new Bid(bid, TRUMP)), hands, buried, List.of());
    round.takeKitty(DECLARER);
    round.discard(DECLARER, buried);
    round.chooseFriend(DECLARER, new CardFriend(card("SA")));
    prefix.forEach(round::play);
    return round;
  }

  private static PlayDecision traced(String label, View view) {
    var decision = POLICY.recommend(view, trace -> System.out.println(label + " " + trace.selected()
        + " " + trace.branch() + " " + trace.revisions()));
    assertTrue(new PlayFacts(view).legalActions().contains(decision.action()));
    return decision;
  }
}
