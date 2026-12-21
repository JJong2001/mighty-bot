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

/** Offline matched replay. Experimental switches are leased to the acting seat; clocks apply to the focal response. */
public final class D15B08RReplay {
  private static final List<Seat> SEATS = IntStream.range(0, 5).mapToObj(Seat::new).toList();
  private static Seat ME = SEATS.get(0);
  private static final Seat RIVAL = SEATS.get(1);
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
  private static void mode(String arm, Seat actor) {
    final boolean me = ME.equals(actor);
    final boolean d15=me&&Set.of("C","D","E").contains(arm);
    System.setProperty(NoTrumpRebidPaths.PROPERTY,"false");
    System.setProperty(NoTrumpRebidRevised.PROPERTY,Boolean.toString(me&&!arm.equals("A")));
    System.setProperty(System.getProperty("mighty.study.d15Flag","mighty.experimental.declarerFriendWinnerYield"),Boolean.toString(d15));
    System.setProperty("mighty.experimental.declarerMightyRotation",Boolean.toString(me&&Set.of("D","E").contains(arm)));
    System.setProperty("mighty.experimental.noTrumpDeficitHonorFriend",Boolean.toString(me&&arm.equals("E")));
    System.setProperty("mighty.experimental.friendOrderedFullReturn",Boolean.toString(me&&arm.equals("E")));
    System.setProperty(mighty.ai.preparation.OrderedFullReturnDeclarations.PROPERTY,Boolean.toString(me&&arm.equals("E")));
  }

  private record Choice(BiddingAction move,long ms,AuctionDiagnostics diagnostics) {}
  private static Choice choose(BiddingView view, String arm, int budgetSec) {
    mode(arm, ME);
    long start = System.nanoTime();
    var diagnostics = new AuctionDiagnostics();
    try (var ledger = ChipEvaluation.bind(TABLE, ME)) {
      var move = new RuleBiddingPolicy(java.time.Duration.ofSeconds(budgetSec)).choose(view, diagnostics);
      long elapsed = (System.nanoTime()-start)/1_000_000;
      joinWorker(diagnostics);
      return new Choice(move,elapsed,diagnostics);
    } finally {
      if (workerStopped(diagnostics)) mode("A", ME);
    }
  }
  private static boolean workerStopped(AuctionDiagnostics d) {
    return d.worker == null || !d.worker.isAlive();
  }

  private static void joinWorker(AuctionDiagnostics d) {
    if (d.worker == null) return;
    try {
      d.worker.join(2000);
    } catch (InterruptedException stop) {
      Thread.currentThread().interrupt();
      throw new IllegalStateException(stop);
    }
    if (!workerStopped(d)) throw new IllegalStateException("Bidding worker did not stop");
  }

  private static void replay(long family, long deal, String arm, BiddingAction first,
      Trump rivalSuit, Map<Seat,List<Card>> hands, List<Card> kitty, String userBefore) {
    try {
      runReplay(family,deal,arm,first,rivalSuit,hands,kitty,userBefore);
    } catch (RuntimeException ex) {
      System.out.printf("REPLAY_ERROR\t%d\t%d\t%s\t%s\t%s%n",family,deal,arm,
          ex.getClass().getSimpleName(),String.valueOf(ex.getMessage()).replace('\n',' '));
      System.out.flush();
      throw ex; // Never advance a different profile if a worker could still be using the old one.
    }
  }

  private static void runReplay(long family, long deal, String arm, BiddingAction first,
      Trump rivalSuit, Map<Seat,List<Card>> hands, List<Card> kitty, String userBefore) {
    runReplay(family,deal,arm,first,start(rivalSuit),hands,kitty,userBefore);
  }

