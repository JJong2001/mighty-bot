package mighty.ai.bidding;

import java.nio.file.*;
import java.util.*;
import java.util.stream.IntStream;
import mighty.application.round.RoundService;
import mighty.game.*;
import mighty.game.bidding.*;
import mighty.game.deal.*;
import mighty.game.friend.SpecialFriend;
import mighty.game.observation.BiddingView;
import mighty.game.round.*;
import mighty.model.*;

/** Offline matched replay. B08 is enabled only at the focal seat. */
public final class RebidPathsReplay {
  private static final List<Seat> SEATS = IntStream.range(0, 5).mapToObj(Seat::new).toList();
  private static final Seat ME = SEATS.get(0), RIVAL = SEATS.get(1);
  private static final ChipEvaluation.Table TABLE = new ChipEvaluation.Table(SEATS,
      Map.of(SEATS.get(0),40,SEATS.get(1),40,SEATS.get(2),40,SEATS.get(3),40,SEATS.get(4),40),0);
  private static final PlayOrder ORDER = PlayOrder.from(
      new TableLayout(GameMode.FIVE_PLAYER, SEATS), Set.copyOf(SEATS));
  private static final RuleBiddingPolicy POLICY = new RuleBiddingPolicy();
  private static final RoundService SERVICE = RoundService.strategic();

  private static BidOffer offer(int n, Trump suit) { return new BidOffer(new Bid(n,suit)); }
  private static Trump suit(String code) {
    return Arrays.stream(Trump.values()).filter(t -> t.name().startsWith(code)).findFirst().orElseThrow();
  }
  private static String action(BiddingAction move) {
    return move instanceof BidOffer entry ? entry.bid().points()+":"+entry.bid().trump() : "PASS";
  }
  private static String bid(Bid bid) { return bid.points()+":"+bid.trump(); }
  private static Map<Seat,List<Card>> hands(List<Card> cards) {
    var hands = new LinkedHashMap<Seat,List<Card>>();
    for (int i = 0; i < 5; i++) hands.put(SEATS.get(i),List.copyOf(cards.subList(i*10,(i+1)*10)));
    return hands;
  }
  private static BiddingState start(Trump rivalSuit) {
    var state = BiddingState.start(new DealParticipants(DealFormat.FIVE_PLAYER_OPENING, SEATS), ME);
    state = state.submit(new PublicBid(ME, offer(15, Trump.NO_TRUMP)));
    state = state.submit(new PublicBid(RIVAL, offer(16, rivalSuit)));
    for (int i=2;i<5;i++) state=state.submit(new PublicBid(SEATS.get(i),BidPass.INSTANCE));
    return state;
  }
  private static void mode(boolean active) {
    System.setProperty(NoTrumpRebidPaths.PROPERTY, Boolean.toString(active));
  }
  private record Choice(BiddingAction move,long ms,AuctionDiagnostics diagnostics) {}
  private static Choice choose(BiddingView view, boolean active) {
    mode(active);
    long start = System.nanoTime();
    var diagnostics = new AuctionDiagnostics();
    try (var ledger = ChipEvaluation.bind(TABLE, ME)) {
      var move = POLICY.choose(view, diagnostics);
      long elapsed = (System.nanoTime()-start)/1_000_000;
      // The flag is VM-wide; do not let a cancelled worker see the next arm's flag.
      if (diagnostics.worker != null) {
        try {
          diagnostics.worker.join(2000);
        } catch (InterruptedException stop) {
          Thread.currentThread().interrupt();
          throw new IllegalStateException(stop);
        }
        if (diagnostics.worker.isAlive()) throw new IllegalStateException("Bidding worker did not stop");
      }
      return new Choice(move,elapsed,diagnostics);
    } finally {
      mode(false);
    }
  }

  private static void replay(long family, long deal, String arm, BiddingAction first,
      boolean active, Trump rivalSuit, Map<Seat,List<Card>> hands, List<Card> kitty) {
    var state = start(rivalSuit).submit(new PublicBid(ME,first),hands.get(ME),40);
    while (!state.isFinished()) {
      var who = state.currentSeat().orElseThrow();
      mode(active && who.equals(ME));
      try (var ledger = ChipEvaluation.bind(TABLE, who)) {
        var move = POLICY.choose(new BiddingView(who,hands.get(who),40,state));
        state = state.submit(new PublicBid(who,move),hands.get(who),40);
      } finally {
        mode(false);
      }
    }
    var award = (BiddingResult)state.result().orElseThrow();
    var round = RoundState.start(ORDER,award,hands,kitty,state.history());
    mode(active && award.declarer().equals(ME));
    try (var ledger=ChipEvaluation.bind(TABLE,award.declarer());var draw=ChipEvaluation.withDraw(hands,kitty)) {
      SERVICE.advance(round);
      var before = round.contract();
      var end = SERVICE.playToEnd(round);
      var solo = round.friendSelection().orElseThrow() == SpecialFriend.NONE;
      var chips = ChipEvaluation.projection(end,solo,ME);
      int friend = end.friend().map(Seat::index).orElse(-1);
      System.out.printf(Locale.ROOT,"RESULT\t%d\t%d\t%s\t%s\t%d\t%s\t%s\t%s\t%d\t%d\t%d\t%d%n",
          family,deal,arm,action(first),award.declarer().index(),bid(award.contract()),bid(before),
          bid(end.contract()),end.teamPoints(),chips.immediate(),chips.nominal(),friend);
    } finally {
      mode(false);
    }
  }

