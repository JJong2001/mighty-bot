package mighty.ai.bidding;
import mighty.ai.play.PlayFacts;
import mighty.ai.play.RulePlayPolicy;
import java.nio.file.*;
import java.util.*;
import java.util.stream.*;
import mighty.ai.evaluation.PreparedRoundEvaluator;
import mighty.ai.preparation.PreparationPlan;
import mighty.data.CardParser;
import mighty.game.*;
import mighty.game.action.*;
import mighty.game.bidding.*;
import mighty.game.friend.*;
import mighty.game.round.*;
import mighty.game.setting.SettingProof;
import mighty.game.trick.*;
import mighty.game.deal.DeckFactory;
import mighty.model.*;
public class D16SideLossReplay {
 static final String FLAG="mighty.experimental.declarerNoTrumpSideLoss";
 static final List<Seat> SEATS=IntStream.range(0,5).mapToObj(Seat::new).toList();
 static final Seat SELF=SEATS.get(0);
 static final PlayOrder ORDER=PlayOrder.from(new TableLayout(GameMode.FIVE_PLAYER,SEATS),Set.copyOf(SEATS));
 static final RulePlayPolicy POLICY=new RulePlayPolicy();
 static StandardCard card(String x){return (StandardCard)CardParser.parse(x);}
 static void run(Map<Seat,List<Card>> hands,List<Card> kitty,List<PublicBid> auction,int arm,int deal,boolean trial){
   var award=new Bid(16,Trump.NO_TRUMP);
   var round=RoundState.start(ORDER,new BiddingResult(SELF,award),hands,kitty,auction);
   var chips=new ChipEvaluation.Table(SEATS,Map.of(SEATS.get(0),40,SEATS.get(1),40,SEATS.get(2),40,SEATS.get(3),40,SEATS.get(4),40),0);
   try(var ledger=ChipEvaluation.bind(chips,SELF);var draw=ChipEvaluation.withDraw(hands,kitty)){
     round.takeKitty(SELF);
     PreparedRoundEvaluator.applyPreparation(round,new PreparationPlan(award,
       CardParser.parseList("DK DJ SJ"),new CardFriend(card("CA")),"D16 diagnostics",
       Optional.of(card(arm==4?"C2":"HA")),arm==4?Optional.empty():Optional.of(card("C2"))));
     while(round.phase()==GamePhase.PLAY){
       var v=round.currentView();
       if(SettingProof.canDeclare(v)){round.declareSetting(v.self());break;}
       System.setProperty(FLAG,Boolean.toString(arm==1 && v.self().equals(SELF)));
       var action=trial? POLICY.chooseForContractTrial(v):POLICY.choose(v);
       if(v.self().equals(SELF)&&(arm==2||arm==3)){
         String forced=null;
         if(arm==3 && v.trick().size()>0 && v.trick().get(0).seat().index()==2){
           var lead=v.trick().get(0).action().card().toCode();
           if(lead.equals("CQ"))forced="C3";
           if(lead.equals("CJ"))forced="C6";
         }
         if(v.trickNumber().value()==6 && v.trick().isEmpty())forced="H4";
         if(forced!=null){
           var special=new StandardPlay(card(forced),false);
           if(new PlayFacts(v).legalActions().contains(special)) action=special;
         }
       }
       if(deal==0 && v.self().equals(SELF))
         System.out.printf("SELF\t%d\t%s\t%d\t%s\t%s%n",arm,trial,v.trickNumber().value(),v.hand(),action);
       round.play(new PublicPlay(v.self(),action));
     }
     var r=round.result().orElseThrow();
     System.out.printf("RESULT\t%d\t%d\t%s\t%d\t%d\t%s%n",deal,arm,trial,r.teamPoints(),
       ChipEvaluation.projection(r,false,SELF).immediate(),round.history().stream().map(t->t.cards().stream().map(p->p.seat().index()+":"+p.action().card().toCode()).toList()+">"+t.winner().index()).toList());
   }
 }
 public static void main(String[] args)throws Exception{
   var row=Files.readAllLines(Path.of(args[0])).stream().filter(s->s.startsWith("N5\tNT\t")).findFirst().orElseThrow().split("\t");
   var hands=new LinkedHashMap<Seat,List<Card>>();
   for(int i=0;i<5;i++)hands.put(SEATS.get(i),CardParser.parseList(row[5+i]));
   var kitty=CardParser.parseList(row[2]);
   var auction=Arrays.stream(row[4].split(",")).map(s->{var f=s.split(":");return new PublicBid(SEATS.get(Integer.parseInt(f[0])),f[1].equals("PASS")?BidPass.INSTANCE:new BidOffer(new Bid(Integer.parseInt(f[1]),Trump.valueOf(f[2]))));}).toList();
   for(int i=0;i<5;i++)for(boolean trial:new boolean[]{false,true})run(hands,kitty,auction,i,0,trial);
   int fresh=args.length>1?Integer.parseInt(args[1]):0;
   var pool=new ArrayList<>(DeckFactory.create());
   pool.removeAll(hands.get(SELF));pool.removeAll(kitty);
   var rng=new Random(174295810L);
   var distinct=new HashSet<String>();
   for(int n=1;n<=fresh;n++){
     int attempts=0;
     while(true){
       Collections.shuffle(pool,rng);
       if(++attempts>50_000)throw new IllegalStateException("conditioning limit");
       if(!new FirstBidPolicy(BiddingHand.from(pool.subList(0,10))).genuine(new Bid(16,Trump.HEART)))continue;
       String key=IntStream.range(0,4).mapToObj(x->pool.subList(x*10,x*10+10)
           .stream().map(Card::toCode).sorted().toList()).toList().toString();
       if(distinct.add(key))break;
     }
     var paired=new LinkedHashMap<Seat,List<Card>>();
     paired.put(SELF,hands.get(SELF));
     for(int j=1;j<5;j++)paired.put(SEATS.get(j),List.copyOf(pool.subList((j-1)*10,j*10)));
     for(int arm:new int[]{0,1})for(boolean trial:new boolean[]{false,true})run(paired,kitty,auction,arm,n,trial);
   }
 }
}
