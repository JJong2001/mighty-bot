package mighty.ai.bidding;

import java.util.*;
import java.util.stream.IntStream;
import mighty.application.round.RoundService;
import mighty.game.*;
import mighty.game.bidding.*;
import mighty.game.deal.*;
import mighty.game.friend.SpecialFriend;
import mighty.game.observation.BiddingView;
import mighty.game.round.*;
import mighty.model.Card;
import mighty.model.Trump;
import static mighty.model.Trump.*;

/** First-offer intervention. Draw zero is the original OpeningBudgetAudit deal. */
public final class OpeningPairReplay {
  private static final List<Seat> SEATS = IntStream.range(0, 5).mapToObj(Seat::new).toList();
  private static final Seat SELF = SEATS.get(0);
  private static final DealParticipants TABLE =
      new DealParticipants(DealFormat.FIVE_PLAYER_OPENING, SEATS);
  private static final PlayOrder ORDER = PlayOrder.from(
      new TableLayout(GameMode.FIVE_PLAYER, SEATS), Set.copyOf(SEATS));
  private record Pair(Trump oldBid, Trump newBid) {}
  private static final Map<Integer, Pair> PICKS = Map.of(
      0, new Pair(DIAMOND, NO_TRUMP), 4, new Pair(DIAMOND, SPADE),
      17, new Pair(NO_TRUMP, HEART), 31, new Pair(HEART, NO_TRUMP),
      78, new Pair(CLUB, NO_TRUMP), 81, new Pair(SPADE, NO_TRUMP));

  public static void main(String[] args) {
    int first = Integer.parseInt(args[0]), end = Integer.parseInt(args[1]);
    var random = new Random(12142026);
    var originals = new TreeMap<Integer, List<Card>>();
    for (int i = 0; i <= 81; i++) {
      var deck = new ArrayList<>(DeckFactory.create());
      Collections.shuffle(deck, random);
      if (PICKS.containsKey(i)) originals.put(i, deck);
    }
    System.out.println("id\tdraw\tpolicy\topen\tchips\tdeclarer\tcontract\tpoints\tbackrun\tmiss\tsoft\thard\thistory");
    for (int draw = first; draw < end; draw++) {
      for (var entry : originals.entrySet()) {
        int id = entry.getKey();
        var deck = new ArrayList<>(entry.getValue());
        if (draw > 0) Collections.shuffle(deck.subList(10, 53), new Random(831211L + id * 10000L + draw));
        for (int j = 0; j < 2; j++) {
          boolean old = (j + draw + id) % 2 == 0;
          var pair = PICKS.get(id);
          play(id, draw, old, old ? pair.oldBid() : pair.newBid(), deck);
        }
      }
    }
  }

  private static void play(int id, int draw, boolean old, Trump opening, List<Card> deck) {
    var ledger = new HashMap<Seat,Integer>();
    SEATS.forEach(s -> ledger.put(s, 40));
    var auction = auction(deck, SELF, ledger, 0, opening, 98230001L + id*100000L + draw*100L);
    var round = auction.round();
    try (var scope = ChipEvaluation.bind(auction.table(), round.declarer());
         var hidden = ChipEvaluation.withDraw(auction.hands(), auction.kitty())) {
      var result = RoundService.strategic().playToEnd(round);
      boolean solo = round.friendSelection().orElseThrow() == SpecialFriend.NONE;
      int chips = auction.table().balances().get(SELF) - 40
          + ChipEvaluation.projection(result, solo, SELF).immediate();
      System.out.printf("%d\t%d\t%s\t%s\t%d\t%d\t%s\t%d\t%b\t%d\t%d\t%d\t%s%n",
          id, draw, old ? "old" : "new", opening, chips, result.declarer().index(),
          result.contract(), result.teamPoints(), result.teamPoints() <= result.contract().points()-10,
          auction.misses(), auction.soft(), auction.hard(), auction.history());
    }
  }

  record Auction(RoundState round, ChipEvaluation.Table table, int misses, int soft, int hard,
                 String history, Map<Seat,List<Card>> hands, List<Card> kitty) {}

  static Auction auction(List<Card> deck, Seat bidder, Map<Seat,Integer> balances, int pot,
                         Trump opening, long redealSeed) {
    var ledger = new HashMap<>(balances);
    int soft = 0, hard = 0;
    var history = new StringBuilder();
    for (int miss = 0; ; miss++) {
      var hands = new HashMap<Seat,List<Card>>();
      for (int k = 0; k < 5; k++) hands.put(SEATS.get(k), List.copyOf(deck.subList(10*k, 10*k+10)));
      var kitty = List.copyOf(deck.subList(50, 53));
      var table = new ChipEvaluation.Table(SEATS, Map.copyOf(ledger), pot);
      var state = BiddingState.start(TABLE, bidder);
      if (miss == 0 && opening != null) state = state.submit(new PublicBid(SELF, new BidOffer(new Bid(15, opening))),
          hands.get(SELF), 40);
      while (!state.isFinished()) {
        var actor = state.currentSeat().orElseThrow();
        try (var scope = ChipEvaluation.bind(table, actor)) {
          var trace = new AuctionDiagnostics();
          var action = new RuleBiddingPolicy().choose(
              new BiddingView(actor, hands.get(actor), ledger.get(actor), state), trace);
          if (trace.stop == AuctionDiagnostics.Stop.EXTRA_LIMIT) soft++;
          if (trace.stop == AuctionDiagnostics.Stop.HARD_LIMIT) hard++;
          state = state.submit(new PublicBid(actor, action), hands.get(actor), ledger.get(actor));
        }
      }
      history.append(state.history());
      if (state.result().orElseThrow() instanceof DealMissResult dm) {
        bidder = dm.declaredBy();
        ledger.merge(bidder, -5, Integer::sum);
        pot += 5;
        deck = new ArrayList<>(DeckFactory.create());
        Collections.shuffle(deck, new Random(redealSeed + miss));
        continue;
      }
      var award = (BiddingResult) state.result().orElseThrow();
      var round = RoundState.start(ORDER, award, hands, kitty, state.history());
      return new Auction(round, table, miss, soft, hard, history.toString(), hands, kitty);
    }
  }
}
