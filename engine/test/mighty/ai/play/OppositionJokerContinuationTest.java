package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import mighty.data.CardParser;
import mighty.game.GameMode;
import mighty.game.GamePhase;
import mighty.game.Seat;
import mighty.game.TableLayout;
import mighty.game.action.Action;
import mighty.game.bidding.Bid;
import mighty.game.bidding.BiddingResult;
import mighty.game.deal.DeckFactory;
import mighty.game.friend.CardFriend;
import mighty.game.friend.UnrevealedFriend;
import mighty.game.round.RoundSettlement;
import mighty.game.round.RoundState;
import mighty.game.PlayOrder;
import mighty.game.trick.PublicPlay;
import mighty.model.Card;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;

class OppositionJokerContinuationTest {
  private static final Trump TRUMP = Trump.HEART;
  private static final Seat DECLARER = new Seat(0);
  private static final Seat JOKER_SEAT = new Seat(4);
  private static final List<Seat> SEATS = java.util.stream.IntStream.range(0, 5)
      .mapToObj(Seat::new).toList();
  private static final PlayOrder ORDER =
      PlayOrder.from(new TableLayout(GameMode.FIVE_PLAYER, SEATS), java.util.Set.copyOf(SEATS));
  private static final RulePlayPolicy POLICY = new RulePlayPolicy();

  @Test
  void keepsJokerForLoadedTrickInsteadOfSavingAnExposedPointTrump() {
    var trump = Trump.DIAMOND;
    var opening = row(1, trump, p(0, "S7"), p(1, "S4"), p(2, "SJ"), p(3, "S6"), p(4, "SQ"));
    var turn = view(1, 0, trump, 17, "H9 H7 JK C3 H2 C5 H4 HQ D10", "",
        new CardFriend(card("SA")), UnrevealedFriend.INSTANCE, List.of(opening),
        List.of(p(4, "D3"), p(0, "D6")));
    var traces = new ArrayList<TurnTrace>();
    var choice = POLICY.recommend(turn, traces::add);
    assertEquals(card("D10"), choice.action().card());
    assertTrue(traces.get(0).revisions().stream()
        .anyMatch(r -> r.stage().equals("야당 조커 공통 배분 결과")));
  }

  @Test
  void oneOutlierCannotOverrideTheUsualPlay() {
    var comparison = new HonorGambleTrial.OppositionComparison();
    comparison.spend.laterTrumps = 3;
    for (int i = 0; i < 7; i++) comparison.add(true, true, 0, 1);
    assertFalse(comparison.justifiesChange(true));
    comparison.add(true, true, 0, -1);
    assertTrue(comparison.justifiesChange(true));
    comparison.hold.laterJoker = 5;
    assertFalse(comparison.justifiesChange(true));

    var outlier = new HonorGambleTrial.OppositionComparison();
    outlier.spend.laterTrumps = 3;
    for (int i = 0; i < 7; i++) outlier.add(true, true, 0, i < 3 ? -1 : 0);
    outlier.add(true, true, 0, 7);
    assertFalse(outlier.justifiesChange(true));
  }

  @Test
  void repeatedContractStopsHavePriorityOverRawPoints() {
    var comparison = new HonorGambleTrial.OppositionComparison();
    for (int i = 0; i < 8; i++) comparison.add(i >= 2, true, -1, -1);
    assertTrue(comparison.justifiesChange(true));
    assertFalse(HonorGambleTrial.survivesBestPair(1, 1));
    assertTrue(HonorGambleTrial.survivesBestPair(2, 1));
  }

