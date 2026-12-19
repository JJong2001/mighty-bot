package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import java.util.stream.IntStream;
import mighty.data.CardParser;
import mighty.game.*;
import mighty.game.bidding.*;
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
    var trump = Trump.SPADE;
    var first = row(1, trump, p(0,"CA"), p(1,"C2"), p(2,"C3"), p(3,"C4"), p(4,"C5"));
    compare(new Tape(71, new Bid(15, Trump.CLUB), new Bid(17, trump), new CardFriend(card("C5")),
        List.of("CA D2 SA S3 S4 S5 S6 S7 S8 S9", "C2 DA S10 SJ SQ SK H5 H6 H7 H8",
            "C3 CK CJ C7 C6 HA H2 H3 H4 S2", "C4 H9 H10 HJ HQ HK D3 D4 D5 D6",
            "C5 D7 DJ DQ DK C8 C9 C10 CQ JK"), "D8 D9 D10", List.of(first),
        List.of(p(0,"D2"), p(1,"DA")), "HA", "CJ"));
  }

  @Test
  void compareRow55DrawRemainingTrumpOrDevelopASide() {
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
        "D4 D5 D6", List.of(first, second, third), List.of(), "H9", "D2"));
  }

  private record Tape(int row, Bid award, Bid contract, FriendSelection friend,
      List<String> hands, String buried, List<PublicTrick> history, List<PublicPlay> current,
      String left, String right) {}

  private static RoundState replayRound(Tape tape, List<List<Card>> hands) {
    var deal = new LinkedHashMap<Seat,List<Card>>();
    for (int i=0;i<SEATS.size();i++) deal.put(SEATS.get(i), hands.get(i));
    var kitty = CardParser.parseList(tape.buried());
    var declarer = SEATS.get(0);
    var round = RoundState.start(ORDER, new BiddingResult(declarer, tape.award()), deal, kitty,
        List.of(new PublicBid(declarer, new BidOffer(tape.award()))));
    round.takeKitty(declarer);
    if (!tape.award().equals(tape.contract())) round.reviseContract(declarer, tape.contract());
    round.discard(declarer, kitty);
    round.chooseFriend(declarer, tape.friend());
    tape.history().forEach(tr -> tr.cards().forEach(round::play));
    tape.current().forEach(round::play);
    return round;
  }

  private static void compare(Tape tape) {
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
    for (var swap : candidates) {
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
    assertEquals(LIMIT, samples.size(), "Need the original plus enough legal one-swap neighbors");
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
