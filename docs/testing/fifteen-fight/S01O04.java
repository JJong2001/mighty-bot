package mighty.ai.bidding;
import java.util.*;
import mighty.ai.play.*;
import mighty.ai.play.opposition.OppositionSuitSharing;
import mighty.ai.preparation.*;
import mighty.game.*;
import mighty.game.bidding.*;
import mighty.game.friend.*;
import mighty.game.observation.View;
import mighty.game.round.*;
import mighty.game.rule.*;
import mighty.game.setting.SettingProof;
import mighty.game.trick.*;
import mighty.model.*;

/** S01 role-isolated O04; single-threaded, one option scope per actual acting View. */
public final class S01O04 extends O04Replay {
  record Key(View view,boolean integrated,boolean o04) {}
  record Frame(int seat,int trick,boolean enabled,boolean eligible,String action,String guard) {}
  record Score(List<Frame> frames,List<Integer> actual,int team,boolean made,boolean backrun,int friend) {}
  static String compact(PublicPlay p){return p.seat().index()+":"+p.action().card().toCode();}
  static Score run(Map<Seat,List<Card>> h,List<Card> k,BiddingState auction,D06PolicyReplay.Plan p,
      List<String> opening,int target,int arm,String name,int row,Map<Key,PlayDecision> cache) {
    D08ResearchFlags.configure(arm>=3);
    var r=RoundState.start(ORDER,(BiddingResult)auction.result().orElseThrow(),h,k,auction.history());
    r.takeKitty(ME);
    for(var b:p.beforeDiscard())r.reviseContract(ME,b);
    r.discard(ME,p.buried());
    for(var b:p.beforeFriend())r.reviseContract(ME,b);
    r.chooseFriend(ME,p.friend());
    p.lead().ifPresent(x->r.planOpeningLeads(ME,x,p.second(),p.toss()));
    var frames=new ArrayList<Frame>();
    int n=0;try(var led=ChipEvaluation.bind(LEDGER,ME);var draw=ChipEvaluation.withDraw(h,k)){
      while(r.phase()==GamePhase.PLAY){
        var v=r.currentView();
        int actor=v.self().index();
        boolean on=v.role()==Role.OPPOSITION&&(arm==1&&actor==target||arm==2||arm==3);
        System.setProperty(FLAG,Boolean.toString(on));
        if(SettingProof.canDeclare(v)){r.declareSetting(v.self());break;}
        var key=new Key(v,arm>=3,on);
        var decision=cache==null?PLAY.recommend(v):cache.computeIfAbsent(key,k0->PLAY.recommend(v));
        var a=decision.action();
        if(v.self().equals(ME)&&v.trick().isEmpty()&&v.context().history().size()==n&&n<opening.size())
          a=p(opening.get(n++));
        boolean eligible=OppositionSuitSharing.applies(v);
        if(eligible&&!on)throw new AssertionError("leak");
        String guard=decision.reason().contains("guard=")?decision.reason().substring(decision.reason().indexOf("guard=")):"";
        if(!guard.isBlank()&&(!on||v.role()!=Role.OPPOSITION))throw new AssertionError("guards crossed seat scope");
        if(name.equals("d08-15")&&(arm<=4)) {
          var f=new PlayFacts(v);
          System.out.printf("TRACE\t%d\t%d\t%d\t%b\t%b\t%s\t%s\t%s\t%s\t%s%n",row,arm,
              v.trickNumber().value(),on,eligible,v.self().index(),v.hand(),v.trick().stream().map(S01O04::compact).toList(),
              a,guard.isBlank()?"-":guard);
        }
        frames.add(new Frame(actor,v.trickNumber().value(),on,eligible,a.toString(),guard));
        r.play(new PublicPlay(v.self(),a));
      }
      var e=r.result().orElseThrow();
      int f=e.friend().orElseThrow().index();
      return new Score(frames,SEATS.stream().map(s->ChipEvaluation.projection(e,false,s).immediate()).toList(),
          e.teamPoints(),e.succeeded(),e.teamPoints()<=e.contract().points()-10,f);
    }
  }
  static void board(Map<Seat,List<Card>> h,List<Card> k,BiddingState au,D06PolicyReplay.Plan p,List<String> prefix,
      String name,int row,String shape) {
    int friend=h.entrySet().stream().filter(e->p.friend() instanceof CardFriend cf&&e.getValue().contains(cf.card()))
        .mapToInt(e->e.getKey().index()).findFirst().orElseThrow();
    int target=1+Math.floorMod(row,3);if(target>=friend)target++;
    var all=new ArrayList<Score>();
    Map<Key,PlayDecision> cache=Boolean.getBoolean("mighty.study.s01.noMemo")?null:new HashMap<>();
    for(int a=0;a<5;a++)all.add(run(h,k,au,p,prefix,target,a,name,row,cache));
    for(int a=0;a<5;a++){
      var s=all.get(a);var b=all.get(a==3?4:0);
      int divergence=-1;
      for(int i=0;i<Math.min(s.frames.size(),b.frames.size());i++){
        var x=s.frames.get(i);var y=b.frames.get(i);
        if(x.seat!=y.seat||!x.action.equals(y.action)){divergence=i;break;}
      }
      String detail=divergence<0?"-":s.frames.get(divergence)+" <- "+b.frames.get(divergence);
      long guard=s.frames.stream().filter(q->!q.guard.isBlank()).count();
      String flags=s.frames.stream().filter(q->q.enabled).map(q->""+q.seat).distinct().sorted().reduce("",String::concat);
      String eligible=s.frames.stream().filter(q->q.eligible).map(q->""+q.seat).distinct().sorted().reduce("",String::concat);
      var o=SEATS.stream().mapToInt(Seat::index).filter(x->x!=0&&x!=s.friend).mapToDouble(s.actual::get).average().orElseThrow();
      System.out.printf(Locale.ROOT,"BOARD\t%s\t%d\t%d\t%s\t%d\t%d\t%d\t%d\t%d\t%.6f\t%d\t%b\t%b\t%d\t%d\t%s\t%s\t%s\t%s%n",
          name,row,p.contract().points(),shape,a,target,s.actual.get(target),s.actual.get(0),s.actual.get(s.friend),o,s.team,s.made,s.backrun,
          divergence,guard,flags,eligible,s.actual,detail);
    }
  }
  static void route(O05Replay.Layout l,String name,int row,boolean lower) {
    var r=l.route();
    var target=lower?new Bid(16+Math.floorMod(row/2,4),Trump.NO_TRUMP):r.end();
    var aw=lower?target:r.initial();
    var plan=new D06PolicyReplay.Plan(!aw.equals(target)?List.of(target):List.of(),List.of(),r.mud(),
        new CardFriend(r.friend()),Optional.empty(),Optional.empty(),Optional.empty(),target,0);
    board(l.hands(),l.kitty(),award(aw),plan,r.prefix(),name,row,l.stratum());
  }
  public static void main(String[] args) {
    var mode=args[0];int n=Integer.parseInt(args[1]);
    if(mode.equals("d08-15")) {
      for(int draw=0;draw<n;draw++){
        var i=E03Independent.draw(E03Independent.shape(15),15,draw);
        board(i.hands(),i.kitty(),i.auction(),D08IntegratedPreparation.fixed(15,false),List.of(),mode,draw,"historical");
      }
      return;
    }
    if(mode.equals("d05")){
      var pool=E02Anchor.source("cond-off.tsv",32);
      for(int row=0;row<n;row++){
        var i=pool.get(row);var bid=row%2==0?N20:AWARD;
        var plan=new D06PolicyReplay.Plan(bid.equals(N20)?List.of(C20,N20):List.of(),List.of(),MUD,
            new CardFriend(card("CA")),Optional.empty(),Optional.empty(),Optional.empty(),bid,0);
        board(i.hands(),i.kitty(),auction(),plan,List.of("DA","C4"),mode,row,"Q6-CA");
      }
      return;
    }
    for(int row=0;row<n;row++){
      long seed=mode.equals("o05")?62339451L:860428651L;
      route(O05Replay.independent(row,seed),mode,row,!mode.equals("o05")&&row%2!=0);
    }
  }
}