  @Test
  void ordinaryTrumpAndJokerHavePairedSettlements() {
    for (String trumps : List.of("HA HQ", "HJ H8 H5")) {
      for (boolean voidShown : List.of(true, false)) {
        var prefix = List.of(p(0, "C2"), p(1, "SA"), p(2, "C3"), p(3, "C4"), p(4, "C5"),
            p(1, "DA"), p(2, "D6"), p(3, "D7"), p(4, "D8"), p(0, voidShown ? "C6" : "D4"),
            p(1, trumps.equals("HA HQ") ? "H7" : "HK"), p(2, "H2"), p(3, "H3"));
        var mine = CardParser.parseList(trumps + (trumps.equals("HA HQ")
            ? " JK D10 C7 S2 S3 S4" : voidShown ? " JK DK C7 S2 S3" : " JK D10 C7 S2 S3"));
        var position = compatibleDeal(prefix, mine, voidShown);
        var baseline = current(position, 17);
        var shown = baseline.currentView();
        var traces = new ArrayList<TurnTrace>();
        long before = System.nanoTime();
        var selection = POLICY.recommend(shown, traces::add);
        long elapsed = System.nanoTime() - before;
        var follow = p(4, trumps.equals("HA HQ") ? "HQ" : "H5").action();
        assertTrue(new PlayFacts(shown).legalActions().contains(follow));
        assertTrue(new PlayFacts(shown).legalActions().contains(p(4, "JK").action()));
        System.out.printf("%s void=%b selected=%s ms=%.2f %s %s%n", trumps, voidShown,
            selection.action(), elapsed / 1_000_000.0, traces.get(0).branch(), traces.get(0).revisions());
        var ordinary = replay(position, 17, follow);
        var joker = replay(position, 17, p(4, "JK").action());
        assertEquals(10, ordinary.history().size());
        assertEquals(10, joker.history().size());
        if (trumps.equals("HA HQ")) {
          assertEquals(card("HQ"), selection.action().card());
          assertEquals(card("D10"), joker.history().get(3).cards().get(0).action().card());
          assertEquals(new Seat(voidShown ? 1 : 0), joker.history().get(3).winner());
        } else if (voidShown) {
          assertEquals(card("JK"), selection.action().card());
          assertEquals(card("DK"), joker.history().get(3).cards().get(0).action().card());
          assertEquals(JOKER_SEAT, joker.history().get(3).winner());
          assertEquals(JOKER_SEAT, joker.history().get(9).winner());
          // Both lines now exploit later defense opportunities. The Joker line
          // must still win more points, rather than preserve a stale exact margin.
          assertTrue(joker.result().orElseThrow().oppositionPoints()
              > ordinary.result().orElseThrow().oppositionPoints());
        }
      }
    }
  }

  @Test
  void usesTheLastJokerAtTheFailureLine() {
    var position = lastJokerPosition();
    var original = current(position, 13);
    int lost = original.history().stream().filter(row -> row.winner().index() >= 2)
        .mapToInt(row -> row.points()).sum();
    int contract = 19 - lost;
    assertTrue(contract >= 13 && contract < 20);
    var ordinary = p(4, "C8").action();
    var joker = p(4, "JK").action();
    var waiting = current(position, contract);
    var facts = new PlayFacts(waiting.currentView());
    assertEquals(1, facts.trickPoints());
    assertEquals(ordinary, POLICY.recommend(waiting.currentView(), trace ->
        System.out.println("hold last joker: " + trace.branch() + " " + trace.revisions())).action());
    var atFailureLine = current(position, contract + 1).currentView();
    assertTrue(new PlayFacts(atFailureLine).legalActions().contains(ordinary));
    mighty.testing.PolicyOracleProbe.verify("OPP-03 ignore immediate failure line",
        POLICY.recommend(atFailureLine).action(), ordinary, action -> assertEquals(joker, action));
    var feederPrefix = new ArrayList<>(position.prefix());
    feederPrefix.addAll(List.of(p(4, "C8"), p(0, "HA"), p(1, "D2")));
    var feeder = current(new Position(position.hands(), position.buried(), feederPrefix), contract);
    var feedTrace = new ArrayList<TurnTrace>();
    var feed = POLICY.recommend(feeder.currentView(), feedTrace::add);
    System.out.println("feeder=" + feed + " " + feedTrace.get(0).revisions());
    assertEquals(card("DQ"), feed.action().card());
    var deferred = replay(position, contract, ordinary);
    var immediate = replay(position, contract, joker);
    assertTrue(immediate.result().orElseThrow().succeeded());
    assertFalse(deferred.result().orElseThrow().succeeded());
    var next = deferred.history().get(8);
    assertEquals(JOKER_SEAT, next.winner());
    assertTrue(next.points() >= 2);
    var latePrefix = new ArrayList<>(position.prefix());
    latePrefix.add(new PublicPlay(JOKER_SEAT, ordinary));
    latePrefix.addAll(next.cards().subList(0, 4));
    var alreadyLoaded = current(new Position(position.hands(), position.buried(), latePrefix), contract);
    assertEquals(joker, POLICY.recommend(alreadyLoaded.currentView()).action());
  }

