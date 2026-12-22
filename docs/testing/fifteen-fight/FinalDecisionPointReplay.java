package mighty.ai.play;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import mighty.ai.evaluation.PreparedRoundEvaluator;
import mighty.ai.preparation.PreparationPlan;
import mighty.game.GamePhase;
import mighty.game.action.Action;
import mighty.game.friend.SpecialFriend;
import mighty.game.round.ChipEvaluation;
import mighty.game.setting.SettingProof;
import mighty.game.trick.PublicPlay;
import mighty.model.*;
import mighty.data.CardParser;
import static mighty.ai.play.D15RReplay.*;

public final class FinalDecisionPointReplay {
 static final String[] SWITCHES={NoTrumpFriendWinnerYield.REFINED,NoTrumpMightyJokerRotation.OPTION,
   "mighty.experimental.declarerNoTrumpSideLoss",D15};
 static void flags(int arm) {
   opts(0);
   for(int i=0;i<SWITCHES.length;i++)System.setProperty(SWITCHES[i],String.valueOf(arm==i));
 }
 record Result(int points,int chips,boolean made,boolean backrun,int count,long nanos,List<String> trace,String changed){}
 static Result play(List<Card>d,PreparationPlan p,boolean q,int arm,int only) {
   var r=start(d);PreparedRoundEvaluator.applyPreparation(r,p);
   int n=0;long ns=0;String change="-";var ts=new ArrayList<String>();
   try(var cash=ChipEvaluation.bind(CASH,ME)){
     while(r.phase()==GamePhase.PLAY){
       var v=r.currentView();
       if(!q && SettingProof.canDeclare(v)){r.declareSetting(v.self());continue;}
       boolean own=v.self().equals(ME);
       flags(own&&(only<0||ts.size()==only)?arm:-1);
       long t=System.nanoTime();var a=choice(v,q);if(own){n++;ns+=System.nanoTime()-t;}
       if(own && arm>=0 && change.equals("-") && (only<0||ts.size()==only)){
         flags(-1);Action baseline=choice(v,q);
         if(!baseline.equals(a)) change=ts.size()+":"+baseline+">"+a;
       }
       ts.add(v.self().index()+":"+a);r.play(new PublicPlay(v.self(),a));
     }
     var e=r.result().orElseThrow();
     return new Result(e.teamPoints(),ChipEvaluation.projection(e,false,ME).immediate(),e.succeeded(),e.teamPoints()<=e.contract().points()-10,n,ns,ts,change);
   }
 }
 static void emit(String mode,long seed,boolean q,int arm,Result r,PreparationPlan p){
   System.out.printf("%s\t%d\t%b\t%d\t%d\t%d\t%b\t%b\t%d\t%d\t%s\t%s\t%s%n",
     mode,seed,q,arm,r.points(),r.chips(),r.made(),r.backrun(),r.count(),r.nanos(),r.changed(),p,r.trace());
 }
 public static void main(String[] args)throws Exception{
   System.setOut(new PrintStream(args[1],java.nio.charset.StandardCharsets.UTF_8));
   for(String line:Files.readAllLines(Path.of(args[0])))if(line.startsWith("SOURCE\t")){
     var row=line.split("\t");long seed=Long.parseLong(row[1]);
     var d=new ArrayList<Card>();
     for(int i=2;i<=4;i++)d.addAll(CardParser.parseList(row[i].replaceAll("[\\[\\],]","")));
     var h=d.subList(0,13);var p=fixed(h,D15RReplay.main(h));
     if(seed==2076122314L)p=new PreparationPlan(NT,CardParser.parseList("H10 H4 H5"),SpecialFriend.FIRST_TRICK,
       "2314 matched original",Optional.of((StandardCard)CardParser.parse("C4")));
     if(seed==2076122494L)p=new PreparationPlan(NT,CardParser.parseList("H5 HQ S5"),SpecialFriend.FIRST_TRICK,
       "2494 matched original",Optional.of((StandardCard)CardParser.parse("C3")));
     for(boolean q:List.of(false,true)){
       emit("BASE",seed,q,-1,play(d,p,q,-1,-1),p);
       for(int a=0;a<SWITCHES.length;a++){
         var r=play(d,p,q,a,-1);emit("POLICY",seed,q,a,r,p);
         if(!r.changed().equals("-")){
           int ix=Integer.parseInt(r.changed().split(":")[0]);
           emit("FIRST_ONLY",seed,q,a,play(d,p,q,a,ix),p);
         }
       }
     }
   }
 }
}
