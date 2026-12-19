package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import java.util.stream.IntStream;
import mighty.data.CardParser;
import mighty.game.*;
import mighty.game.bidding.*;
import mighty.game.deal.DeckFactory;
import mighty.game.friend.*;
import mighty.game.round.*;
import mighty.game.trick.*;
import mighty.model.*;
import org.junit.jupiter.api.Test;

/** Bounded diagnostic for archived red tests. Not a universal action or EV oracle. */
class PendingStrategyCounterfactualTest {
  private static final List<Seat> SEATS = IntStream.range(0, 5).mapToObj(Seat::new).toList();
  private static final PlayOrder ORDER = PlayOrder.from(new TableLayout(GameMode.FIVE_PLAYER, SEATS), Set.copyOf(SEATS));
  private static final int LIMIT = 16;

  @Test
  void compareRow50LetRevealedJokerFriendLeadOrTakeWithQueen() {
    var trump = Trump.SPADE;
    var bid = new Bid(16, trump);
    var first = row(1, trump, p(0,"DA"), p(1,"D3"), p(2,"D4"), p(3,"D5"), p(4,"D6"));
    var second = row(2, trump, p(0,"H2"), p(1,"JK"), p(2,"CJ"), p(3,"H3"), p(4,"H4"));
    compare(new Tape(50, bid, bid, new CardFriend(Joker.INSTANCE),
        List.of("DA H2 CQ CK C2 S2 S3 S4 H5 D2", "D3 JK C10 HA H6 H7 H8 H9 H10 HJ",
            "D4 CJ C6 SA S5 S6 S7 S8 S9 S10", "D5 H3 C7 HQ HK SJ SQ SK D7 DJ",
            "D6 H4 C8 DQ DK CA C3 C4 C5 C9"), "D8 D9 D10", List.of(first, second),
        List.of(p(1,"C10"), p(2,"C6"), p(3,"C7"), p(4,"C8")), "C2", "CQ"));
  }

  @Test
  void compareRow71SaveClubDefenseOrFeedItsJack() {
    compareRow71SaveClubDefenseOrFeedItsJack(false);
  }

  private void compareRow71SaveClubDefenseOrFeedItsJack(boolean wide) {
    var trump = Trump.SPADE;
    var first = row(1, trump, p(0,"CA"), p(1,"C2"), p(2,"C3"), p(3,"C4"), p(4,"C5"));
    compare(new Tape(71, new Bid(15, Trump.CLUB), new Bid(17, trump), new CardFriend(card("C5")),
        List.of("CA D2 SA S3 S4 S5 S6 S7 S8 S9", "C2 DA S10 SJ SQ SK H5 H6 H7 H8",
            "C3 CK CJ C7 C6 HA H2 H3 H4 S2", "C4 H9 H10 HJ HQ HK D3 D4 D5 D6",
            "C5 D7 DJ DQ DK C8 C9 C10 CQ JK"), "D8 D9 D10", List.of(first),
        List.of(p(0,"D2"), p(1,"DA")), "HA", "CJ"), wide);
  }

  @Test
  void compareRow55DrawRemainingTrumpOrDevelopASide() {
    compareRow55DrawRemainingTrumpOrDevelopASide(false);
  }

  private void compareRow55DrawRemainingTrumpOrDevelopASide(boolean wide) {
    var trump = Trump.HEART;
    var bid = new Bid(16, trump);
    var first = row(1, trump, p(0,"C2"), p(1,"CK"), p(2,"C3"), p(3,"C4"), p(4,"C5"));
    var second = row(2, trump, p(1,"H2"), p(2,"H3"), p(3,"H4"), p(4,"H5"), p(0,"HA"));
    var third = row(3, trump, p(0,"HK"), p(1,"H6"), p(2,"HQ"), p(3,"HJ"), p(4,"H10"));
    compare(new Tape(55, bid, bid, new CardFriend(card("SA")), List.of("C2 HA HK H8 H9 D2 D3 S2 S3 C6",
            "CK H2 H6 H7 SA S4 S5 S6 S7 S8",
            "C3 H3 HQ S9 S10 SJ SQ SK DA D7",
            "C4 H4 HJ D8 D9 D10 DJ DQ DK CA",
            "C5 H5 H10 C7 C8 C9 C10 CJ CQ JK"),
        "D4 D5 D6", List.of(first, second, third), List.of(), "H9", "D2"), wide);
  }

  @Test
  void compareArchivedLastSeatRuffsOnLegalResidualDeals() {
    compareRuff(83, "S3 S5 S10", "SJ", "S3", "S10");
    compareRuff(84, "S8 S9 SQ", "SK", "S8", "SQ");
    compareRuff(85, "S2 S4 SK", "SA", "S2", "SK");
  }

