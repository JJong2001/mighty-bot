package mighty.ai.preparation;
import java.util.*;
import mighty.ai.play.RulePlayPolicy;
import mighty.data.CardParser;
import mighty.game.*;
import mighty.game.action.*;
import mighty.game.bidding.*;
import mighty.game.deal.DeckFactory;
import mighty.game.friend.*;
import mighty.game.observation.View;
import mighty.game.round.*;
import mighty.game.rule.*;
import mighty.game.trick.PublicPlay;
import mighty.model.*;

/** Research only. A/LOW vary only A holder's first-trick choice, never production policy. */
public final class D19RParticipation {
 static final Seat D=OpeningFriendRecheck.D;
 static final List<Seat> SEATS=OpeningFriendRecheck.SEATS;
 static final RulePlayPolicy P=new RulePlayPolicy();
 static final ChipEvaluation.Table EQ=OpeningFriendRecheck.TABLE;
 static final List<Card> DECK=DeckFactory.create();
 static final List<Example> TRAIN=new ArrayList<>();
 static record Example(double[] x,double delta){}
 static record Pick(Action a,Action low,boolean canWin,double[] x){}
 static record Outcome(RoundResult r,int self,int declarer,Seat holder,boolean eligible,boolean canWin,double[] x,
  Action actual,Action low,boolean acePlayed,boolean firstRuff,boolean aheadRuff,int firstWinner,
  int kWin,int mightyTurn,boolean mightyTrump,boolean secondReturn,boolean friendJoker,int friendTrumps,
  boolean attack,List<?> history,long ms){}
 static StandardCard sc(String c){return (StandardCard)CardParser.parseList(c).get(0);}
 static List<OpeningFriendRecheck.Shape> reps(){
  var out=new ArrayList<OpeningFriendRecheck.Shape>();
  String[] hands={"SA DA DQ D9 D7 D5 D4 D2 HK H4","SA HK H4 CJ C8 C7 C6 C5 C4 C3","DA SQ SJ ST S8 S7 S6 S3 HK H4","SA S4 DK D3 CA CK CJ C8 C6 C2"};
  Trump[] suits={Trump.DIAMOND,Trump.CLUB,Trump.SPADE,Trump.CLUB};
  String[] leads={"H4","H4","H4","D3"};
  String[] kittys={"C2 C5 S2","D2 D5 S2","C2 C5 D2","H2 H5 S2"};
  for(int i=0;i<hands.length;i++){
    var kept=CardParser.parseList(hands[i]);var kitty=CardParser.parseList(kittys[i]);var lead=sc(leads[i]);
    if(kept.size()!=10||kitty.size()!=3||new HashSet<Card>(){{addAll(kept);addAll(kitty);}}.size()!=13)throw new IllegalStateException("bad rep");
    var ace=new StandardCard(lead.suit(),Rank.ACE);var k=new StandardCard(lead.suit(),Rank.KING);
    Trump tr=suits[i];int cnt=(int)kept.stream().filter(c->c instanceof StandardCard s&&tr.matches(s.suit())).count();
    // Synthetic original 10=specified retained 10; kitty/burial are explicitly diagnostic.
    out.add(new OpeningFriendRecheck.Shape(i,tr,kept,kitty,kitty,kept,lead,ace,k,true,cnt,0));
  }
  return out;
 }
 static List<Action> legal(View v){
   return LegalActions.legalActions(new LegalActionContext(v.hand(),v.contract().trump(),v.trickNumber(),v.trick()));}
 static Pick pick(View v,ChipEvaluation.Table table){
  var lead=v.trick().get(0).action().card();
  if(!(lead instanceof StandardCard s)||v.contract().trump().matches(s.suit()))return null;
  var ace=new StandardCard(s.suit(),Rank.ACE);
  var list=legal(v);
  Action a=list.stream().filter(x->x.card().equals(ace)).findFirst().orElse(null);
  Action low=list.stream().filter(x->x.card() instanceof StandardCard c&&c.suit()==s.suit()&&c.rank()!=Rank.ACE)
    .min(Comparator.comparingInt(x->((StandardCard)x.card()).rank().value())).orElse(null);
  if(a==null||low==null||a.card().equals(Rules.mighty(v.contract().trump())))return null;
  var cond=Rules.conditionsFor(v.contract().trump(),v.trickNumber(),v.trick().get(0).action());
  boolean win=v.trick().stream().allMatch(p->Rules.strength(a.card(),cond)>Rules.strength(p.action().card(),cond));
  int trump=0,top=0,sideTop=0,leadLen=0,points=0;
  for(var c:v.hand()){
    points+=c.points();
    if(c instanceof StandardCard o){
      if(v.contract().trump().matches(o.suit())){trump++;if(o.rank().value()>=12)top++;}
      else if(o.rank()==Rank.ACE&&!o.equals(ace))sideTop++;
      if(o.suit()==s.suit())leadLen++;
    }
  }
  int aheadTrump=(int)v.trick().stream().filter(p->p.action().card() instanceof StandardCard c&&v.contract().trump().matches(c.suit())).count();
  var x=new double[]{v.contract().points(),v.trick().size(),win?1:0,trump,top,v.hand().contains(Joker.INSTANCE)?1:0,sideTop,leadLen,points,aheadTrump,table.balances().get(v.self())/10.0};
  return new Pick(a,low,win,x);
 }
 static double estimate(double[] query){
  // Only training outcomes from disjoint hands/allocations, all inputs visible to acting seat.
  double[] w={1,.75,4,.75,1.25,2,1.3,.4,.1,2,.3};
  var sorted=TRAIN.stream().sorted(Comparator.comparingDouble(e->{
    double d=0;for(int i=0;i<query.length;i++)d+=w[i]*Math.abs(query[i]-e.x[i]);return d;
  })).limit(24).toList();
  return sorted.stream().mapToDouble(Example::delta).average().orElse(0);
 }
 static ChipEvaluation.Table variant(Seat holder,String ledger){
  if(ledger.equals("EQ"))return EQ;
  var balances=new LinkedHashMap<>(EQ.balances());
  if(ledger.equals("H4")){balances.put(holder,4);balances.put(D,76);}
  if(ledger.equals("D4")){balances.put(D,4);balances.put(holder,76);}
  return new ChipEvaluation.Table(SEATS,balances,0);
 }
 static Outcome replay(OpeningFriendRecheck.Shape s,OpeningFriendRecheck.Deal deal,int level,String friend,String policy,
                       boolean live,String ledger,boolean attack){
  long t0=System.nanoTime();
  var holder=SEATS.stream().filter(seat->deal.hands().get(seat).contains(s.ace())).findFirst().orElseThrow();
  var table=variant(holder,ledger);var bid=new Bid(level,s.trump());
  var selection=switch(friend){case "FIRST"->SpecialFriend.FIRST_TRICK;case "JOKER"->new CardFriend(Joker.INSTANCE);case "ACE"->new CardFriend(s.ace());default->throw new IllegalArgumentException(friend);};
  try(var scope=ChipEvaluation.bind(table,D);var draw=ChipEvaluation.withDraw(deal.hands(),deal.kitty())){
   var r=RoundState.start(OpeningFriendRecheck.ORDER,new BiddingResult(D,bid),deal.hands(),deal.kitty(),List.of(new PublicBid(D,new BidOffer(bid))));
   r.takeKitty(D);r.discard(D,s.buried());r.chooseFriend(D,selection);
   r.play(new PublicPlay(D,new StandardPlay(s.lead(),false)));
   Pick decision=null; Action actual=null;boolean didAttack=false;
   while(r.phase()==GamePhase.PLAY){
    var v=r.currentView(); Action a=null;
    if(v.trickNumber().value()==1&&v.hand().contains(s.ace())){
      decision=pick(v,table);
      if(decision!=null&&friend.equals("FIRST")){
        a=switch(policy){
          case "A"->decision.a;
          case "LOW"->decision.low;
          case "WIN"->decision.canWin?decision.a:null;
          case "EV"->estimate(decision.x)>0?decision.a:decision.low;
          default->null;};
      }
    }
    // Opponent sensitivity: legal lead into publicly known Mighty suit in second trick.
    if(a==null&&attack&&v.trickNumber().value()==2&&v.trick().isEmpty()&&v.role()==Role.OPPOSITION){
      a=legal(v).stream().filter(x->x instanceof StandardPlay y&&!y.call()&&y.card().suit()==Rules.mighty(v.contract().trump()).suit())
        .min(Comparator.comparingInt(x->((StandardCard)x.card()).rank().value())).orElse(null);
      didAttack=a!=null;
    }
    if(a==null)a=live?P.choose(v):P.chooseForContractTrial(v);
    if(v.trickNumber().value()==1&&v.hand().contains(s.ace()))actual=a;
    r.play(new PublicPlay(v.self(),a));
   }
   var result=r.result().orElseThrow();var h=r.history();var f=result.friend().orElse(null);
   var first=h.get(0);var winning=first.cards().stream().filter(p->p.seat().equals(first.winner())).findFirst().orElseThrow().action().card();
   boolean firstRuff=winning instanceof StandardCard c&&s.trump().matches(c.suit());
   boolean aheadRuff=false;
   for(var p:first.cards()){if(p.seat().equals(holder))break;if(p.action().card() instanceof StandardCard c&&s.trump().matches(c.suit()))aheadRuff=true;}
   int kw=0,mt=0;boolean mTrump=false,returnTrump=false;
   for(var tr:h){
     if(tr.winner().equals(D)&&tr.cards().stream().anyMatch(p->p.seat().equals(D)&&p.action().card().equals(s.king())))kw=tr.number().value();
     if(tr.cards().stream().anyMatch(p->p.seat().equals(D)&&p.action().card().equals(Rules.mighty(s.trump())))){
       mt=tr.number().value();mTrump=s.trump().matches(Rules.conditionsFor(s.trump(),tr.number(),tr.cards().get(0).action()).leadSuit());
     }
     if(tr.number().value()==2&&f!=null&&tr.leader().equals(f)){
       returnTrump=s.trump().matches(Rules.conditionsFor(s.trump(),tr.number(),tr.cards().get(0).action()).leadSuit());
     }
   }
   int ftr=f==null?0:(int)deal.hands().get(f).stream().filter(c->c instanceof StandardCard x&&s.trump().matches(x.suit())).count();
   return new Outcome(result,ChipEvaluation.projection(result,false,holder).immediate(),ChipEvaluation.projection(result,false,D).immediate(),holder,
    decision!=null,decision!=null&&decision.canWin,decision==null?new double[0]:decision.x,actual,decision==null?null:decision.low,
    first.cards().stream().anyMatch(p->p.action().card().equals(s.ace())),firstRuff,aheadRuff,first.winner().index(),kw,mt,mTrump,returnTrump,
    f!=null&&deal.hands().get(f).contains(Joker.INSTANCE),ftr,didAttack,List.copyOf(h),(System.nanoTime()-t0)/1_000_000);
  }
 }
 static void out(String group,int i,long seed,int level,String ledger,String friend,String arm,boolean live,
  OpeningFriendRecheck.Shape s,OpeningFriendRecheck.Deal d,Outcome o,boolean detail){
  var r=o.r;int fs=r.friend().map(Seat::index).orElse(-1);
  System.out.printf("RESULT\t%s\t%d\t%d\t%d\t%s\t%s\t%s\t%b\t%d\t%d\t%d\t%b\t%b\t%b\t%s\t%s\t%b\t%b\t%b\t%d\t%d\t%d\t%d\t%b\t%b\t%b\t%d\t%b\t%d\t%s\t%b%n",
    group,i,seed,level,ledger,friend,arm,live,o.holder.index(),o.self,o.declarer,r.succeeded(),level-r.teamPoints()>=10,o.eligible,
    o.actual==null?"NA":o.actual.card().toCode(),o.low==null?"NA":o.low.card().toCode(),o.canWin,o.acePlayed,o.firstRuff,o.firstWinner,fs,o.kWin,o.mightyTurn,
    o.mightyTrump,o.secondReturn,o.friendJoker,o.friendTrumps,o.attack,o.ms,Arrays.toString(o.x),o.aheadRuff);
  if(detail)System.out.printf("TRACE\t%s\t%d\t%d\t%d\t%s\t%s\t%s\t%b\t%s\t%s\t%s\t%s%n",group,i,seed,level,ledger,friend,arm,live,s.kept(),s.kitty(),d.hands(),o.history);
 }
 static void train(){
  var shapes=OpeningFriendRecheck.shapes(20,42303121L,true);
  for(int i=0;i<shapes.size();i++){
   var s=shapes.get(i);
   for(int j=0;j<6;j++){
    long seed=42310000L+i*1000+j; var d=OpeningFriendRecheck.deal(s,seed);int level=15+(i+j)%3;
    var a=replay(s,d,level,"FIRST","A",false,"EQ",false);
    if(!a.eligible)continue;
    var l=replay(s,d,level,"FIRST","LOW",false,"EQ",false);
    TRAIN.add(new Example(a.x,a.self-l.self));
    out("TRAIN",i,seed,level,"EQ","FIRST","A",false,s,d,a,false);
    out("TRAIN",i,seed,level,"EQ","FIRST","LOW",false,s,d,l,false);
   }
  }
  System.out.printf("TRAIN_DONE\t%d%n",TRAIN.size());System.out.flush();
 }
 static void run(String group,List<OpeningFriendRecheck.Shape> shapes,int n,long base,boolean live,boolean ledgers){
  for(int i=0;i<shapes.size();i++){
   var s=shapes.get(i);
   System.out.printf("HAND\t%s\t%d\t%s\t%s\t%s\t%s%n",group,i,s.trump(),s.kept(),s.lead().toCode(),s.buried());
   for(int j=0;j<n;j++){
    long seed=base+i*1000+j;var d=OpeningFriendRecheck.deal(s,seed);int level=group.equals("REP")?16:15+(i+j)%3;
    for(String ledger:ledgers&&j==0?List.of("EQ","H4","D4"):List.of("EQ")){
     var a=replay(s,d,level,"FIRST","A",live,ledger,false);
     var l=a.eligible?replay(s,d,level,"FIRST","LOW",live,ledger,false):a;
     var auto=replay(s,d,level,"FIRST","AUTO",live,ledger,false);
     // Prior choices before holder are identical. Cache only alternatives with equal chosen action.
     var win=!a.eligible?auto:a.canWin?a:auto;
     var ev=!a.eligible?auto:estimate(a.x)>0?a:l;
     for(var arm:List.of("A","LOW","AUTO","WIN","EV")){
       var o=switch(arm){case "A"->a;case "LOW"->l;case "AUTO"->auto;case "WIN"->win;default->ev;};
       out(group,i,seed,level,ledger,"FIRST",arm,live,s,d,o,true);
     }
     for(String f:List.of("JOKER","ACE")){
       var o=replay(s,d,level,f,"AUTO",live,ledger,false);
       out(group,i,seed,level,ledger,f,"AUTO",live,s,d,o,true);
       // Response environments are expressly first-friend participation models; named/Joker opponents unchanged.
       if(f.equals("JOKER")&&ledger.equals("EQ")){
         var x=replay(s,d,level,f,"AUTO",live,ledger,true);
         out(group,i,seed,level,ledger,f,"ATTACK",live,s,d,x,true);
       }
     }
    }
    System.out.flush();
   }
  }
 }
 public static void main(String[] args){
  String mode=args[0];boolean live=mode.equals("live");int n=Integer.parseInt(args[1]), nr=Integer.parseInt(args[2]), ni=Integer.parseInt(args[3]);
  train();
  run("REP",reps(),nr,42350000L,live,false);
  var shapes=OpeningFriendRecheck.shapes(n,42304123L,true);
  run("NEW",shapes,ni,42400000L,live,!live);
 }
}
