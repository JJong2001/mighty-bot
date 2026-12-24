package mighty.ai.preparation;

import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import mighty.data.CardParser;
import mighty.game.Seat;
import mighty.game.bidding.Bid;
import mighty.game.observation.DiscardView;
import mighty.game.rule.Rules;
import mighty.model.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

class DiscardResourceTest {
  static java.util.stream.Stream<String> hands() throws java.io.IOException {
    return DiscardRefactorCompatibilityTest.snapshots()
        .filter(row -> row.split("[|]")[3].equals("286"));
  }

  @ParameterizedTest
  @MethodSource("hands")
  void completeSearchKeepsAllTriplesAndProtectsControl(String row) {
    var fields = row.split("[|]");
    var trump = Trump.valueOf(fields[0]);
    var hand = CardParser.parseList(fields[2]);
    var view = new DiscardView(new Seat(0), new Bid(Integer.parseInt(fields[1]), trump), hand);
    var candidates = new DiscardCandidates().ranked(view);
    Set<Set<Card>> seen = new HashSet<>();
    for (var candidate : candidates) {
      var burial = Set.copyOf(candidate.cards());
      assertEquals(3, burial.size());
      assertTrue(hand.containsAll(burial));
      assertTrue(seen.add(burial));
    }
    assertEquals(286, seen.size());
    var chosen = new RuleDiscardPolicy().choose(view);
    assertTrue(seen.contains(Set.copyOf(chosen)));
    assertFalse(chosen.contains(Rules.mighty(trump)));
    assertFalse(chosen.contains(Joker.INSTANCE));
    var guard = TrumpDiscardGuard.from(trump, Arrays.stream(Suit.values())
        .map(s -> DiscardLine.analyze(s, trump, hand, List.of())).toList());
    assertTrue(guard.allows(chosen));
    var emergency = DiscardPlanExplorer.emergencyDiscard(trump, hand);
    assertTrue(guard.allows(emergency));
    assertFalse(emergency.contains(Rules.mighty(trump)));
    assertFalse(emergency.contains(Joker.INSTANCE));
    assertTrue(seen.contains(Set.copyOf(emergency)));
    var lines = Arrays.stream(Suit.values())
        .map(s -> DiscardLine.analyze(s, trump, hand, List.of())).toList();
    if (lines.stream().filter(l -> !trump.matches(l.suit())).mapToInt(DiscardLine::loose).sum() >= 3) {
      for (var line : lines) {
        assertTrue(Collections.disjoint(emergency, line.held().subList(0, line.tops())));
      }
    }
    var shortlist = new RuleDiscardPolicy().ranked(view, 8);
    assertEquals(8, shortlist.size());
    var unique = new HashSet<Set<Card>>();
    for (var option : shortlist) {
      assertTrue(seen.contains(Set.copyOf(option)));
      assertTrue(unique.add(Set.copyOf(option)));
      assertFalse(option.contains(Rules.mighty(trump)));
      assertFalse(option.contains(Joker.INSTANCE));
    }
    assertTrue(unique.contains(Set.copyOf(chosen)));
  }
}
