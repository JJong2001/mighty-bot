package mighty.ai.play;

import java.io.*;
import java.util.*;
import java.util.logging.*;
import mighty.ai.evaluation.PreparedRoundEvaluator;
import mighty.ai.preparation.*;
import mighty.game.*;
import mighty.game.bidding.*;
import mighty.game.deal.DeckFactory;
import mighty.game.friend.SpecialFriend;
import mighty.game.round.*;
import mighty.game.setting.SettingProof;
import mighty.game.trick.PublicPlay;
import mighty.model.*;

public final class FinalNoTrumpIndependent {
  static final Seat ME=new Seat(0);
  static final RulePlayPolicy POLICY=new RulePlayPolicy();
  static final String[] FLAGS={"mighty.experimental.declarerFriendWinnerYieldRefined",
    "mighty.experimental.declarerMightyJokerRotation","mighty.experimental.declarerNoTrumpSideLoss",
    "mighty.experimental.noTrumpLongMainFullReturn"};
  static void set(int arm) { for(int i=0;i<FLAGS.length;i++)System.setProperty(FLAGS[i],""+(arm>i)); }
  static RoundState start(List<Card> d,Bid nt) {
    var r=PreparedRoundEvaluator.createRound(d.subList(0,10),nt,d.subList(10,13),d.subList(13,53),
      List.of(new PublicBid(ME,new BidOffer(nt))));
    r.takeKitty(ME); return r;
  }
  static boolean deadline, fallback;
  static final Handler DIAGNOSTICS=new Handler() {
    public void publish(LogRecord r) {
      String m=r.getMessage().toLowerCase(Locale.ROOT);
      boolean time=m.contains("time limit")||m.contains("timeout")||m.contains("deadline")
        ||m.contains("exceeded its limit")||m.contains("incomplete comparison");
      if(time){deadline=true; if(m.contains("keeping")||m.contains("fallback")) fallback=true;}
    }
    public void flush(){}
    public void close(){}
  };
  static void play(long seed,List<Card>d,Bid nt,PreparationPlan p,int arm,boolean q) {
    var r=start(d,nt);
    set(arm);PreparedRoundEvaluator.applyPreparation(r,p);
    var path=new ArrayList<String>();var interventions=new ArrayList<String>();
    int ours=0;long elapsed=0;
    while(r.phase()!=GamePhase.FINISHED) {
      var v=r.currentView();boolean mine=v.self().equals(ME);
      if(!q && SettingProof.canDeclare(v)){r.declareSetting(v.self());path.add("SETTING:"+v.self());continue;}
      set(mine?arm:0);
      long t=System.nanoTime();
      var a=q?POLICY.chooseForContractTrial(v):POLICY.choose(v);
      if(mine){
        elapsed+=System.nanoTime()-t;ours++;
        if(arm>0){
          set(arm-1);
          var previous=q?POLICY.chooseForContractTrial(v):POLICY.choose(v);
          if(!previous.equals(a))interventions.add(path.size()+":"+previous+">"+a);
        }
      }
      path.add(v.self().index()+":"+a);r.play(new PublicPlay(v.self(),a));
    }
    set(0);var e=r.result().orElseThrow();
    var pay=ChipEvaluation.projection(e,p.friend()==SpecialFriend.NONE,ME);
    System.out.printf("RESULT\t%d\t%d\t%s\t%d\t%d\t%b\t%b\t%d\t%d\t%d\t%s\t%s%n",
      seed,arm,q?"trial":"live",pay.immediate(),e.teamPoints(),e.succeeded(),
      e.teamPoints()<=e.contract().points()-10,ours,elapsed,interventions.size(),interventions,path);
  }
  public static void main(String[] args)throws Exception {
    System.setOut(new PrintStream(args[0],java.nio.charset.StandardCharsets.UTF_8));
    var logger=Logger.getLogger("mighty.ai.contract");
    logger.setUseParentHandlers(false);logger.setLevel(Level.FINE);logger.addHandler(DIAGNOSTICS);
    var planner=new PreparationPlanner();
    long start=args.length>2?Long.parseLong(args[2]):2091040380L;
    for(long s=start,n=0;n<Integer.parseInt(args[1]);s++){
      var deck=new ArrayList<>(DeckFactory.create());
      Collections.shuffle(deck,new Random(s));
      var h=deck.subList(0,13);var main=D15IndependentReplay.main(h);
      var suit=D15IndependentReplay.suit(h,main);
      if(!h.contains(D15IndependentReplay.M)||!h.contains(Joker.INSTANCE)||suit.size()<4)continue;
      n++; var nt=new Bid(n%2==0?17:16,Trump.NO_TRUMP);
      System.out.printf("SOURCE\t%d\t%d\t%s\t%s\t%s\t%s%n",n,s,nt,deck.subList(0,10),deck.subList(10,13),deck.subList(13,53));
      System.out.flush();
      try(var cash=ChipEvaluation.bind(D15IndependentReplay.CASH,ME)){
        for(int i=0;i<5;i++) {
          int arm=(i+Math.floorMod(s,5))%5;
          try {
            set(arm);var v=start(deck,nt).discardView(ME);deadline=false;fallback=false;
            long t=System.nanoTime();var p=planner.choose(v,nt,List.of(nt));long ns=System.nanoTime()-t;
            System.out.printf("PREP\t%d\t%d\t%d\t%s\t%s\t%s%n",s,arm,ns,
              deadline?"reported":"unknown",fallback?"reported":"unknown",p);
            play(s,deck,nt,p,arm,false);play(s,deck,nt,p,arm,true);
          }catch(RuntimeException e){System.out.printf("ERROR\t%d\t%d\t%s%n",s,arm,e);}
          System.out.flush();
        }
      }
    }
  }
}
