package mighty.ai.bidding;

import java.util.*;
import java.util.logging.*;
import java.io.*;
import java.nio.file.*;
import java.time.Duration;
import mighty.ai.preparation.*;
import mighty.ai.play.RulePlayPolicy;
import mighty.ai.evaluation.PreparedRoundEvaluator;
import mighty.application.round.RoundService;
import mighty.game.*;
import mighty.game.bidding.*;
import mighty.game.deal.*;
import mighty.game.friend.*;
import mighty.game.observation.*;
import mighty.game.round.*;
import mighty.game.rule.Rules;
import mighty.model.*;
import static mighty.ai.bidding.B08R2Pilot.*;

/** Research-only matched policy arms. Candidate-only flags are scoped to focal seat. */
public class P35Replay {
  static final List<String> ARMS=List.of("A","B","C","D","E");
  static final RuleBiddingPolicy live=new RuleBiddingPolicy(Duration.ofSeconds(10));
  static final RoundService full=RoundService.strategic();
  static final RoundService quick=new RoundService(new RuleDiscardPolicy(),new RuleFriendPolicy(),new RulePlayPolicy()::chooseForContractTrial);
  static final BidOffer N15=bid(15,Trump.NO_TRUMP),N16=bid(16,Trump.NO_TRUMP);
  static final Trump[] SUITS={Trump.SPADE,Trump.DIAMOND,Trump.HEART,Trump.CLUB};
  record Board(long seed,int allocation,String group,String label,Map<Seat,List<Card>> hands,List<Card> kitty,Trump attack,boolean natural){}
  record Choice(BiddingAction action,long elapsed,String stop){}
  record InputKey(List<Card> own,List<PublicBid> history,String arm){}
  static final Map<InputKey,Choice> bids=new HashMap<>();
  static String status=""; static int traces;
  static void flags(String arm) {
    System.setProperty("mighty.experimental.noTrumpFriendRecoveryAlternatives",Boolean.toString(Set.of("B","D","E").contains(arm)));
    System.setProperty("mighty.experimental.noTrumpNamedAceAlternatives",Boolean.toString(Set.of("C","D","E").contains(arm)));
    System.setProperty(NoTrumpRebidRevised.PRIORITY,Boolean.toString(!"E".equals(arm)));
    System.setProperty(NoTrumpRebidRevised.PROPERTY,"false");
  }
  static String code(BiddingAction a){return a instanceof BidOffer b?code(b.bid()):"PASS";}
  static String code(Bid b){return b.points()+":"+b.trump();}
  static String cards(Collection<? extends Card> cs){return String.join(",",cs.stream().map(Card::toCode).toList());}
  static BiddingState opening(Board b){return BiddingState.start(new DealParticipants(DealFormat.FIVE_PLAYER_OPENING,seats),me).submit(new PublicBid(me,N15),b.hands.get(me),40);}
  static BiddingState attacked(Board b) {
    var st=opening(b).submit(new PublicBid(rival,bid(16,b.attack)),b.hands.get(rival),40);
    for(int j=2;j<5;j++)st=st.submit(new PublicBid(seats.get(j),BidPass.INSTANCE),b.hands.get(seats.get(j)),40);
    return st;
  }
  static Choice choose(BiddingView v,String arm){
    var k=new InputKey(List.copyOf(v.hand()),List.copyOf(v.bidding().history()),arm);
    return bids.computeIfAbsent(k,x->{
      flags(arm);var d=new AuctionDiagnostics();long t=System.nanoTime();
      try(var ledger=ChipEvaluation.bind(table,v.self())){
        var a=live.choose(v,d);long ns=System.nanoTime()-t;
        if(d.worker!=null)d.worker.join(2500);
        if(d.worker!=null&&d.worker.isAlive())throw new IllegalStateException("worker survived");
        return new Choice(a,ns,String.valueOf(d.stop));
      }catch(InterruptedException e){Thread.currentThread().interrupt();throw new RuntimeException(e);}
    });
  }
  static BiddingState auction(Board b,String arm,boolean actualBid) {
    if(!actualBid){
      var st=attacked(b).submit(new PublicBid(me,N16),b.hands.get(me),40);
      return st.submit(new PublicBid(rival,BidPass.INSTANCE),b.hands.get(rival),40);
    }
    var st=b.natural?opening(b):attacked(b);
    String first="-"; long ns=0;String stop="-";
    var light=AuctionContinuation.lightPolicy(null,AuctionContinuation::pairedEntryRoll);
    while(!st.isFinished()){
      var who=st.currentSeat().orElseThrow();var v=new BiddingView(who,b.hands.get(who),40,st);
      BiddingAction a;
      if(who.equals(me)){
        // Only focal first re-bid uses actual live policy. Later competitor actions use identical light model.
        if(first.equals("-")){
          var c=choose(v,arm);a=c.action;ns=c.elapsed;stop=c.stop;first=code(a);
        } else {flags(arm);a=light.apply(v);}
      } else {flags("A");a=light.apply(v);}
      st=st.submit(new PublicBid(who,a),b.hands.get(who),40);
    }
    System.out.printf("AUCTION\t%s\t%d\t%d\t%s\t%s\t%s\t%d\t%s\t%s%n",b.group,b.seed,b.allocation,b.label,arm,first,ns,stop,st.history());
    return st;
  }
  static void play(Board b,String arm,boolean actualBid,String mode){
    try {
      var st=auction(b,arm,actualBid);
      var award=(BiddingResult)st.result().orElseThrow();
      var round=RoundState.start(order,award,b.hands,b.kitty,st.history());
      boolean focus=award.declarer().equals(me);
      flags(focus?arm:"A"); long nanos=0; String reason="-"; int nS=0,nD=0;String before;
      status="";traces=0;
      try(var l=ChipEvaluation.bind(table,award.declarer())){
        if(actualBid && !mode.startsWith("bounded"))full.advance(round); else round.takeKitty(award.declarer());
        before=code(round.contract());
        long t=System.nanoTime();
        if(mode.endsWith("fixed")){
          var p=mighty.ai.preparation.P35Plan.choose(round.discardView(award.declarer()),round.contractHistory().get(0),round.contractHistory());
          reason=p.plan().reason();nS=p.s();nD=p.d();
          PreparedRoundEvaluator.applyPreparation(round,p.plan());
        }else{
          var counts=mighty.ai.preparation.P35Plan.count(round.discardView(award.declarer()));
          nS=counts[0];nD=counts[1];
          full.advance(round);
          if(round.phase()==GamePhase.FRIEND)full.advance(round);
        }
        nanos=System.nanoTime()-t;
        var fr=round.friendSelection().orElseThrow();var prepared=code(round.contract());
        var tricks=new StringJoiner(";"); var exactBuried=((DeclarerInfo)round.currentView().privateInfo()).discardedCards();
        // Capture options only in selecting player's preparation. They do not change play.
        flags("A");
        (mode.equals("live")?full:quick).playToEnd(round);
        var end=round.result().orElseThrow();
        int chips;
        try(var ll=ChipEvaluation.bind(table,me);var draw=ChipEvaluation.withDraw(b.hands,b.kitty)){
          chips=ChipEvaluation.projection(end,fr==SpecialFriend.NONE,me).immediate();
        }
        var role=end.declarer().equals(me)?"D":end.friend().filter(me::equals).isPresent()?"F":"O";
        var buried=exactBuried;
        for(var tr:round.history()){
          var r=new StringJoiner(",");
          for(var p:tr.cards()){r.add(p.seat().index()+":"+p.action());}
          tricks.add(r.toString());
        }
        String auction=String.join(",",st.history().stream().map(x->x.seat().index()+":"+code(x.action())).toList());
        System.out.println(String.join("\t","PLAY",b.group,""+b.seed,""+b.allocation,b.label,mode,arm,role,code(award.contract()),before,prepared,
          ""+end.teamPoints(),""+end.succeeded(),""+(end.teamPoints()<=end.contract().points()-10),""+chips,""+nanos,""+nS,""+nD,reason,
          fr.toString(),cards(b.hands.get(me)),cards(b.kitty),auction,cards(buried),tricks.toString(),
          b.hands.toString(),status));
      }
    }catch(Throwable e){System.out.printf("ERROR\t%s\t%d\t%d\t%s\t%s\t%s%n",b.group,b.seed,b.allocation,arm,mode,e);e.printStackTrace(System.err);}
    finally{flags("A");System.out.flush();}
  }
  static List<Card> deck(long seed){var d=new ArrayList<>(DeckFactory.create());Collections.shuffle(d,new Random(seed));return d;}
  static Board from(long seed,int i,String group,String label,Trump attack,boolean natural,boolean original){
    var d=deck(seed);var own=List.copyOf(d.subList(0,10));var rest=new ArrayList<>(d.subList(10,53));
    if(!original)Collections.shuffle(rest,new Random(seed*21803L+i));
    var hands=new HashMap<Seat,List<Card>>();hands.put(me,own);
    for(int k=1;k<5;k++)hands.put(seats.get(k),List.copyOf(rest.subList((k-1)*10,k*10)));
    return new Board(seed,i,group,label,hands,List.copyOf(rest.subList(40,43)),attack,natural);
  }
  static Board conditioned(long seed,int i,List<Card> own,List<Card> kitty,int tag){
    var rest=new ArrayList<>(DeckFactory.create());rest.removeAll(own);rest.removeAll(kitty);Collections.shuffle(rest,new Random(seed*53003L+i));
    var hands=new HashMap<Seat,List<Card>>();hands.put(me,own);
    for(int k=1;k<5;k++)hands.put(seats.get(k),List.copyOf(rest.subList((k-1)*10,k*10)));
    return new Board(seed,i,"NEW","N"+tag,hands,kitty,Trump.CLUB,false);
  }
  static List<Board> independent(){
    var out=new ArrayList<Board>();var seen=new HashSet<Set<Card>>();
    // Candidate-conditioned, not a natural bidding cohort. Stable deck source, no payoff filter.
    for(long seed=370000000;out.size()<64&&seed<370050000;seed++){
      var d=deck(seed);
      var cards13=new ArrayList<Card>(List.of(Rules.mighty(Trump.NO_TRUMP),Joker.INSTANCE));d.removeAll(cards13);cards13.addAll(d.subList(0,11));
      Collections.shuffle(cards13,new Random(seed+13));
      var own=List.copyOf(cards13.subList(0,10));var kitty=List.copyOf(cards13.subList(10,13));
      if(!seen.add(Set.copyOf(own)))continue;
      flags("D");int[] options=mighty.ai.preparation.P35Plan.count(new DiscardView(me,N16.bid(),cards13,List.of()));
      if(options[0]+options[1]==0)continue;
      int tag=out.size()/2;
      out.add(conditioned(seed,0,own,kitty,tag));out.add(conditioned(seed,1,own,kitty,tag));
    }
    return out;
  }
  static Trump suit(String s){return Arrays.stream(SUITS).filter(t->t.name().startsWith(s.substring(2))).findFirst().orElseThrow();}
  static void mainRun(String[] a)throws Exception{
    String group=a[0],mode=a[1];int start=Integer.parseInt(a[2]),limit=Integer.parseInt(a[3]);
    var path=Path.of("docs/testing/fifteen-fight");
    var boards=new ArrayList<Board>();
    if(group.equals("AP"))for(String row:Files.readAllLines(path.resolve("b08r-user-hands.tsv"))){
      var f=row.split("\t");boards.add(from(Long.parseLong(f[1]),0,"AP",f[0],suit(f[7]),false,true));}
    if(group.equals("ARCH"))boards.add(from(98412978,0,"ARCH","exact",Trump.CLUB,false,false));
    if(group.equals("NAT"))for(String row:Files.readAllLines(Path.of(a[4]))){
      var f=row.split("\t");boards.add(from(Long.parseLong(f[0]),Integer.parseInt(f[1]),"NAT",f[2],null,true,false));}
    if(group.equals("LOSS"))for(String row:Files.readAllLines(Path.of(a[4]))){
      var f=row.split("\t");boards.add(from(Long.parseLong(f[0]),Integer.parseInt(f[1]),"LOSS",f[2],Trump.valueOf(f[3]),false,false));}
    if(group.equals("NEW"))boards.addAll(independent());
    for(int j=start;j<Math.min(limit,boards.size());j++){
      var b=boards.get(j);boolean actual=!group.equals("NEW");
      for(String arm:ARMS)play(b,arm,actual,mode);
      System.out.println("DONE\t"+group+"\t"+j+"\t"+b.seed);
    }
  }
  public static void main(String[] args)throws Exception{
    var log=Logger.getLogger("mighty.ai.contract");
    log.setLevel(Level.FINE);log.setUseParentHandlers(false);
    var h=new Handler(){public void publish(LogRecord r){var s=r.getMessage();if(s.contains("NO_COMPLETED_SAMPLE")||s.toLowerCase().contains("timeout")||s.contains("INSUFFICIENT")){status+=s+" | ";traces++;}}public void close(){}public void flush(){}};
    h.setLevel(Level.FINE);log.addHandler(h);
    mainRun(args);
  }
}