  @Test
  void compareSavingMightyWithASecuredFinalSeatRuff() {
    var trump = Trump.CLUB;
    var bid = new Bid(17, trump);
    // Rotate the archived seats so the 17C declarer is seat zero.
    // This preserves all relative play positions, the acting hand and four plays.
    var current = List.of(p(0, "H2"), p(1, "HA"), p(2, "H3"), p(3, "HQ"));
    var known = new String[]{"H2 CA CK C10 C9 C7 C6 C4 D2 D3", "HA", "H3", "HQ",
        "C5 CQ C8 DJ D7 D10 SA JK S2 D4"};
    compare(new Tape(34, bid, bid, new CardFriend(card("SA")),
        completeHands(known, "H4 D5 S3"), "H4 D5 S3", List.of(), current, "C5", "SA",
        List.of(new PublicBid(new Seat(2), new BidOffer(new Bid(13, Trump.SPADE))),
            new PublicBid(new Seat(3), new BidOffer(new Bid(15, Trump.SPADE))),
            new PublicBid(new Seat(4), new BidOffer(new Bid(16, Trump.DIAMOND))),
            new PublicBid(new Seat(0), new BidOffer(bid)),
            new PublicBid(new Seat(1), BidPass.INSTANCE), new PublicBid(new Seat(2), BidPass.INSTANCE),
            new PublicBid(new Seat(3), BidPass.INSTANCE), new PublicBid(new Seat(4), BidPass.INSTANCE))), true);
  }

  @Test
  void compareCoveringAnAlreadyWinningRevealedFriendOnTheReturn() {
    var trump = Trump.NO_TRUMP;
    var bid = new Bid(20, trump);
    var first = row(1, trump, p(0,"HA"), p(1,"H2"), p(2,"H3"), p(3,"H4"), p(4,"H5"));
    var second = row(2, trump, p(0,"D2"), p(1,"JK"), p(2,"DA"), p(3,"DQ"), p(4,"D10"));
    var history = List.of(first, second);
    var current = List.of(p(1,"D8"), p(2,"D3"), p(3,"D4"), p(4,"D5"));
    var known = new String[]{"DK DJ D6 D7 D9 SA HK C8", "", "", "", ""};
    history.forEach(tr -> appendKnown(known, tr.cards()));
    appendKnown(known,current);
    var buried = "C9 C10 CJ";
    compare(new Tape(80, bid, bid, new CardFriend(Joker.INSTANCE), completeHands(known, buried),
        buried, history, current, "D6", "DK"), true);
  }

  @Test
  void compareKeepingDiamondLengthAfterADiamondAwardBecomesNoTrump() {
    var trump = Trump.NO_TRUMP;
    var award = new Bid(16, Trump.DIAMOND);
    var bid = new Bid(17, trump);
    var first = row(1, trump, p(0,"D10"), p(1,"D2"), p(2,"D3"), p(3,"D4"), p(4,"D5"));
    var current = List.of(p(0,"CA"));
    var known = new String[]{"DK DQ DJ D9 D8", "DA D6 D7 HA HK HQ HJ SK SQ", "", "", ""};
    appendKnown(known,first.cards());
    appendKnown(known,current);
    var buried = "H2 H3 C2";
    compare(new Tape(66, award, bid, new CardFriend(card("SA")), completeHands(known, buried),
        buried, List.of(first), current, "D6", "SQ"), true);
  }
  private static void compareRuff(int id, String own, String blocker, String low, String point) {
    var trump = Trump.SPADE;
    var bid = new Bid(16, trump);
    var spades = new ArrayList<>(List.of("SA", "SK", "SQ", "SJ", "S10", "S9", "S8",
        "S7", "S6", "S5", "S4", "S3", "S2"));
    spades.removeAll(List.of(own.split(" ")));
    spades.remove(blocker);
    var history = List.of(
        row(1, trump, p(0,"DA"), p(1,"D2"), p(2,"D6"), p(3,"D7"), p(4,"D8")),
        row(2, trump, new PublicPlay(new Seat(0), new mighty.game.action.JokerLead(Suit.SPADE)),
            p(1,spades.get(5)), p(2,spades.get(6)), p(3,spades.get(7)), p(4,spades.get(8))),
        row(3, trump, p(0,spades.get(0)), p(1,spades.get(1)), p(2,spades.get(2)),
            p(3,spades.get(3)), p(4,spades.get(4))),
        row(4, trump, p(0,"DK"), p(1,"D9"), p(2,"D10"), p(3,"DJ"), p(4,"DQ")),
        row(5, trump, p(0,"HQ"), p(1,"H2"), p(2,"H3"), p(3,"H6"), p(4,"H7")),
        row(6, trump, p(0,"CK"), p(1,"C6"), p(2,"C7"), p(3,"C8"), p(4,"C9")),
        row(7, trump, p(0,"C2"), p(1,"CA"), p(2,"C3"), p(3,"C4"), p(4,"C5")));
    var current = List.of(p(1,"HA"), p(2,"HK"), p(3,"H4"), p(4,"H5"));
    var held = new String[]{own, blocker, "", "", ""};
    for (var tr : history) appendKnown(held, tr.cards());
    appendKnown(held, current);
    var buried = "D3 D4 D5";
    compare(new Tape(id, bid, bid, SpecialFriend.NONE, completeHands(held, buried),
        buried, history, current, point, low), true);
  }