  private static void runReplay(long family, long deal, String arm, BiddingAction first,
      BiddingState start, Map<Seat,List<Card>> hands, List<Card> kitty, String userBefore) {
    var state = start.submit(new PublicBid(ME,first),hands.get(ME),40);
    while (!state.isFinished()) {
      var who = state.currentSeat().orElseThrow();
      mode(arm, who);
      var diagnostics = new AuctionDiagnostics();
      try (var ledger = ChipEvaluation.bind(TABLE, who)) {
        var move = POLICY.choose(new BiddingView(who,hands.get(who),40,state), diagnostics);
        joinWorker(diagnostics);
        state = state.submit(new PublicBid(who,move),hands.get(who),40);
      } finally {
        if (workerStopped(diagnostics)) mode("A", ME);
      }
    }
    var award = (BiddingResult)state.result().orElseThrow();
    var round = RoundState.start(ORDER,award,hands,kitty,state.history());
    mode(arm, award.declarer());
    try (var ledger=ChipEvaluation.bind(TABLE,award.declarer());var draw=ChipEvaluation.withDraw(hands,kitty)) {
      if (Set.of("F","KEEP","CONVERT").contains(arm) && award.declarer().equals(ME)
          && award.contract().equals(new Bid(16, Trump.NO_TRUMP)) && !userBefore.equals("-")) {
        if (userBefore.equals("17:D")) round.reviseContract(ME, new Bid(17,Trump.DIAMOND));
        else if (!userBefore.equals("KEEP")) throw new IllegalArgumentException(userBefore);
        round.takeKitty(ME);
      } else {
        SERVICE.advance(round);
      }
      var before = round.contract();
      for (int steps=0;round.phase() != GamePhase.FINISHED;steps++) {
        if (steps>=52) throw new IllegalStateException("excess round steps");
        mode(arm, round.phase()==GamePhase.PLAY && award.declarer().equals(ME) && round.currentView().role().name().equals("FRIEND") ? ME : round.currentSeat().orElseThrow());
        SERVICE.advance(round);
      }
      var end = round.result().orElseThrow();
      var solo = round.friendSelection().orElseThrow() == SpecialFriend.NONE;
      var chips = ChipEvaluation.projection(end,solo,ME);
      int friend = end.friend().map(Seat::index).orElse(-1);
      String role = end.declarer().equals(ME) ? "DECLARER" : friend==ME.index() ? "FRIEND" : "OPPOSITION";
      System.out.printf(Locale.ROOT,"RESULT\t%d\t%d\t%s\t%s\t%d\t%s\t%s\t%s\t%d\t%d\t%d\t%d%n",
          family,deal,arm,action(first),award.declarer().index(),bid(award.contract()),bid(before),
          bid(end.contract()),end.teamPoints(),chips.immediate(),chips.nominal(),friend);
      System.out.printf("PATH\t%d\t%d\t%s\t%s\t%b\t%b%n",family,deal,arm,round.contractHistory(),end.succeeded(),end.teamPoints()<=end.contract().points()-10);
      System.out.printf("ROLE\t%d\t%d\t%s\t%s\t%s\t%s%n",family,deal,arm,role,round.friendSelection().orElseThrow(),round.history().isEmpty() ? "-" : round.history().get(0).cards().get(0).action().card().toCode());
      System.out.flush();
    } finally {
      mode("A", ME);
    }
  }

  private static String cardList(List<Card> cards) {
    return cards.stream().map(Card::toCode).sorted()
        .collect(java.util.stream.Collectors.joining(","));
  }

