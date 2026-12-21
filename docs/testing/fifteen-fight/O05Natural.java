package mighty.ai.bidding;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import mighty.ai.AiPolicies;
import mighty.application.bidding.BiddingService;
import mighty.application.round.RoundService;
import mighty.data.CardParser;
import mighty.game.*;
import mighty.game.bidding.*;
import mighty.game.deal.*;
import mighty.game.friend.*;
import mighty.game.observation.*;
import mighty.game.round.*;
import mighty.model.*;

/** Harvest autonomous rounds without experimental opposition changes, replay fixed preparations. */
public final class O05Natural {
  static final List<Seat> SEATS = IntStream.range(0,5).mapToObj(Seat::new).toList();
  static final PlayOrder ORDER = PlayOrder.from(
      new TableLayout(GameMode.FIVE_PLAYER,SEATS),Set.copyOf(SEATS));
  static final ChipEvaluation.Table TABLE = new ChipEvaluation.Table(SEATS,
      SEATS.stream().collect(Collectors.toMap(s->s,s->40)),0);
  static final RoundService SERVICE = RoundService.strategic();
  static final BiddingService BIDDING = new BiddingService(AiPolicies.current().bidding());
  static final String[] ARMS={"A","B","C","D","E"};
  static final String[] PROPERTIES={"mighty.experimental.oppositionSuitSharing",
      "mighty.experimental.oppositionDefenseDeadline","mighty.experimental.oppositionResidualSuit"};
  static final long BASE=210729681L;
  record Deal(Map<Seat,List<Card>> hands,List<Card> kitty) {}
  record Prep(long seed, BiddingResult award, List<PublicBid> publicBids, Bid beforeKitty,
      List<Bid> fromDiscard, List<Bid> atFriend, List<Card> buried, FriendSelection named,
      Optional<StandardCard> opening, Optional<StandardCard> second, Optional<Suit> tossMain) {
    Bid finalBid() {
      if (!atFriend.isEmpty()) return atFriend.get(atFriend.size()-1);
      return fromDiscard.isEmpty()?beforeKitty:fromDiscard.get(fromDiscard.size()-1);
    }
  }
  record Outcome(RoundResult result,List<Integer> chips,List<String> actions,long nanos) {}

