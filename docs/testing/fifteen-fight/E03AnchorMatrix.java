package mighty.ai.preparation;

import java.util.*;
import java.util.logging.*;
import mighty.ai.evaluation.PreparedRoundEvaluator;
import mighty.data.CardParser;
import mighty.game.Seat;
import mighty.game.round.ChipEvaluation;
import mighty.game.friend.CardFriend;
import mighty.model.Card;

/** Deterministic candidate inventory, plus separately labelled no-clock and live selections. */
public final class E03AnchorMatrix {
  static String key(PreparationPlan p) {
    return p.contract()+"|"+p.friend()+"|"+p.discarded().stream().map(Card::toCode).sorted().toList()
        +"|"+p.openingLead()+"|"+p.secondLead()+"|"+p.publicReturn()+"|"+p.lateTossMain();
  }
  static void auditBurial(mighty.game.observation.DiscardView v, CardFriend ca) throws Exception {
    var explorer=new DiscardPlanExplorer(false);
    var nested=Arrays.asList(DiscardPlanExplorer.class.getDeclaredClasses());
    var handClass=nested.stream().filter(x->x.getSimpleName().equals("Hand")).findFirst().orElseThrow();
    var altClass=nested.stream().filter(x->x.getSimpleName().equals("ContestedSideAlternatives")).findFirst().orElseThrow();
    var handCtor=handClass.getDeclaredConstructors()[0]; handCtor.setAccessible(true);
    var altCtor=altClass.getDeclaredConstructors()[0]; altCtor.setAccessible(true);
    Object alternatives=altCtor.newInstance(v,true);
    var generate=handClass.getDeclaredMethod("generate"); generate.setAccessible(true);
    var prefer=DiscardPlanExplorer.class.getDeclaredMethod("prefer",DiscardPlanExplorer.Candidate.class,DiscardPlanExplorer.Candidate.class);
    prefer.setAccessible(true);
    var candidates=new ArrayList<DiscardPlanExplorer.Candidate>();
    for(String mud:List.of("H4 HK SJ","D8 H4 SJ")) {
      var buried=CardParser.parseList(mud);
      var kept=v.hand().stream().filter(c->!buried.contains(c)).toList();
      var lines=Arrays.stream(mighty.model.Suit.values()).map(x->DiscardLine.analyze(x,v.contract().trump(),kept,buried)).toList();
      var result=new LinkedHashMap<DiscardPlanExplorer.Purpose,DiscardPlanExplorer.Candidate>();
      Object hand=handCtor.newInstance(explorer,v,List.of(v.contract()),kept,buried,lines,
          lines.get(mighty.model.Suit.CLUB.ordinal()),result,new LinkedHashMap<>(),alternatives,false);
      generate.invoke(hand);
      var route=result.values().stream().filter(c->c.plan().friend().equals(ca)
          && c.plan().openingLead().orElseThrow().equals(CardParser.parse("DA"))
          && c.plan().secondLead().orElseThrow().equals(CardParser.parse("C4"))).findFirst().orElseThrow();
      candidates.add(route);
      System.out.printf("BURIAL-MERGE\t%s\tloss=%d\trecovery=%d\tburiedPoints=%d\t%s%n",
          mud,route.estimatedLosses(),route.recoveryTops(),route.buriedPoints(),route.purpose());
    }
    System.out.printf("BURIAL-MERGE\tsame-key=%s\tprefer-bury-HK=%s%n",
        candidates.get(0).purpose().equals(candidates.get(1).purpose()),
        prefer.invoke(null,candidates.get(0),candidates.get(1)));
  }
  public static void main(String[] args) throws Exception {
    var executable=PreparationPlanner.class.getDeclaredMethod("executablePlan",DiscardPlanExplorer.Candidate.class);
    executable.setAccessible(true);
    var ca=new CardFriend(CardParser.parse("CA"));
    var mode=args.length==0?"inventory":args[0];
    var log=Logger.getLogger("mighty.ai.contract");
    log.setLevel(Level.FINE); log.setUseParentHandlers(false);
    var handler = new Handler() {
      public void publish(LogRecord r){
        String m=r.getMessage();
        if(m.startsWith("E02")&&!m.startsWith("E02 shortlisted")|| m.startsWith("D06")||m.startsWith("E03"))
          System.out.println("TRACE\t"+m);
      }
      public void close(){}
      public void flush(){}
    };
    handler.setLevel(Level.FINE); log.addHandler(handler);
    var seats=java.util.stream.IntStream.range(0,5).mapToObj(Seat::new).toList();
    var balances=new LinkedHashMap<Seat,Integer>(); seats.forEach(s->balances.put(s,40));
    var table=new ChipEvaluation.Table(seats,balances,0);
    for(int mask=0;mask<4;mask++){
      if(args.length>1 && Integer.parseInt(args[1])!=mask) continue;
      boolean d04=(mask&1)!=0,d06=(mask&2)!=0;
      System.setProperty("mighty.experimental.noTrumpNamedAcePromotion",Boolean.toString(d04));
      System.setProperty(FriendEntryPlanning.OPTION,Boolean.toString(d06));
      boolean joint=args.length<3 || Boolean.parseBoolean(args[2]);
      System.setProperty(JointContractPlanning.OPTION,Boolean.toString(joint));
      var r=E01Trace.round(false);
      var v=r.discardView(seats.get(0));
      var h=r.contractHistory();
      if(mode.equals("live") || mode.equals("noclock")) {
        try(var ledger=ChipEvaluation.bind(table,seats.get(0))){
          var start=System.nanoTime();
          System.out.printf("BEGIN\t%d\t%s\tjoint=%s%n",mask,mode,joint);
          var planner=mode.equals("noclock")?
              new PreparationPlanner(new PreparedRoundEvaluator(()->0L)):new PreparationPlanner();
          var p=planner.choose(v,h.get(0),h);
          var executed=PreparedRoundEvaluator.resolvePreparation(r,p);
          System.out.printf(Locale.ROOT,"SELECT\t%d\t%s\t%.3f\t%s\t%s\t%s\t%s\t%s\texact=%b%n",
              mask,mode,(System.nanoTime()-start)/1e6,r.contract(),executed.friend(),executed.discarded(),
              executed.openingLead(),executed.secondLead(),p.exactFriend());
        }
        continue;
      }
      if(d04) auditBurial(v, ca);
      var candidates=new DiscardPlanExplorer(!mode.equals("no-burial-prune")).explore(v,h.get(0));
      var ordered=candidates.stream().sorted(Comparator.comparing((DiscardPlanExplorer.Candidate c)->c.plan().publicReturn().isPresent())
          .thenComparing(c->!c.plan().contract().equals(v.contract()))
          .thenComparing(DiscardPlanExplorer.preference(v))).toList();
      var ranked=new ArrayList<PreparationPlan>();
      for(var c:ordered)ranked.add((PreparationPlan)executable.invoke(null,c));
      // retainedEntry is structurally inactive for this 16NT anchor.
      var retained=PreparationPlanner.class.getDeclaredMethod("retainedEntry",v.getClass(),List.class);
      retained.setAccessible(true);
      if (((Optional<?>)retained.invoke(null,v,h)).isPresent()) throw new AssertionError("retained entry not modelled");
      var incumbent=ranked.stream().filter(p->p.contract().equals(v.contract())).findFirst().orElseThrow();
      var entries=d06?FriendEntryPlanning.candidates(v,h,incumbent):List.<PreparationPlan>of();
      var reps=JointContractPlanning.representatives(v,h,ranked);
      System.out.printf("SUMMARY\t%d\texplorer=%d\tCA=%d\tD06=%d\tCA=%d\tE02=%d\tCA=%d%n",
          mask,ranked.size(),ranked.stream().filter(p->p.friend().equals(ca)).count(),entries.size(),
          entries.stream().filter(p->p.friend().equals(ca)).count(),reps.size(),
          reps.stream().filter(p->p.friend().equals(ca)).count());
      for(int i=0;i<ranked.size();i++)System.out.printf("EXPLORER\t%d\t%d\t%s\t%s%n",mask,i,key(ranked.get(i)),ordered.get(i).purpose());
      for(int i=0;i<entries.size();i++)System.out.printf("D06\t%d\t%d\t%s%n",mask,i,key(entries.get(i)));
      for(int i=0;i<reps.size();i++)System.out.printf("E02\t%d\t%d\t%s%n",mask,i,key(reps.get(i)));
    }
  }
}