  private static void appendKnown(String[] held, List<PublicPlay> plays) {
    for (var play : plays) {
      int seat = play.seat().index();
      held[seat] = (held[seat] + " " + play.action().card().toCode()).trim();
    }
  }

  private static List<String> completeHands(String[] known, String buried) {
    var pool = new ArrayList<>(DeckFactory.create());
    pool.removeAll(CardParser.parseList(buried));
    var hands = Arrays.stream(known).map(s -> s.isBlank() ? new ArrayList<Card>()
        : new ArrayList<>(CardParser.parseList(s))).toList();
    hands.forEach(hand -> hand.forEach(card -> assertTrue(pool.remove(card))));
    for (var hand : hands) while (hand.size() < 10) hand.add(pool.remove(0));
    assertTrue(pool.isEmpty());
    return hands.stream().map(hand -> String.join(" ", hand.stream().map(Card::toCode).toList())).toList();
  }

  @Test
  void independentlyShuffleHiddenDealsForArchivedTrumpAndSideDefense() {
    compareRow71SaveClubDefenseOrFeedItsJack(true);
    compareRow55DrawRemainingTrumpOrDevelopASide(true);
  }
  private record Tape(int row, Bid award, Bid contract, FriendSelection friend,
      List<String> hands, String buried, List<PublicTrick> history, List<PublicPlay> current,
      String left, String right, List<PublicBid> auction) {
    Tape(int row, Bid award, Bid contract, FriendSelection friend, List<String> hands, String buried,
        List<PublicTrick> history, List<PublicPlay> current, String left, String right) {
      this(row, award, contract, friend, hands, buried, history, current, left, right,
          List.of(new PublicBid(SEATS.get(0), new BidOffer(award))));
    }
  }

  private static RoundState replayRound(Tape tape, List<List<Card>> hands) {
    var deal = new LinkedHashMap<Seat,List<Card>>();
    for (int i=0;i<SEATS.size();i++) deal.put(SEATS.get(i), hands.get(i));
    var kitty = CardParser.parseList(tape.buried());
    var declarer = SEATS.get(0);
    var round = RoundState.start(ORDER, new BiddingResult(declarer, tape.award()), deal, kitty,
        tape.auction());
    round.takeKitty(declarer);
    if (!tape.award().equals(tape.contract())) round.reviseContract(declarer, tape.contract());
    round.discard(declarer, kitty);
    round.chooseFriend(declarer, tape.friend());
    tape.history().forEach(tr -> tr.cards().forEach(round::play));
    tape.current().forEach(round::play);
    return round;
  }

  private static void compare(Tape tape) {
    compare(tape, false);
  }