  static void arm(int a) {
    System.setProperty(PROPERTIES[0],Boolean.toString(a!=0));
    System.setProperty(PROPERTIES[1],Boolean.toString(a==2||a==4));
    System.setProperty(PROPERTIES[2],Boolean.toString(a==3||a==4));
  }
  static Deal deal(long seed) {
    var d = new ArrayList<>(DeckFactory.create());
    Collections.shuffle(d,new Random(seed));
    var hands = new LinkedHashMap<Seat,List<Card>>();
    for(int j=0;j<5;j++)hands.put(SEATS.get(j),List.copyOf(d.subList(j*10,j*10+10)));
    return new Deal(Map.copyOf(hands),List.copyOf(d.subList(50,53)));
  }
  static void harvest(int offset,int count) {
    arm(0);
    for(int i=offset;i<offset+count;i++) {
      long seed=BASE+i, start=System.nanoTime();
      try {
        System.out.printf("ENTER\t%d%n",seed);
        var d=deal(seed);
        String prefilter=System.getProperty("mighty.study.o05.strongNtScreen","");
        if(!prefilter.isEmpty() && d.hands().values().stream().noneMatch(h -> {
          var prior=new FirstBidPolicy(BiddingHand.from(h));
          return prefilter.equals("independent") ? prior.hasIndependentBasicBid(new Bid(16,Trump.NO_TRUMP))
              : prior.genuine(new Bid(Integer.parseInt(prefilter),Trump.NO_TRUMP));
        })) {
          System.out.printf("PREFILTER\t%d%n",seed);continue;
        }
        var b=BiddingState.start(new DealParticipants(DealFormat.FIVE_PLAYER_OPENING,SEATS),
            SEATS.get(i%5));
        while(!b.isFinished()) {
          var who=b.currentSeat().orElseThrow();
          try(var ledger=ChipEvaluation.bind(TABLE,who)) {
            b=BIDDING.playTurn(new BiddingView(who,d.hands().get(who),40,b));
          }
        }
        if(!(b.result().orElseThrow() instanceof BiddingResult award)) {
          System.out.printf("SCR\t%d\t%s\t-\t%d%n",seed,b.result().orElseThrow(),elapsed(start));continue;
        }
        System.out.printf("AWARD\t%d\t%s\t%d%n",seed,bid(award.contract()),elapsed(start));
        if(Boolean.getBoolean("mighty.study.o05.initialNtOnly") && award.contract().trump()!=Trump.NO_TRUMP) {
          System.out.printf("SCREEN\t%d\t%s\t%d%n",seed,bid(award.contract()),elapsed(start));
          continue;
        }
        var r=RoundState.start(ORDER,award,d.hands(),d.kitty(),b.history());
        try(var ledger=ChipEvaluation.bind(TABLE,award.declarer());
            var draw=ChipEvaluation.withDraw(d.hands(),d.kitty())) {
          SERVICE.advance(r);
          Bid pre=r.contract();
          int endBefore=r.contractHistory().size();
          SERVICE.advance(r);
          int endDiscard=r.contractHistory().size();
          SERVICE.advance(r);
          if (r.contract().trump()==Trump.NO_TRUMP && r.contract().points()>=16) {
            var h=r.contractHistory();
            var info=(DeclarerInfo)r.currentView().privateInfo();
            save(new Prep(seed,award,b.history(),pre,h.subList(endBefore,endDiscard),
                h.subList(endDiscard,h.size()),info.discardedCards(),r.friendSelection().orElseThrow(),
                info.openingLead(),info.secondLead(),info.lateTossMain()));
          }
          System.out.printf("SCR\t%d\t%s\t%s\t%d%n",seed,bid(award.contract()),bid(r.contract()),elapsed(start));
        }
      } catch (RuntimeException err) {
        System.out.printf("ERR\t%d\t%s\t%d%n",seed,err,elapsed(start));
        err.printStackTrace(System.err);
      }
    }
  }
  static long elapsed(long start) {return (System.nanoTime()-start)/1_000_000;}
  static String bid(Bid b) {return b.points()+":"+b.trump().name();}
  static Bid readBid(String s) {
    var x=s.split(":");return new Bid(Integer.parseInt(x[0]),Trump.valueOf(x[1]));
  }
  static String toAuction(PublicBid b) {
    String move=b.action() instanceof BidOffer o ? bid(o.bid()) :
        b.action() instanceof BidPass ? "PASS" : b.action().getClass().getSimpleName();
    return b.seat().index()+"="+move;
  }
  static PublicBid readAuction(String s) {
    var x=s.split("="); return new PublicBid(SEATS.get(Integer.parseInt(x[0])),
        x[1].equals("PASS")?BidPass.INSTANCE:new BidOffer(readBid(x[1])));
  }
  static String csv(Collection<?> a) {
    return a.stream().map(Object::toString).collect(Collectors.joining(","));
  }
  static String bids(List<Bid> a) {return csv(a.stream().map(O05Natural::bid).toList());}
  static List<Bid> readBids(String s) {
    return s.isEmpty()?List.of():Arrays.stream(s.split(",")).map(O05Natural::readBid).toList();
  }
  static Optional<StandardCard> card(String s) {
    return s.equals("-")?Optional.empty():Optional.of((StandardCard)CardParser.parse(s));
  }
  static void save(Prep p) {
    String named=p.named() instanceof CardFriend f?"CARD:"+f.card().toCode():((SpecialFriend)p.named()).name();
    System.out.printf("PREP\t%d\t%d\t%s\t%s\t%s\t%s\t%s\t%s\t%s\t%s\t%s\t%s%n",
        p.seed(),p.award().declarer().index(),bid(p.award().contract()),bid(p.beforeKitty()),
        bids(p.fromDiscard()),bids(p.atFriend()),csv(p.buried().stream().map(Card::toCode).toList()),
        named,p.opening().map(Card::toCode).orElse("-"),p.second().map(Card::toCode).orElse("-"),
        p.tossMain().map(Enum::name).orElse("-"),csv(p.publicBids().stream().map(O05Natural::toAuction).toList()));
  }
  static Prep read(String raw) {
    var p=raw.split("\t",-1);
    return new Prep(Long.parseLong(p[1]),new BiddingResult(SEATS.get(Integer.parseInt(p[2])),readBid(p[3])),
        Arrays.stream(p[12].split(",")).map(O05Natural::readAuction).toList(),readBid(p[4]),readBids(p[5]),
        readBids(p[6]),CardParser.parseList(p[7].replace(',',' ')),
        p[8].startsWith("CARD:")?new CardFriend(CardParser.parse(p[8].substring(5))):SpecialFriend.valueOf(p[8]),
        card(p[9]),card(p[10]),p[11].equals("-")?Optional.empty():Optional.of(Suit.valueOf(p[11])));
  }
  static Outcome play(Prep p,Deal d,int mode) {
    var r=RoundState.start(ORDER,p.award(),d.hands(),d.kitty(),p.publicBids());
    Seat dec=p.award().declarer();
    if(!r.contract().equals(p.beforeKitty()))r.reviseContract(dec,p.beforeKitty());
    r.takeKitty(dec);
    for(var b:p.fromDiscard())r.reviseContract(dec,b);
    r.discard(dec,p.buried());
    for(var b:p.atFriend())r.reviseContract(dec,b);
    r.chooseFriend(dec,p.named());
    if(p.opening().isPresent())r.planOpeningLeads(dec,p.opening().orElseThrow(),p.second(),p.tossMain());
    if(!p.finalBid().equals(r.contract()))throw new IllegalStateException("Recreated preparation mismatch");
    var actions=new ArrayList<String>();
    long nanos=0;
    try(var ledger=ChipEvaluation.bind(TABLE,dec);var draw=ChipEvaluation.withDraw(d.hands(),d.kitty())) {
      while(r.phase()==GamePhase.PLAY) {
        var v=r.currentView();
        arm(v.role()==Role.OPPOSITION?mode:0);
        int done=r.history().size();
        long wait=System.nanoTime(); SERVICE.advance(r);
        if(v.role()==Role.OPPOSITION)nanos+=System.nanoTime()-wait;
        if(r.settingCollectedCards()>0) {
          actions.add(v.self().index()+":SETTING");continue;
        }
        var t=r.history().size()>done?r.history().get(done).cards():r.currentTrick();
        var last=t.get(t.size()-1);
        actions.add(last.seat().index()+":"+last.action());
      }
      var result=r.result().orElseThrow();
      boolean solo=p.named()==SpecialFriend.NONE;
      var chips=SEATS.stream().map(s->ChipEvaluation.projection(result,solo,s).immediate()).toList();
      return new Outcome(result,chips,List.copyOf(actions),nanos);
    } finally {arm(0);}
  }
  static void replay(Path path) throws Exception {
    for(String line:Files.readAllLines(path,StandardCharsets.UTF_8)) {
      if(!line.startsWith("PREP\t")) continue;
      Prep p=read(line);
      Deal d=deal(p.seed());
      Outcome prior=null;
      for(int a=0;a<ARMS.length;a++) {
        var o=play(p,d,a);
        int first=0;
        String delta="-";
        if(prior==null) prior=o;
        else for(int j=0;j<Math.max(o.actions().size(),prior.actions().size());j++) {
          String aa=j<prior.actions().size()?prior.actions().get(j):"-";
          String bb=j<o.actions().size()?o.actions().get(j):"-";
          if(!aa.equals(bb)){first=j+1; delta=aa+" -> "+bb;break;}
        }
        System.out.printf("O05N\t%d\t%s\t%s\t%d\t%d\t%d\t%b\t%s\t%d\t%s\t%d%n",
            p.seed(),ARMS[a],bid(p.finalBid()),p.award().declarer().index(),
            o.result().friend().map(Seat::index).orElse(-1),o.result().teamPoints(),
            o.result().succeeded(),o.chips(),first,delta,o.nanos());
      }
    }
  }
  public static void main(String[] args) throws Exception {
    String output=System.getProperty("mighty.study.o05.output");
    if(output!=null)System.setOut(new java.io.PrintStream(new java.io.FileOutputStream(output),true,StandardCharsets.UTF_8));
    if(args[0].equals("harvest")) harvest(Integer.parseInt(args[1]),Integer.parseInt(args[2]));
    else if(args[0].equals("replay")) replay(Path.of(args[1]));
    else throw new IllegalArgumentException("harvest OFFSET COUNT | replay TSV");
  }
}