  /** Select fixed independent hand/deal families before any policy result is inspected. */
  private static void generate(int perGroup) {
    var counts = new LinkedHashMap<String,Integer>();
    var archive = new ArrayList<String>();
    var study = new ArrayList<String>();
    for (long seed = 92100000L; seed < 92600000L && study.size() < perGroup*8; seed++) {
      var deck = new ArrayList<>(DeckFactory.create());
      Collections.shuffle(deck,new Random(seed));
      var layout = hands(deck);
      var ourCards = layout.get(ME);
      var ours = BiddingHand.from(ourCards);
      var theirs = BiddingHand.from(layout.get(RIVAL));
      var legalRivals = Arrays.stream(Trump.values()).filter(t -> t != Trump.NO_TRUMP)
          .filter(t -> new FirstBidPolicy(theirs).genuine(new Bid(16,t)) ||
              ContestedSuitAuction.plausiblePressure(theirs,new Bid(15,Trump.NO_TRUMP),new Bid(16,t)))
          .toList();
      if (legalRivals.isEmpty() || !ours.hasMighty(Trump.NO_TRUMP)) continue;
      var rival = legalRivals.get((int)(seed%legalRivals.size()));
      var ordered = Arrays.stream(Suit.values()).sorted(Comparator.comparingInt(
          (Suit v)->ours.ordinaryHolding(v,Trump.NO_TRUMP).size()).reversed()).toList();
      var main = ordered.get(0);
      var mainHolding = ours.ordinaryHolding(main,Trump.NO_TRUMP);
      boolean extraAce = ordered.stream().skip(1).anyMatch(x ->
          ours.ordinaryHolding(x,Trump.NO_TRUMP).contains(Rank.ACE));
      var rivalSuit=Suit.valueOf(rival.name());
      var rivalHolding=ours.ordinaryHolding(rivalSuit,Trump.NO_TRUMP);
      var groups = new ArrayList<String>();
      if (ours.hasJoker()) {
        if (extraAce) groups.add("BOTH_SIDE_A");
        if (!extraAce && mainHolding.contains(Rank.ACE)) groups.add("BOTH_MAIN_A");
        if (mainHolding.size()>=5 && ours.ordinaryTopRunLength(main,Trump.NO_TRUMP)>=2)
          groups.add("STRONG_NT");
      } else if (mainHolding.size()>=5 && mainHolding.contains(Rank.ACE)) {
        if (mainHolding.contains(Rank.KING)) groups.add("MIGHTY_AK");
        if (!mainHolding.contains(Rank.KING) && mainHolding.contains(Rank.QUEEN)) groups.add("MIGHTY_AQ");
      }
      if (rivalHolding.size()==0 && !ourCards.stream().anyMatch(c -> c instanceof StandardCard sc && sc.suit()==rivalSuit))
        groups.add("VOID");
      if (main==rivalSuit && mainHolding.size()>=4) groups.add("MAIN_CLASH");
      if (rivalHolding.size()>=2 && ours.hasMighty(rival)) groups.add("FRIEND_SUPPORT");
      var assigned = groups.stream().filter(g->counts.getOrDefault(g,0)<perGroup)
          .min(Comparator.comparingInt(g->counts.getOrDefault(g,0))).orElse(null);
      if (assigned==null) continue;
      int sequence=counts.merge(assigned,1,Integer::sum);
      String id=assigned+sequence, r="16"+rival.name().charAt(0);
      archive.add(seed+"\t"+r+"\t"+ourCards.toString().replace(",",""));
      study.add(id+"\t"+seed+"\t-\t-\t-\t-\t"+(ours.hasJoker()?"O":"X")+"\t"+r+"\t-\t-");
    }
    if (study.size()!=perGroup*8) throw new IllegalStateException(counts.toString());
    archive.forEach(row->System.out.println("ARCHIVE\t"+row));
    study.forEach(row->System.out.println("STUDY\t"+row));
  }

