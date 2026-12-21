package mighty.ai.bidding;

import java.util.*;
import java.util.logging.*;
import java.util.function.LongSupplier;
import mighty.ai.preparation.*;
import mighty.ai.play.RulePlayPolicy;
import mighty.ai.evaluation.PreparedRoundEvaluator;
import mighty.application.round.RoundPreparation;
import mighty.game.GamePhase;
import mighty.game.round.*;
import mighty.game.observation.DeclarerInfo;
import mighty.game.trick.PublicPlay;
import mighty.game.setting.SettingProof;

/** S03 exact policy entry with real or frozen (sample-budget only) evaluator clock. */
public final class S03Preparation extends D05 {
  static final String[] KEYS={"noTrumpNamedAcePromotion","friendEntryPlanning","jointContractPlanning","preserveOperationalBurials"};
  static final int[] COMBOS={0,1,2,3,4,12,7,15};
  static final int[] ARCH={0,3,5,11,15,24,31,37};
  static final RulePlayPolicy PLAY=new RulePlayPolicy();
  static String phase,cohort;
  static int row,arm;
  static void flags(int mask){
    D08ResearchFlags.configure(false);
    for(int i=0;i<KEYS.length;i++)System.setProperty("mighty.experimental."+KEYS[i],Boolean.toString((mask&(1<<i))!=0));
  }
  static void logger(){
    var l=Logger.getLogger("mighty.ai.contract");
    l.setLevel(Level.FINE);l.setUseParentHandlers(false);
    l.addHandler(new Handler(){
      public void publish(LogRecord r){
        var t=r.getMessage();
        if(t.startsWith("E02 ")||t.startsWith("E03 ")||t.startsWith("E04 ")||t.startsWith("D06 ")||
            t.startsWith("PREPARED_UPGRADE_CONFIRM")||t.startsWith("SAMPLED_FINALISTS")||
            t.startsWith("INSUFFICIENT_PAIRED_EVIDENCE")||t.startsWith("FINAL_SETTLEMENT")||
            t.startsWith("FINAL_PREPARATION")||t.startsWith("CONFIRMED_PLAN")||
            t.startsWith("EXPLICIT_FRIEND_ALTERNATIVE")||t.contains("NAMED_ACE")||t.contains("PROMOTION_FRIEND"))
          System.out.printf("TRACE\t%s\t%s\t%d\t%d\t%s%n",phase,cohort,row,arm,t);
      }
      public void flush(){System.out.flush();}
      public void close(){flush();}
    });
  }
  static PreparationPlanner planner(LongSupplier clock){
    try{
      var c=PreparationPlanner.class.getDeclaredConstructor(PreparedRoundEvaluator.class);
      c.setAccessible(true);
      return c.newInstance(PreparedRoundEvaluator.withResearchClock(clock));
    }catch(ReflectiveOperationException e){throw new IllegalStateException(e);}
  }
  static D06PolicyReplay.Plan prepare(D06PolicyReplay.Input i,int mask,boolean fixed){
    flags(mask);
    try(var l=ChipEvaluation.bind(LEDGER,ME)){
      var r=D06PolicyReplay.start(i);
      var prep=new RoundPreparation(planner(fixed?()->0L:System::nanoTime),new RuleFriendPolicy());
      var prior=r.contractHistory().size();
      long begin=System.nanoTime();
      prep.discard(r,b->r.reviseContract(ME,b),cards->r.discard(ME,cards));
      long half=System.nanoTime();
      int n=r.contractHistory().size();
      prep.chooseFriend(r,b->r.reviseContract(ME,b),f->r.chooseFriend(ME,f));
      long end=System.nanoTime();
      var history=r.contractHistory();
      var info=(DeclarerInfo)r.currentView().privateInfo();
      System.out.printf("WALL\t%s\t%s\t%d\t%d\t%d\t%d\t%d%n",phase,cohort,row,arm,end-begin,half-begin,end-half);
      return new D06PolicyReplay.Plan(history.subList(prior,n),history.subList(n,history.size()),info.discardedCards(),
          r.friendSelection().orElseThrow(),info.openingLead(),info.secondLead(),info.lateTossMain(),r.contract(),end-begin);
    }
  }
  static D06PolicyReplay.Input source(String group,int n){
    if(group.equals("archive"))return E03Independent.shape(ARCH[n]);
    if(group.equals("anchor")){
      var d=E02Anchor.source("fresh-off.tsv",128).get(0);
      return new D06PolicyReplay.Input(d.hands(),d.kitty(),auction(),List.of(),"16NT E01 Q6 anchor");
    }
    return E03Independent.shape(48+n);
  }
  static D06PolicyReplay.Input holdout(D06PolicyReplay.Input i,String group,int n,int j){
    if(group.equals("anchor")){
      var d=E02Anchor.source("fresh-off.tsv",128).get(96+j);
      return new D06PolicyReplay.Input(d.hands(),d.kitty(),auction(),List.of(),i.shape());
    }
    return E03Independent.draw(i,group.equals("archive")?ARCH[n]:48+n,j);
  }
  record Stats(int points,boolean made,boolean br,int chip,int nominal,int first,int second,int played){}
  static Stats replay(D06PolicyReplay.Input i,D06PolicyReplay.Plan p,int mask){
    flags(0);
    var r=D06PolicyReplay.start(i);
    for(var b:p.beforeDiscard())r.reviseContract(ME,b);
    r.discard(ME,p.buried());for(var b:p.beforeFriend())r.reviseContract(ME,b);
    r.chooseFriend(ME,p.friend());p.lead().ifPresent(c->r.planOpeningLeads(ME,c,p.second(),p.toss()));
    if(!p.contract().equals(r.contract()))throw new AssertionError("replay contract mismatch");
    int played=0;
    try(var l=ChipEvaluation.bind(LEDGER,ME);var d=ChipEvaluation.withDraw(i.hands(),i.kitty())){
      while(r.phase()==GamePhase.PLAY){
        var v=r.currentView();
        // The other four actual players always use shipped flags. Their cards are never input to our policy.
        flags(v.self().equals(ME)?mask:0);
        if(SettingProof.canDeclare(v))r.declareSetting(v.self());
        else r.play(new PublicPlay(v.self(),PLAY.choose(v)));
        played++;
      }
      var o=r.result().orElseThrow();var c=ChipEvaluation.projection(o,p.friend()==mighty.game.friend.SpecialFriend.NONE,ME);
      return new Stats(o.teamPoints(),o.succeeded(),o.teamPoints()<=o.contract().points()-10,c.immediate(),c.nominal(),
        r.history().isEmpty()?-1:r.history().get(0).winner().index(),
        r.history().size()<2?-1:r.history().get(1).winner().index(),played);
    }finally{flags(0);}
  }
  public static void main(String[] args){
    phase=args[0]; cohort=args[1];int start=Integer.parseInt(args[2]),count=Integer.parseInt(args[3]),draws=Integer.parseInt(args[4]);
    var profiles=args.length>5?Arrays.stream(args[5].split(",")).mapToInt(Integer::parseInt).toArray():COMBOS;
    logger();
    System.out.printf("CONFIG\t%s\t%s\t%d\t%d\t%d\t%s%n",phase,cohort,start,count,draws,Arrays.toString(profiles));
    for(row=start;row<start+count;row++){
      flags(0);
      var i=source(cohort,row);var plan=new LinkedHashMap<Integer,D06PolicyReplay.Plan>();
      System.out.printf("START\t%s\t%s\t%d\t%s\t%s\t%s\t%s%n",phase,cohort,row,i.shape(),
        D06PolicyReplay.declaredAward(i),D06PolicyReplay.codes(i.hands().get(ME)),D06PolicyReplay.codes(i.kitty()));
      for(int k=0;k<profiles.length;k++){
        arm=profiles[(k+row)%profiles.length];
        var p=prepare(i,arm,phase.equals("fixed"));plan.put(arm,p);
        System.out.printf("PLAN\t%s\t%s\t%d\t%d\t%s\t%s\t%d%n",phase,cohort,row,arm,p.contract(),E02Independent.planKey(p),p.preparationNanos());
      }
      System.out.printf("PREP_DONE\t%s\t%s\t%d%n",phase,cohort,row);System.out.flush();
      for(int j=0;j<draws;j++){
        var d=holdout(i,cohort,row,j);var memo=new HashMap<List<Object>,Stats>();
        for(var e:plan.entrySet()){
          arm=e.getKey();var p=e.getValue();
          var key=List.of(E02Independent.planKey(p),arm&1);
          var o=memo.computeIfAbsent(key,k->replay(d,p,arm));
          System.out.printf("BOARD\t%s\t%s\t%d\t%d\t%d\t%d\t%d\t%d\t%b\t%b\t%d\t%d\t%d%n",
            phase,cohort,row,j,arm,o.chip(),o.nominal(),o.points(),o.made(),o.br(),o.first(),o.second(),o.played());
        }
      }
      System.out.printf("END\t%s\t%s\t%d%n",phase,cohort,row);System.out.flush();
    }
  }
}
