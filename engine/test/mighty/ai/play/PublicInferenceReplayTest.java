package mighty.ai.play;

import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
import mighty.ai.evaluation.PreparedRoundEvaluator;
import mighty.game.Seat;
import mighty.game.bidding.Bid;
import mighty.game.deal.DeckFactory;
import mighty.game.friend.CardFriend;
import mighty.game.rule.Rules;
import mighty.game.trick.PublicPlay;
import mighty.model.*;
import org.junit.jupiter.api.Test;

class PublicInferenceReplayTest {
  @Test
  void publicDeductionsRemainCompatibleWithTheActualDeal() {
    int seeds = Integer.parseInt(System.getenv().getOrDefault("MIGHTY_INFERENCE_SEEDS", "2"));
    assertTrue(seeds > 0);
    for (var trump : Trump.values()) {
      for (int seed = 0; seed < seeds; seed++) replay(trump, seed);
    }
  }

  @Test
  void hiddenExchangeCannotChangeThirdLead() {
    for (var trump : Trump.values()) {
      var deck = new ArrayList<>(DeckFactory.create());
      Collections.shuffle(deck, new Random(42));
      var policy = new RulePlayPolicy();
      var first = start(deck, trump);
      var prefix = new ArrayList<PublicPlay>();
      for (int i = 0; i < 10; i++) {
        var view = first.currentView();
        var play = new PublicPlay(view.self(), policy.choose(view));
        first.play(play);
        prefix.add(play);
      }
      var observer = first.currentView();
      // Preserve every suit length and all special cards during the exchange.
      var available = new EnumMap<Suit, Integer>(Suit.class);
      int left = -1, right = -1;
      for (int i = 10; i < 50; i++) {
        var card = deck.get(i);
        if (i == 10 || i / 10 == observer.self().index()
            || !(card instanceof StandardCard c) || c.equals(Rules.mighty(trump))
            || c.equals(Rules.gun(trump))
            || prefix.stream().anyMatch(p -> p.action().card().equals(card))) continue;
        var previous = available.putIfAbsent(c.suit(), i);
        if (previous != null && previous / 10 != i / 10) {
          left = previous;
          right = i;
          break;
        }
      }
      assertTrue(left >= 0);
      Collections.swap(deck, left, right);
      var second = start(deck, trump);
      prefix.forEach(second::play);
      var other = second.currentView();
      assertEquals(observer, other);
      assertEquals(policy.recommend(observer), new RulePlayPolicy().recommend(other));
      for (var card : List.of(deck.get(left), deck.get(right))) {
        var holders = new PlayFacts(observer).locations().possibleHolders(card);
        assertTrue(holders.containsAll(List.of(new Seat(left / 10), new Seat(right / 10))));
      }
    }
  }

  private mighty.game.round.RoundState start(List<Card> deck, Trump trump) {
    var buried = deck.subList(50, 53);
    var round = PreparedRoundEvaluator.createRound(deck.subList(0, 10),
        new Bid(16, trump), buried, deck.subList(10, 50));
    var declarer = new Seat(0);
    round.takeKitty(declarer);
    round.discard(declarer, buried);
    round.chooseFriend(declarer, new CardFriend(deck.get(10)));
    return round;
  }

  private void replay(Trump trump, int seed) {
    var deck = new ArrayList<>(DeckFactory.create());
    Collections.shuffle(deck, new Random(seed));
    var buried = deck.subList(50, 53);
    var round = PreparedRoundEvaluator.createRound(deck.subList(0, 10),
        new Bid(seed % 2 == 0 ? 16 : 20, trump), buried, deck.subList(10, 50));
    var declarer = new Seat(0);
    round.takeKitty(declarer);
    round.discard(declarer, buried);
    var mighty = Rules.mighty(trump);
    var target = seed % 3 == 0 ? Joker.INSTANCE : seed % 3 == 1 ? mighty : deck.get(20);
    round.chooseFriend(declarer, new CardFriend(
        deck.subList(10, 50).contains(target) ? target : deck.get(10)));

    // Only the oracle sees all hands. Neither inference nor policy receives this map.
    var hands = new LinkedHashMap<Seat, Set<Card>>();
    for (int i = 0; i < 5; i++)
      hands.put(new Seat(i), new HashSet<>(deck.subList(i * 10, i * 10 + 10)));
    var policy = new RulePlayPolicy();
    for (int turn = 0; turn < 50; turn++) {
      var view = round.currentView();
      var locations = new PlayFacts(view).locations();
      var context = trump + " seed=" + seed + " turn=" + turn + " observer=" + view.self();
      assertEquals(hands.get(view.self()), new HashSet<>(view.hand()), context);
      for (var entry : hands.entrySet()) {
        var seat = entry.getKey();
        if (seat.equals(view.self())) continue;
        var hand = entry.getValue();
        for (var card : hand)
          assertTrue(locations.possibleHolders(card).contains(seat),
              () -> context + " excluded " + seat + " " + card);
        for (var card : deck)
          if (locations.guaranteedInHand(seat, card))
            assertTrue(hand.contains(card), () -> context + " false certainty " + seat + " " + card);
        for (var suit : Suit.values()) {
          var range = locations.countRange(seat, suit);
          long actual = hand.stream().filter(c -> c instanceof StandardCard s
              && s.suit() == suit && !c.equals(mighty)).count();
          assertTrue(range.minimum() <= actual && actual <= range.maximum(),
              () -> context + " " + seat + " " + suit + " actual=" + actual + " " + range);
        }
      }
      var action = policy.choose(view);
      round.play(new PublicPlay(view.self(), action));
      assertTrue(hands.get(view.self()).remove(action.card()), context);
    }
    assertTrue(round.result().isPresent());
  }
}
