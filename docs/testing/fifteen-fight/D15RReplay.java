package mighty.ai.play;

import java.io.*;
import java.util.*;
import java.util.stream.*;
import mighty.ai.evaluation.PreparedRoundEvaluator;
import mighty.ai.preparation.*;
import mighty.game.*;
import mighty.game.bidding.*;
import mighty.game.deal.DeckFactory;
import mighty.game.friend.*;
import mighty.game.round.*;
import mighty.game.rule.Rules;
import mighty.game.setting.SettingProof;
import mighty.game.trick.PublicPlay;
import mighty.model.*;

/** A separately seeded pilot. All accepted own-hand screens are reported. */
public final class D15RReplay {
 static final String D08="mighty.experimental.declarerMightyRotation", D15="mighty.experimental.declarerFriendWinnerYield";
 static final Seat ME=new Seat(0);
 static final List<Seat> SEATS=IntStream.range(0,5).mapToObj(Seat::new).toList();
 static final ChipEvaluation.Table CASH=new ChipEvaluation.Table(SEATS,SEATS.stream().collect(Collectors.toMap(s->s,s->40)),0);
 static final RulePlayPolicy POLICY=new RulePlayPolicy();
 static final Bid NT=new Bid(16,Trump.NO_TRUMP);
 static final StandardCard M=Rules.mighty(Trump.NO_TRUMP);
 static RoundState start(List<Card> d){
   var r=PreparedRoundEvaluator.createRound(d.subList(0,10),NT,d.subList(10,13),d.subList(13,53),
       List.of(new PublicBid(ME,new BidOffer(NT))));r.takeKitty(ME);return r;
 }
 static List<StandardCard> suit(List<Card> h,Suit s){
   return h.stream().filter(x->x instanceof StandardCard k && k.suit()==s && !k.equals(M))
       .map(StandardCard.class::cast).toList();
 }
 static Suit main(List<Card> h){
   return Arrays.stream(Suit.values()).max(Comparator.comparingInt(s->suit(h,s).size())).orElseThrow();
 }
 static PreparationPlan fixed(List<Card> h,Suit s){
   var lead=suit(h,s).stream().min(Comparator.comparingInt(k->k.rank().value())).orElseThrow();
   var removed=h.stream().filter(x->x instanceof StandardCard k && !k.equals(M) && !k.equals(lead))
       .sorted(Comparator.comparing((Card x)->((StandardCard)x).suit()==s)
           .thenComparing(Comparator.comparingInt(Card::points).reversed())).limit(3).toList();
   return new PreparationPlan(NT,removed,SpecialFriend.FIRST_TRICK,"independent fixed entry",Optional.of(lead));
 }
 static void opts(int arm){
   System.setProperty(D08,"false");System.setProperty(D15,Boolean.toString(arm==2));System.setProperty(NoTrumpFriendWinnerYield.REFINED,Boolean.toString(arm==4));
 }
 static mighty.game.action.Action choice(mighty.game.observation.View v,boolean q){
   return q? POLICY.chooseForContractTrial(v):POLICY.choose(v);
 }
 static void play(long seed,List<Card>d,PreparationPlan p,boolean q,int arm,String prep){
   var r=start(d);PreparedRoundEvaluator.applyPreparation(r,p);
   int d08=0,d15=0,n=0; long ns=0;
   var history=new ArrayList<String>();var changes=new ArrayList<String>();
   while(r.phase()!=GamePhase.FINISHED){
     var v=r.currentView();boolean ours=v.self().equals(ME);
     if(!q && SettingProof.canDeclare(v)){r.declareSetting(v.self());continue;}
     opts(ours?arm:0);long t=System.nanoTime();var a=choice(v,q);
     if(ours){
       ns+=System.nanoTime()-t;n++;
       for(int bit:List.of(arm))if(bit!=0){
         opts(arm^bit);var old=choice(v,q);
         if(!old.equals(a)){if(bit==1)d08++;else d15++;
           changes.add(bit+":"+r.history().size()+":"+old+">"+a);}
       }
     }
     history.add(v.self().index()+":"+a);r.play(new PublicPlay(v.self(),a));
   }
   opts(0);
   var end=r.result().orElseThrow();var chips=ChipEvaluation.projection(end,p.friend()==SpecialFriend.NONE,ME);
   System.out.printf("RESULT\t%d\t%s\t%s\t%d\t%d\t%d\t%b\t%d\t%d\t%d\t%d\t%s\t%s\t%s%n",
       seed,prep,q?"trial":"live",arm,chips.immediate(),end.teamPoints(),end.succeeded(),d08,d15,n,ns,p,changes,history);
 }
 public static void main(String[] args)throws Exception{
   System.setOut(new PrintStream(args[0],java.nio.charset.StandardCharsets.UTF_8));
   var planner=new PreparationPlanner();
   for(long s=args.length>2?Long.parseLong(args[2]):2076122210L,accepted=0;accepted<Integer.parseInt(args[1]);s++){
     var d=new ArrayList<>(DeckFactory.create());Collections.shuffle(d,new Random(s));
     var h=d.subList(0,13);var main=main(h);
     if(!h.contains(M)||!h.contains(Joker.INSTANCE)||suit(h,main).size()<4)continue;
     accepted++;
     try(var cash=ChipEvaluation.bind(CASH,ME)){
       opts(0);var v=start(d).discardView(ME);var auto=planner.chooseSampled(v,List.of(NT));var fixed=fixed(h,main);
       System.out.printf("SOURCE\t%d\t%s\t%s\t%s%n",s,d.subList(0,10),d.subList(10,13),d.subList(13,53));
       for(boolean q:List.of(false,true))for(int ix=0;ix<3;ix++){
         int a=2*((ix+(int)(s%3))%3);play(s,d,fixed,q,a,"fixed");play(s,d,auto,q,a,"sampled-prep");
       }
     }catch(RuntimeException e){System.out.printf("ERROR\t%d\t%s%n",s,e);}
   }
 }
}
