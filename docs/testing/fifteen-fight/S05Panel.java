package mighty.ai.bidding;
import java.util.*;
import java.util.stream.*;
import mighty.application.round.RoundService;
import mighty.game.*;
import mighty.game.bidding.*;
import mighty.game.deal.*;
import mighty.game.friend.SpecialFriend;
import mighty.game.observation.BiddingView;
import mighty.game.round.*;
import mighty.model.*;

public class S05Panel {
 static final String P="mighty.experimental.";
 static final List<String> FLAGS=List.of("noTrumpRebidPaths","noTrumpNamedAcePromotion","friendEntryPlanning",
     "trialJokerRecovery","declarerJokerManagement","friendJokerManagement","oppositionJokerManagement",
     "oppositionSuitSharing","jointContractPlanning","preserveOperationalBurials");
 static final List<Seat> SEATS=IntStream.range(0,5).mapToObj(Seat::new).toList();
 static final Seat FOCUS=SEATS.get(0);
 static final Map<Seat,Integer> CASH=SEATS.stream().collect(Collectors.toMap(s->s,s->40));
 static final ChipEvaluation.Table TABLE=new ChipEvaluation.Table(SEATS,CASH,0);
 static final PlayOrder ORDER=PlayOrder.from(new TableLayout(GameMode.FIVE_PLAYER,SEATS),Set.copyOf(SEATS));
 static String mask() {return FLAGS.stream().map(f->Boolean.getBoolean(P+f)?"1":"0").collect(Collectors.joining());}
 static String install(Set<String> enabled) {
    for(var flag:FLAGS) System.setProperty(P+flag,Boolean.toString(enabled.contains(flag)));
    String expected=FLAGS.stream().map(f->enabled.contains(f)?"1":"0").collect(Collectors.joining());
    if(!mask().equals(expected))throw new AssertionError("profile property mismatch");
    return expected;
 }
 static Set<String> active(String scope,Seat actor,Set<String> flags){
    return scope.equals("all") || scope.equals("solo") && actor.equals(FOCUS) ? flags : Set.of();
 }
 static void run(int index,String scope,Set<String> flags)throws Exception{
   long seed=74251000L+index;
   var rng=new Random(seed);var first=SEATS.get(rng.nextInt(5));var deck=new ArrayList<>(DeckFactory.create());Collections.shuffle(deck,rng);
   var hands=new LinkedHashMap<Seat,List<Card>>();
   for(int i=0;i<5;i++)hands.put(SEATS.get(i),List.copyOf(deck.subList(10*i,10*(i+1))));
   var kitty=List.copyOf(deck.subList(50,53));
   var state=BiddingState.start(new DealParticipants(DealFormat.FIVE_PLAYER_OPENING,SEATS),first);
   long start=System.nanoTime();String phase="BID";
   System.out.println("START\t"+index+"\t"+seed+"\t"+scope+"\tfirst="+first.index()+"\tlayout="+deck.stream().map(Card::toCode).toList().hashCode());
   try {
    var bidding=new RuleBiddingPolicy(); int step=0;
    while(!state.isFinished()){
       if(++step>80)throw new IllegalStateException("auction bound");
       Seat who=state.currentSeat().orElseThrow();String expected=install(active(scope,who,flags));
       var trace=new AuctionDiagnostics();long t=System.nanoTime();BiddingAction action;
       try(var ledger=ChipEvaluation.bind(TABLE,who)){
          action=bidding.choose(new BiddingView(who,hands.get(who),40,state),trace);
       } finally {
          if(trace.worker!=null){trace.worker.join(5000);if(trace.worker.isAlive()){
             System.out.println("ABORT\t"+index+"\tBID_WORKER_ACTIVE\t"+who.index());System.exit(2);
          }}
       }
       if(!mask().equals(expected))throw new AssertionError("profile changed inside bid");
       System.out.println("ACT\t"+index+"\tBID\t"+who.index()+"\t"+expected+"\t"+action+"\t"+trace.stop+"\t"+(System.nanoTime()-t)/1000000);
       state=state.submit(new PublicBid(who,action),hands.get(who),40);
    }
    var outcome=state.result().orElseThrow();
    if(!(outcome instanceof BiddingResult award)){
       System.out.println("NO_ROUND\t"+index+"\t"+scope+"\t"+outcome+"\t"+(System.nanoTime()-start)/1000000);return;
    }
    var round=RoundState.start(ORDER,award,hands,kitty,state.history());
    install(Set.of());
    var service=RoundService.strategic();
    try(var ledger=ChipEvaluation.bind(TABLE,award.declarer());var draw=ChipEvaluation.withDraw(hands,kitty)){
      for(int n=0;round.phase()!=GamePhase.FINISHED;n++){
        if(n>55)throw new IllegalStateException("round phase bound");
        phase=round.phase().name();var who=round.currentSeat().orElseThrow();String expected=install(active(scope,who,flags));long t=System.nanoTime();
        int completed=round.history().size();
        service.advance(round);
        var played=round.history().size()>completed ? round.history().get(completed).cards() : round.currentTrick();
        var detail=phase.equals("PLAY") ? played.isEmpty() ? "setting-or-terminal" : played.get(played.size()-1).toString() : round.friendSelection().toString();
        if(!mask().equals(expected))throw new AssertionError("profile changed inside round action");
        System.out.println("ACT\t"+index+"\t"+phase+"\t"+who.index()+"\t"+expected+"\t"+round.contract()+"\t"+detail+"\t"+(System.nanoTime()-t)/1000000);
      }
      var result=round.result().orElseThrow();var solo=round.friendSelection().orElseThrow()==SpecialFriend.NONE;
      var chips=SEATS.stream().map(s->ChipEvaluation.projection(result,solo,s).immediate()).toList();
      var nominal=SEATS.stream().map(s->ChipEvaluation.projection(result,solo,s).nominal()).toList();
      var friend=result.friend().map(Seat::index).orElse(-1);
      System.out.println("RESULT\t"+index+"\t"+scope+"\t"+award.declarer().index()+"\t"+friend+"\t"+award.contract()+"\t"+result.contract()+"\t"+result.teamPoints()+"\t"+chips+"\t"+nominal+"\t"+(System.nanoTime()-start)/1000000);
    }
   }catch(Exception e){System.out.println("INCOMPLETE\t"+index+"\t"+scope+"\t"+phase+"\t"+e+"\t"+(System.nanoTime()-start)/1000000);}
   finally{install(Set.of());}
 }
 public static void main(String[] args)throws Exception{
   for (String excluded : List.of("oppositionDefenseDeadline","oppositionResidualSuit","sharedPreparationDeadline","cacheCompletedRiskProofs")) System.setProperty(P+excluded,"false");
   String scope=args[0];if(!Set.of("base","solo","all","panel").contains(scope))throw new IllegalArgumentException(scope);
   var profile=args[1].equals("ALL")?Set.copyOf(FLAGS):args[1].equals("-")?Set.<String>of():Set.of(args[1].split(","));
   if(!FLAGS.containsAll(profile))throw new IllegalArgumentException(profile.toString());
   int from=Integer.parseInt(args[2]),to=Integer.parseInt(args[3]);if(from<0||to>32||from>=to)throw new IllegalArgumentException("require range in 0..32");
   System.out.println("METHOD\tsame Java RNG layouts per index; strictly serial profile lease; timed worker joined; simulated rivals may inherit caller profile");
   for(int i=from;i<to;i++) {
     if(!scope.equals("panel")){ run(i,scope,profile);continue; }
     var arms=List.of("base","solo","all");
     for(int j=0;j<3;j++){
       var arm=arms.get((i+j)%3);
       run(i,arm,arm.equals("base")?Set.of():profile);
     }
   }
 }
}