  public static void main(String[] args) throws Exception {
    if (args[0].equals("--generate")) { generate(Integer.parseInt(args[1])); return; }
    if (args[0].equals("--natural17")) {
      // S05 unforced opening path, archived base game #17. No forced passes beyond
      // the actual public prefix or assumed hidden opponent cards in decision views.
      long seed = 74251017L;
      var random=new Random(seed);
      ME=SEATS.get(random.nextInt(5));
      var deck=new ArrayList<>(DeckFactory.create()); Collections.shuffle(deck,random);
      if (ME.index()!=1) throw new IllegalStateException("S05 source seat changed");
      var state = BiddingState.start(new DealParticipants(DealFormat.FIVE_PLAYER_OPENING,SEATS),ME);
      state = state.submit(new PublicBid(ME,offer(15,Trump.NO_TRUMP)));
      for (int i=2;i<=4;i++) state = state.submit(new PublicBid(SEATS.get(i),BidPass.INSTANCE));
      state = state.submit(new PublicBid(SEATS.get(0),offer(16,Trump.CLUB)));
      var layout=hands(deck);
      var kitty=List.copyOf(deck.subList(50,53));
      var view=new BiddingView(ME,layout.get(ME),40,state);
      int time=Integer.parseInt(args[1]);
      var choices=new LinkedHashMap<String,BiddingAction>();
      for (var arm : List.of(args[2].split(","))) {
        var choice=choose(view,arm,time); choices.put(arm,choice.move());
        var d=choice.diagnostics();
        System.out.printf("DECISION\tNATURAL17\t%d\t%d\t%s\t%s\t%d\t%s\t%s\t%s\t%s\t%s%n",
          seed,time,arm,action(choice.move()),choice.ms(),d.stop,d.choice,d.counts,d.baseline,d.additional);
      }
      if (!Boolean.getBoolean("mighty.study.d15b08rDecideOnly")) {
        System.out.printf("DEAL\t%d\t%d\ts05-natural\t%s%n",seed,seed,kitty);
        for (var arm : choices.entrySet())
          runReplay(seed,seed,arm.getKey(),arm.getValue(),state,layout,kitty,"-");
      }
      return;
    }
    var startingRows = new HashMap<Long,String[]>();
    for (String row : Files.readAllLines(Path.of(args[0]))) {
      var f = row.split("\t"); startingRows.put(Long.valueOf(f[0]),f);
    }
    int fresh = Integer.parseInt(args[2]), budget = Integer.parseInt(args[3]);
    var arms = List.of(args[4].split(","));
    if (!Set.of("A","B","C","D","E","F","P0","KEEP","CONVERT","DIRECT").containsAll(arms)) throw new IllegalArgumentException(args[4]);
    var wanted = Set.of(args[5].split(","));
    var recorded = new HashMap<String,String[]>();
    if (args.length>6) for (var line : Files.readAllLines(Path.of(args[6]))) {
      var fields=line.split("\t",-1);
      if (fields[0].equals("DECISION")) recorded.put(fields[2]+":"+fields[3]+":"+fields[4],fields);
    }
    String output = System.getProperty("mighty.study.d15b08rOutput");
    if (output != null) System.setOut(new java.io.PrintStream(output, java.nio.charset.StandardCharsets.UTF_8));
    boolean decideOnly = Boolean.getBoolean("mighty.study.d15b08rDecideOnly");
    for (String row : Files.readAllLines(Path.of(args[1]))) {
      var f = row.split("\t"); String id = f[0]; long seed = Long.parseLong(f[1]);
      if (!wanted.contains("*") && !wanted.contains(id)) continue;
      var archived = Objects.requireNonNull(startingRows.get(seed));
      Trump rival = suit(archived[1].substring(2));
      if (!archived[1].equals(f[7])) throw new IllegalStateException("rival suit mismatch " + row);
      var exact = new ArrayList<>(DeckFactory.create());
      Collections.shuffle(exact,new Random(seed));
      var original = hands(exact).get(ME);
      if (!original.toString().replace(",", "").equals(archived[2])) throw new IllegalStateException(archived[2]);
      var described = new TreeSet<String>();
      for (int suit = 0; suit < 4; suit++) {
        for (char rank : f[2+suit].toCharArray())
          if (rank!='-') described.add(""+ "SDHC".charAt(suit) + (rank=='T' ? "10":rank));
      }
      if (f[6].equals("O")) described.add("JK");
      var actual = cardList(original);
      System.out.printf("SOURCE\t%s\t%d\t%s\t%s\t%s\t%s%n",id,seed,f[7],actual,
          cardList(exact.subList(50,53)),f[8].equals("-") ? "HOLDOUT": actual.equals(String.join(",",described)) ? "MATCH": "DIFF:"+described);
      if (Boolean.getBoolean("mighty.study.d15b08rSourcesOnly")) continue;
      var view = new BiddingView(ME,original,40,start(rival));
      var choices = new LinkedHashMap<String,BiddingAction>();
      for (int a=0;a<arms.size();a++) {
        var arm = arms.get((a + (Math.floorMod(id.hashCode(),arms.size())))%arms.size());
        if (arm.equals("P0")) { choices.put(arm,BidPass.INSTANCE); continue; }
        if (arm.equals("KEEP") || arm.equals("CONVERT")) {
          choices.put(arm,offer(16,Trump.NO_TRUMP)); continue;
        }
        if (arm.equals("DIRECT")) { choices.put(arm,offer(17,Trump.DIAMOND)); continue; }
        if (arm.equals("F")) {
          if (f[8].equals("-")) continue;
          choices.put(arm,switch (f[8]) {
            case "PASS" -> BidPass.INSTANCE;
            case "16:NT" -> offer(16,Trump.NO_TRUMP);
            case "17:D" -> offer(17,Trump.DIAMOND);
            default -> throw new IllegalArgumentException(f[8]);
          });
          continue;
        }
        var prior=recorded.get(seed+":"+budget+":"+arm);
        if (prior!=null) {
          var tokens=prior[5].split(":");
          var move=tokens[0].equals("PASS") ? BidPass.INSTANCE :
              offer(Integer.parseInt(tokens[0]),Trump.valueOf(tokens[1]));
          choices.put(arm,move);
          System.out.println("ARCHIVED_"+String.join("\t",prior));
          continue;
        }
        var choice = choose(view,arm,budget);
        choices.put(arm,choice.move());
        var d=choice.diagnostics();
        System.out.printf("DECISION\t%s\t%d\t%d\t%s\t%s\t%d\t%s\t%s\t%s\t%s\t%s%n",
            id,seed,budget,arm,action(choice.move()),choice.ms(),d.stop,d.choice,d.counts,d.baseline,d.additional);
        System.out.flush();
      }
      if (decideOnly) continue;
      for (int i=-1;i<fresh;i++) {
        long deal = i<0 ? seed : 85100000L + (seed-17000000L)*256 + i;
        var cards = exact;
        if (i>=0) {
          var rng = new Random(deal);
          var rest = new ArrayList<>(DeckFactory.create()); rest.removeAll(original);
          boolean accepted=false;
          for (int j=0;j<50000;j++) {
            Collections.shuffle(rest,rng);
            var rivalHand = BiddingHand.from(rest.subList(0,10));
            if (new FirstBidPolicy(rivalHand).genuine(offer(16,rival).bid())
                || ContestedSuitAuction.plausiblePressure(rivalHand,offer(15,Trump.NO_TRUMP).bid(),
                    offer(16,rival).bid())) { accepted=true; break; }
          }
          if (!accepted) {
            System.out.printf("DRAW_FAILED\t%d\t%d%n",seed,deal);
            continue;
          }
          cards = new ArrayList<>(original); cards.addAll(rest);
        }
        var layout = hands(cards);
        var kitty = cards.subList(50,53);
        System.out.printf("DEAL\t%d\t%d\t%s\t%s%n",seed,deal,i<0?"archived-exact":"new-plausibility-conditioned",kitty);
        var ordered=new ArrayList<>(choices.entrySet());
        Collections.rotate(ordered,(i+1) % Math.max(1,ordered.size()));
        for (var arm:ordered) replay(seed,deal,arm.getKey(),arm.getValue(),rival,layout,kitty,switch (arm.getKey()) { case "KEEP" -> "KEEP"; case "CONVERT" -> "17:D"; default -> f[9]; });
      }
    }
  }
}