  @Test
  void reportsTheCostAndFrequencyOfPairedComparisons() {
    int candidates = 0;
    int comparisons = 0;
    int turns = 0;
    for (int seed = 1; seed <= 16; seed++) {
      var pack = new ArrayList<>(DeckFactory.create());
      Collections.shuffle(pack, new Random(seed));
      Collections.swap(pack, pack.indexOf(card("SA")), 10);
      var hands = new LinkedHashMap<Seat, List<Card>>();
      for (var seat : SEATS) {
        hands.put(seat, List.copyOf(pack.subList(seat.index() * 10, seat.index() * 10 + 10)));
      }
      var round = current(new Position(hands, List.copyOf(pack.subList(50, 53)), List.of()), 16);
      while (round.phase() == GamePhase.PLAY) {
        var view = round.currentView();
        turns++;
        var action = POLICY.chooseForContractTrial(view);
        if (view.role() == mighty.game.Role.OPPOSITION && view.hand().contains(card("JK"))
            && !view.trick().isEmpty()) {
          candidates++;
          List<TurnTrace> traces = new ArrayList<>();
          action = POLICY.recommend(view, traces::add).action();
          for (var comparison : traces.get(0).revisions()) {
            if (comparison.stage().equals("야당 조커 공통 배분 결과")) {
              comparisons++;
              System.out.println("natural seed " + seed + " " + view.trickNumber() + " " + comparison);
            }
          }
        }
        round.play(new PublicPlay(view.self(), action));
      }
    }
    assertEquals(800, turns);
    System.out.printf("natural fixed-contract turns=%d joker follow turns=%d comparisons=%d%n",
        turns, candidates, comparisons);
  }

  private static Position lastJokerPosition() {
    // 공개 순서를 끝까지 정상적으로 재현할 수 있는 고정 배분입니다.
    var hands = new LinkedHashMap<Seat, List<Card>>();
    var codes = List.of("C10 HA HK SJ H4 H3 H10 S7 C7 H6",
        "C2 D2 D6 H9 S6 SA S5 D5 D8 H7", "C4 DQ D4 CA S10 HJ CQ H2 DJ CJ",
        "C6 D3 D7 D10 H8 SQ S9 HQ D9 C5", "C8 S2 JK DK H5 C9 CK SK DA S8");
    for (var seat : SEATS) hands.put(seat, CardParser.parseList(codes.get(seat.index())));
    return new Position(hands, CardParser.parseList("C3 S3 S4"), List.of(
        p(0, "C7"), p(1, "SA"), p(2, "CQ"), p(3, "C5"), p(4, "CK"),
        p(1, "S5"), p(2, "S10"), p(3, "SQ"), p(4, "S8"), p(0, "SJ"),
        p(3, "S9"), p(4, "SK"), p(0, "S7"), p(1, "S6"), p(2, "H2"),
        p(2, "HJ"), p(3, "HQ"), p(4, "H5"), p(0, "H4"), p(1, "H7"),
        p(3, "D9"), p(4, "DA"), p(0, "H6"), p(1, "D8"), p(2, "DJ"),
        p(0, "H10"), p(1, "H9"), p(2, "CJ"), p(3, "H8"), p(4, "C9"),
        p(0, "H3"), p(1, "D5"), p(2, "CA"), p(3, "D10"), p(4, "DK"),
        p(0, "C10"), p(1, "C2"), p(2, "C4"), p(3, "C6")));
  }