  private static void compare(Tape tape, boolean wide) {
    List<List<Card>> original = tape.hands().stream().map(CardParser::parseList).toList();
    var reference = replayRound(tape, original).currentView();
    var actor = reference.self();
    var played = new HashSet<Card>(reference.played());
    for (var play : tape.current()) played.add(play.action().card());
    var samples = new ArrayList<List<List<Card>>>();
    samples.add(original);
    record Swap(int first, int second, int x, int y) {}
    var candidates = new ArrayList<Swap>();
    for (int a=0;a<5;a++) for (int b=a+1;b<5;b++) {
      if (a==actor.index() || b==actor.index()) continue;
      for (int x=0;x<10;x++) for (int y=0;y<10;y++)
        if (!played.contains(original.get(a).get(x)) && !played.contains(original.get(b).get(y)))
          candidates.add(new Swap(a,b,x,y));
    }
    Collections.shuffle(candidates, new Random(20261220L + tape.row()));
    if (!wide) for (var swap : candidates) {
      var changed = original.stream().map(ArrayList<Card>::new).toList();
      var old = changed.get(swap.first()).set(swap.x(), changed.get(swap.second()).get(swap.y()));
      changed.get(swap.second()).set(swap.y(), old);
      List<List<Card>> sample = changed.stream().map(List::copyOf).toList();
      try {
        var probe = replayRound(tape, sample);
        if (probe.history().equals(tape.history()) && probe.currentView().equals(reference)) samples.add(sample);
      } catch (IllegalArgumentException rejectedByPublicTape) {
        // A different hidden hand cannot be compared if it could not legally reproduce the public tape.
      }
      if (samples.size() == LIMIT) break;
    }
    if (wide) {
      var random = new Random(987201L + tape.row());
      var variable = new ArrayList<Card>();
      var fixed = original.stream().map(ArrayList<Card>::new).toList();
      for (int seat = 0; seat < 5; seat++) {
        if (seat == actor.index()) continue;
        var hand = fixed.get(seat);
        hand.removeIf(card -> {
          if (played.contains(card)) return false;
          variable.add(card);
          return true;
        });
      }
      // Reject assignments that cannot reproduce the whole prefix or public observation.
      // Independent seeded reshuffles are not restricted to nearby one-card swaps.
      var unique = new HashSet<List<List<Card>>>();
      unique.add(original.stream().map(h -> h.stream().sorted(Comparator.comparing(Card::toCode)).toList()).toList());
      samples.clear();
      for (int attempt = 0; attempt < 20_000 && samples.size() < 32; attempt++) {
        Collections.shuffle(variable, random);
        int from = 0;
        var proposed = fixed.stream().map(ArrayList<Card>::new).toList();
        for (int seat = 0; seat < 5; seat++) {
          var hand = proposed.get(seat);
          int take = 10 - hand.size();
          hand.addAll(variable.subList(from, from + take));
          from += take;
        }
        List<List<Card>> sample = proposed.stream()
            .map(h -> h.stream().sorted(Comparator.comparing(Card::toCode)).toList()).toList();
        if (!unique.add(sample)) continue;
        try {
          var probe = replayRound(tape, sample);
          var observed = probe.currentView();
          // Card order does not disclose any information about the holding.
          var sortedReference = reference.hand().stream().sorted(Comparator.comparing(Card::toCode)).toList();
          if (probe.history().equals(tape.history())
              && observed.self().equals(reference.self())
              && observed.role() == reference.role()
              && observed.context().friendStatus().equals(reference.context().friendStatus())
              && observed.hand().stream().sorted(Comparator.comparing(Card::toCode)).toList()
                  .equals(sortedReference)) samples.add(sample);
        } catch (IllegalArgumentException rejectedByPublicTape) {
          // The hidden allocation is incompatible with follow-suit or another rule.
        }
      }
    }
    assertEquals(wide ? 32 : LIMIT, samples.size(), "Need a full legal paired sample for row " + tape.row());
    int better=0, equal=0, worse=0, sum=0, reserveComparisonTies=0;
    var policy = new RulePlayPolicy();
    for (var sample : samples) {
      int left=finish(tape, sample, actor, policy, tape.left());
      int right=finish(tape, sample, actor, policy, tape.right());
      if (tape.row()==50 && left==finish(tape, sample, actor, policy, "CK")) reserveComparisonTies++;
      int diff=left-right;
      sum+=diff;
      if (diff>0) better++; else if (diff<0) worse++; else equal++;
    }
    System.out.printf("AUDIT_PAIR row=%d left=%s right=%s pairs=%d better=%d equal=%d worse=%d total-chip-difference=%d%n",
        tape.row(), tape.left(), tape.right(), samples.size(), better, equal, worse, sum);
    if (tape.row()==50) System.out.println("AUDIT_PAIR row=50 left=C2 right=CK ties="+reserveComparisonTies);
  }

  private static int finish(Tape tape, List<List<Card>> sample, Seat actor, RulePlayPolicy policy, String move) {
    var round=replayRound(tape,sample);
    var view=round.currentView();
    var forced=p(actor.index(),move);
    assertTrue(new PlayFacts(view).legalActions().contains(forced.action()));
    round.play(forced);
    while (round.phase()==GamePhase.PLAY) {
      view=round.currentView();
      var selection=policy.choose(view);
      assertTrue(new PlayFacts(view).legalActions().contains(selection));
      round.play(new PublicPlay(view.self(),selection));
    }
    assertEquals(10,round.history().size());
    var chips=new LinkedHashMap<Seat,Integer>();
    SEATS.forEach(s->chips.put(s,40));
    return RoundSettlement.settle(round.result().orElseThrow(),false,chips,0,new Random(2026)).net(actor);
  }
}
