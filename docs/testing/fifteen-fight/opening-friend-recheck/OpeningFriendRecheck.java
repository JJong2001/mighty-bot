package mighty.ai.preparation;
import java.util.*;
import mighty.ai.play.RulePlayPolicy;
import mighty.game.*;
import mighty.game.action.*;
import mighty.game.bidding.*;
import mighty.game.deal.DeckFactory;
import mighty.game.friend.*;
import mighty.game.observation.DiscardView;
import mighty.game.round.*;
import mighty.game.rule.Rules;
import mighty.game.trick.PublicPlay;
import mighty.model.*;

public class OpeningFriendRecheck {
 static final Seat D=new Seat(0);
 static final List<Seat> SEATS=List.of(D,new Seat(1),new Seat(2),new Seat(3),new Seat(4));
 static final PlayOrder ORDER=PlayOrder.from(new TableLayout(GameMode.FIVE_PLAYER,SEATS),Set.copyOf(SEATS));
 static final ChipEvaluation.Table TABLE=new ChipEvaluation.Table(SEATS,Map.of(D,40,SEATS.get(1),40,SEATS.get(2),40,SEATS.get(3),40,SEATS.get(4),40),0);
 static final RulePlayPolicy POLICY=new RulePlayPolicy();
 static final List<Card> DECK=DeckFactory.create();
 static record Shape(int id,Trump trump,List<Card> initial,List<Card> kitty,List<Card> buried,List<Card> kept,StandardCard lead,StandardCard ace,StandardCard king,boolean mighty,int trumps,int burialRank) {}
 static record Deal(Map<Seat,List<Card>> hands,List<Card> kitty) {}
 static List<Shape> shapes(int total,long shapeSeed,boolean mightyOnly) {
   Random rng=new Random(shapeSeed); var out=new ArrayList<Shape>(); Set<String> seenKeys=new HashSet<>();
   for(int id=0;id<total;id++) {
     boolean mighty=mightyOnly||id%2==1; int target=4+(mightyOnly?id:id/2)%4; boolean found=false;
     for(int tries=0;tries<1200&&!found;tries++) {
       Trump trump=Trump.values()[rng.nextInt(4)]; StandardCard m=Rules.mighty(trump);
       var suits=Arrays.stream(Suit.values()).filter(s->!trump.matches(s)&&s!=m.suit()).toList();
       Suit side=suits.get(rng.nextInt(suits.size())); var king=new StandardCard(side,Rank.KING);
       var ace=new StandardCard(side,Rank.ACE); var lead=new StandardCard(side,(mightyOnly?id/4%2==0:id%4<2)?Rank.FOUR:Rank.values()[rng.nextInt(7)]);
       if(lead.rank().value()>8||lead.rank().value()<2)continue;
       var own=new ArrayList<Card>();own.add(king);own.add(lead);if(mighty)own.add(m);
       var ts=new ArrayList<>(DECK.stream().filter(c->c instanceof StandardCard x&&trump.matches(x.suit())).toList());Collections.shuffle(ts,rng);
       own.addAll(ts.subList(0,target));
       var pool=new ArrayList<>(DECK.stream().filter(c->c instanceof StandardCard x&&!trump.matches(x.suit())
           &&!c.equals(m)&&x.rank()!=Rank.ACE&&!own.contains(c)).toList());Collections.shuffle(pool,rng);
       while(own.size()<13)own.add(pool.remove(0));Collections.shuffle(own,rng);
       var contract=new Bid(15,trump); var ranked=new DiscardCandidates().ranked(new DiscardView(D,contract,own));
       for(int j=0;j<Math.min(36,ranked.size());j++) {
         var burial=ranked.get(j).cards();var kept=new ArrayList<>(own);kept.removeAll(burial);
         if(!kept.contains(king)||!kept.contains(lead)||kept.contains(m)!=mighty)continue;
         long len=kept.stream().filter(c->c instanceof StandardCard x&&trump.matches(x.suit())).count();
         if(len!=target||kept.stream().filter(c->c instanceof StandardCard x&&x.suit()==side).count()!=2)continue;
         // No naturally cashable side top: even the K of the Mighty suit
         // (top ordinary with only Mighty above) is excluded.
         boolean top=kept.stream().filter(c->c instanceof StandardCard x&&!trump.matches(x.suit())&&!c.equals(m))
           .map(StandardCard.class::cast).anyMatch(x->DECK.stream().filter(c->c instanceof StandardCard y&&y.suit()==x.suit()&&!c.equals(m))
             .map(StandardCard.class::cast).noneMatch(y->y.rank().value()>x.rank().value()&&!own.contains(y)));
         if(top)continue;
         String key=trump+kept.stream().map(Card::toCode).sorted().toList().toString();if(!seenKeys.add(key))continue;
         out.add(new Shape(id,trump,List.copyOf(own.subList(0,10)),List.copyOf(own.subList(10,13)),burial,List.copyOf(kept),lead,ace,king,mighty,target,j+1));found=true;break;
       }
     }
     if(!found)throw new IllegalStateException("No hand for "+id+"/"+target);
   }
   return out;
 }
 static Deal deal(Shape s,long seed){
   var seen=new ArrayList<Card>(s.initial);seen.addAll(s.kitty);
   var deck=new ArrayList<>(DECK.stream().filter(c->!seen.contains(c)).toList());Collections.shuffle(deck,new Random(seed));
   var h=new LinkedHashMap<Seat,List<Card>>();h.put(D,s.initial);
   for(int i=1;i<5;i++)h.put(SEATS.get(i),List.copyOf(deck.subList((i-1)*10,i*10)));
   return new Deal(h,s.kitty);
 }
 static void arm(Shape s, Deal d,long seed,int contract,String arm,boolean live,boolean detail){
   var bid=new Bid(contract,s.trump);
   var friend=switch(arm){case "FIRST"->SpecialFriend.FIRST_TRICK;case "JOKER"->new CardFriend(Joker.INSTANCE);case "ACE"->new CardFriend(s.ace);default->throw new IllegalArgumentException();};
   try(var ledger=ChipEvaluation.bind(TABLE,D);var draw=ChipEvaluation.withDraw(d.hands,d.kitty)) {
     var r=RoundState.start(ORDER,new BiddingResult(D,bid),d.hands,d.kitty,List.of(new PublicBid(D,new BidOffer(bid))));
     r.takeKitty(D);r.discard(D,s.buried);r.chooseFriend(D,friend);
     r.play(new PublicPlay(D,new StandardPlay(s.lead,false)));
     while(r.phase()==GamePhase.PLAY) {
       var v=r.currentView();var a=live?POLICY.choose(v):POLICY.chooseForContractTrial(v);
       r.play(new PublicPlay(v.self(),a));
     }
     var result=r.result().orElseThrow(); var f=result.friend().orElse(null);var h=r.history(); var first=h.get(0);
     int firstW=first.winner().index(), friendSeat=f==null?-1:f.index();
     var winning=first.cards().stream().filter(p->p.seat().equals(first.winner())).findFirst().orElseThrow().action();
     String kind=winning.card().equals(Rules.mighty(s.trump))?"MIGHTY":winning.card() instanceof StandardCard c&&s.trump.matches(c.suit())?"RUFF":"SIDE";
     boolean aceFirst=first.cards().stream().anyMatch(p->p.action().card().equals(s.ace));
     int kingWin=0,jk=0,ms=0,rec=0,allyFollow=0,returnTrump=0,friendWins=0;
     boolean friendJoker=f!=null&&d.hands.get(f).contains(Joker.INSTANCE); boolean friendMighty=f!=null&&d.hands.get(f).contains(Rules.mighty(s.trump)); int friendTrumps=f==null?0:(int)d.hands.get(f).stream().filter(c->c instanceof StandardCard sc&&s.trump.matches(sc.suit())).count();
     for(var t:h){
       int num=t.number().value();
       if(t.winner().equals(D)){if(rec==0)rec=num;if(t.cards().stream().anyMatch(p->p.seat().equals(D)&&p.action().card().equals(s.king)))kingWin=num;}
       if(f!=null&&t.winner().equals(f))friendWins++;
       if(f!=null&&num==2&&t.leader().equals(f)){allyFollow=1;
         if(s.trump.matches(Rules.conditionsFor(s.trump,t.number(),t.cards().get(0).action()).leadSuit()))returnTrump=1;}
       if(t.cards().stream().anyMatch(p->p.action().card()==Joker.INSTANCE))jk=num;
       if(t.cards().stream().anyMatch(p->p.action().card().equals(Rules.mighty(s.trump))))ms=num;
     }
     int chips=ChipEvaluation.projection(result,false,D).immediate();
     System.out.printf("RESULT\t%d\t%d\t%d\t%s\t%s\t%d\t%d\t%b\t%b\t%d\t%d\t%s\t%b\t%d\t%d\t%d\t%d\t%d\t%d\t%b\t%d\t%b\t%b\t%d%n",
       s.id,seed,contract,arm,s.trump,chips,result.teamPoints(),result.succeeded(),contract-result.teamPoints()>=10,firstW,friendSeat,kind,aceFirst,kingWin,jk,ms,rec,allyFollow,returnTrump,friendJoker,friendWins,firstW==friendSeat,friendMighty,friendTrumps);
     if(detail)System.out.printf("TRACE\t%d\t%d\t%d\t%s\t%s\t%s%n",s.id,seed,contract,arm,d.hands,h);
   }
 }
 public static void main(String[] args) {
   int total=Integer.parseInt(args[0]), n=Integer.parseInt(args[1]); boolean live=args[2].equals("live");
   long shapeSeed=Long.parseLong(args[3]), boardBase=Long.parseLong(args[4]);
   String points=args.length>5?args[5]:"15,16";
   var shapes=shapes(total,shapeSeed,args.length>6&&args[6].equals("mighty"));
   for(var s:shapes){
     System.out.printf("HAND\t%d\t%s\t%b\t%d\t%d\t%s\t%s\t%s\t%s\t%s\t%s%n",s.id,s.trump,s.mighty,s.trumps,s.burialRank,s.initial,s.kitty,s.buried,s.kept,s.lead,s.ace);
     for(int b=0;b<n;b++){
       long seed=boardBase+s.id*1000L+b;var d=deal(s,seed);
       for(String p:points.split(","))for(String arm:List.of("FIRST","JOKER","ACE"))arm(s,d,seed,Integer.parseInt(p),arm,live,b==0);
     }
     System.out.flush();
   }
 }
}