  public static void main(String[] args) throws Exception {
    int fresh = Integer.parseInt(args[1]);
    String output = System.getProperty("mighty.study.rebidOutput");
    if (output != null) System.setOut(new java.io.PrintStream(output, java.nio.charset.StandardCharsets.UTF_8));
    for (String row : Files.readAllLines(Path.of(args[0]))) {
      if (row.isBlank()) continue;
      var f = row.split("\t");
      long seed = Long.parseLong(f[0]);
      if (args.length > 2 && !Arrays.asList(args[2].split(",")).contains(f[0])) continue;
      Trump rival = suit(f[1].substring(2));
      var exact = new ArrayList<>(DeckFactory.create());
      Collections.shuffle(exact,new Random(seed));
      var original = hands(exact).get(ME);
      if (!original.toString().replace(",", "").equals(f[2])) throw new IllegalStateException(row);
      var view = new BiddingView(ME,original,40,start(rival));
      var legal = LegalBiddingActions.bidAndPassActions(view.bidding()).stream()
          .filter(BidOffer.class::isInstance).map(BidOffer.class::cast).toList();
      var h = BiddingHand.from(original);
      var prior = RuleBiddingPolicy.defenseOffers(view,h,EarlyAuctionPlan.assess(h),legal);
      var direct = NoTrumpRebidPaths.offers(h,legal,prior).stream()
          .filter(o -> o.bid().points()==17 && o.bid().trump()!=Trump.NO_TRUMP).findFirst();
      if (direct.isEmpty()) {
        direct = ContestedSuitAuction.raiseOffers(view,h,view.bidding().highestBid().orElseThrow(),legal)
            .stream().filter(o -> o.bid().points()==17 && o.bid().trump()!=Trump.NO_TRUMP).findFirst();
      }
      var off = choose(view,false);
      var on = choose(view,true);
      System.out.printf("DECISION\t%d\t%s\t%s\t%d\t%d\t%s\t%s\t%s\t%s%n",
          seed,action(off.move()),action(on.move()),off.ms(),on.ms(),off.diagnostics().stop,
          on.diagnostics().stop,off.diagnostics().baseline,on.diagnostics().baseline);
      for (int i=-1;i<fresh;i++) {
        long deal = i < 0 ? seed : 62000000L + (seed-17000000L)*256 + i;
        var cards = exact;
        if (i >= 0) {
          var rng=new Random(deal);
          var rest=new ArrayList<>(DeckFactory.create()); rest.removeAll(original);
          // Independent allocations constrained by the existing natural 16-suit
          // plausible-pressure screen. Not samples taken from the decision bank.
          boolean accepted=false;
          for (int j=0;j<50000;j++) {
            Collections.shuffle(rest,rng);
            var theirHand=BiddingHand.from(rest.subList(0,10));
            if (new FirstBidPolicy(theirHand).genuine(offer(16,rival).bid())
                || ContestedSuitAuction.plausiblePressure(theirHand,offer(15,Trump.NO_TRUMP).bid(),
                    offer(16,rival).bid())) { accepted=true; break; }
          }
          if (!accepted) throw new IllegalStateException("No plausible draw "+seed);
          cards = new ArrayList<>(original); cards.addAll(rest);
        }
        var layout = hands(cards);
        var kitty = cards.subList(50,53);
        var actionsOff = new LinkedHashMap<String,BiddingAction>();
        actionsOff.put("A",off.move());
        actionsOff.put("C",BidPass.INSTANCE);
        actionsOff.put("D",offer(16,Trump.NO_TRUMP));
        direct.ifPresent(o -> actionsOff.put("E",o));
        var done = new HashSet<BiddingAction>();
        for (var arm : actionsOff.entrySet()) {
          if (done.add(arm.getValue()))
            replay(seed,deal,arm.getKey(),arm.getValue(),false,rival,layout,kitty);
        }
        if (on.move() instanceof BidOffer)
          replay(seed,deal,"B",on.move(),true,rival,layout,kitty);
      }
    }
  }
}