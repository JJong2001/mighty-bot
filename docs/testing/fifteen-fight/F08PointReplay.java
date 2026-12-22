package mighty.ai.play;
import java.util.*;
import mighty.game.*;
import mighty.game.action.*;
import mighty.game.bidding.*;
import mighty.game.deal.DeckFactory;
import mighty.game.friend.*;
import mighty.game.round.*;
import mighty.game.trick.PublicPlay;
import mighty.data.CardParser;
import mighty.model.*;

public class F08PointReplay {
 static final List<Seat> SEATS=List.of(new Seat(0),new Seat(1),new Seat(2),new Seat(3),new Seat(4));
 static final Seat D=SEATS.get(0), F=SEATS.get(1);
 static final PlayOrder ORDER=PlayOrder.from(new TableLayout(GameMode.FIVE_PLAYER,SEATS),Set.copyOf(SEATS));
 static final Bid BID=new Bid(16,Trump.HEART);
 static final CardFriend FRIEND=new CardFriend(CardParser.parse("CJ"));
 static final ChipEvaluation.Table TABLE=new ChipEvaluation.Table(SEATS,Map.of(SEATS.get(0),40,SEATS.get(1),40,SEATS.get(2),40,SEATS.get(3),40,SEATS.get(4),40),0);
 static final RulePlayPolicy POLICY=new RulePlayPolicy();
 record Deal(Map<Seat,List<Card>> hands,List<Card> kitty) {}
 static Deal deal(int seed) {
   var fixed=List.of("CA H9","CJ","C2","C3","C4").stream().map(CardParser::parseList).toList();
   var pool=new ArrayList<>(DeckFactory.create());fixed.forEach(pool::removeAll);
   Collections.shuffle(pool,new Random(seed));
   var friend=new ArrayList<>(fixed.get(1));var it=pool.iterator();
   while(friend.size()<10&&it.hasNext()){var c=it.next();if(c instanceof StandardCard s&&s.suit()!=Suit.HEART&&!c.equals(mighty.game.rule.Rules.mighty(Trump.HEART))){friend.add(c);it.remove();}}
   var h=new LinkedHashMap<Seat,List<Card>>();
   for(int seat=0;seat<5;seat++){if(seat==1){h.put(F,List.copyOf(friend));continue;}
     var x=new ArrayList<>(fixed.get(seat));while(x.size()<10)x.add(pool.remove(0));h.put(SEATS.get(seat),List.copyOf(x));}
   return new Deal(h,List.copyOf(pool));
 }
 static RoundState round(Deal d){
   var r=RoundState.start(ORDER,new BiddingResult(D,BID),d.hands,d.kitty,List.of(new PublicBid(D,new BidOffer(BID))));
   r.takeKitty(D);r.discard(D,d.kitty);r.chooseFriend(D,FRIEND);
   for(int i=0;i<5;i++)r.play(new PublicPlay(SEATS.get(i),new StandardPlay((StandardCard)CardParser.parse(List.of("CA","CJ","C2","C3","C4").get(i)),false)));
   r.play(new PublicPlay(D,new StandardPlay((StandardCard)CardParser.parse("H9"),false)));
   return r;
 }
 public static void main(String[] args) {
   int n=Integer.parseInt(args[0]); boolean finish=args.length>1&&args[1].equals("finish");
   int cases=0, unsafe=0,liveUnsafe=0; long ns=0;
   for(int i=0;i<n;i++){
     int seed=30800000+i;var d=deal(seed); var r=round(d); var v=r.currentView();
     if(v.hand().stream().noneMatch(c->c.points()==0))continue;
     cases++; long start=System.nanoTime(); var a=POLICY.chooseForContractTrial(v);ns+=System.nanoTime()-start;
     if(a.card().points()>0){unsafe++;var live=POLICY.recommend(v);if(live.action().card().points()>0)liveUnsafe++;
       if(unsafe<=6)System.out.printf("CASE\t%d\t%s\t%s\t%s\t%s\t%s%n",seed,v.hand(),a,live,d.hands,d.kitty);}
     if(finish){
       try(var ledger=ChipEvaluation.bind(TABLE,F);var draw=ChipEvaluation.withDraw(d.hands,d.kitty)){
         while(r.phase()==GamePhase.PLAY){var turn=r.currentView();r.play(new PublicPlay(turn.self(),POLICY.chooseForContractTrial(turn)));}
         var result=r.result().orElseThrow();System.out.printf("RESULT\t%d\t%s\t%d\t%d\t%b%n",seed,a.card(),result.teamPoints(),ChipEvaluation.projection(result,false,F).immediate(),result.succeeded());}}
   }
   System.out.printf("SUMMARY\t%d\t%d\t%d\tmeanUs=%d%n",cases,unsafe,liveUnsafe,ns/Math.max(1,cases)/1000);
 }
}