  private record Position(Map<Seat, List<Card>> hands, List<Card> buried, List<PublicPlay> prefix) {}

  private static RoundState current(Position position, int bid) {
    var round = RoundState.start(ORDER, new BiddingResult(DECLARER, new Bid(bid, TRUMP)),
        position.hands(), position.buried(), List.of());
    round.takeKitty(DECLARER);
    round.discard(DECLARER, position.buried());
    round.chooseFriend(DECLARER, new CardFriend(card("SA")));
    position.prefix().forEach(round::play);
    return round;
  }

  private static Position compatibleDeal(List<PublicPlay> prefix, List<Card> mine, boolean voidShown) {
    var random = new Random(2907);
    var known = new LinkedHashMap<Seat, List<Card>>();
    for (var seat : SEATS) {
      var hand = new ArrayList<Card>();
      prefix.stream().filter(play -> play.seat().equals(seat))
          .forEach(play -> hand.add(play.action().card()));
      if (seat.equals(JOKER_SEAT)) hand.addAll(mine);
      if (seat.equals(DECLARER)) hand.add(card(voidShown ?
          (mine.contains(card("HA")) ? "HK" : "H6") : "DK"));
      known.put(seat, hand);
    }
    var buried = CardParser.parseList("C8 C9 S5");
    var pool = new ArrayList<>(DeckFactory.create());
    known.values().forEach(pool::removeAll);
    pool.removeAll(buried);
    for (int attempt = 0; attempt < 3000; attempt++) {
      Collections.shuffle(pool, random);
      var hands = new LinkedHashMap<Seat, List<Card>>();
      var rest = new ArrayList<>(pool);
      for (var seat : SEATS) {
        var hand = new ArrayList<>(known.get(seat));
        if (seat.equals(DECLARER) && voidShown) {
          var eligible = rest.stream()
              .filter(c -> c instanceof mighty.model.StandardCard s
                  && s.suit() != mighty.model.Suit.DIAMOND)
              .limit(10 - hand.size()).toList();
          hand.addAll(eligible);
          rest.removeAll(eligible);
        } else {
          while (hand.size() < 10) hand.add(rest.remove(0));
        }
        hands.put(seat, hand);
      }
      var position = new Position(hands, buried, prefix);
      try {
        current(position, 17);
        return position;
      } catch (IllegalArgumentException incompatible) {
        // 이 공개 수순을 법적으로 따를 수 있는 배분만 재생합니다.
      }
    }
    throw new AssertionError("missing complete compatible allocation");
  }

  private static RoundState replay(Position position, int bid, Action forced) {
    var round = current(position, bid);
    var actor = round.currentView().self();
    round.play(new PublicPlay(actor, forced));
    while (round.phase() == GamePhase.PLAY) {
      var view = round.currentView();
      round.play(new PublicPlay(view.self(), POLICY.recommend(view).action()));
    }
    var result = round.result().orElseThrow();
    var balances = new LinkedHashMap<Seat, Integer>();
    for (var seat : SEATS) balances.put(seat, 40);
    int chips = RoundSettlement.settle(result, false, balances, 0, new Random(7)).net(actor);
    System.out.printf("forced=%s opposition=%d success=%b chips=%+d history=%s%n",
        forced, result.oppositionPoints(), result.succeeded(), chips,
        round.history().subList(position.prefix().size() / 5, round.history().size()));
    return round;
  }
}
