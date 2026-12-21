package mighty.ai.bidding;
import java.util.*;
import mighty.ai.play.*;
import mighty.ai.preparation.*;
import mighty.ai.evaluation.*;
import mighty.game.*;
import mighty.game.action.*;
import mighty.game.bidding.*;
import mighty.game.deal.*;
import mighty.game.friend.*;
import mighty.game.observation.View;
import mighty.game.round.*;
import mighty.game.rule.*;
import mighty.game.trick.*;
import mighty.model.*;

public final class D08Cohort extends D05 {
  static final int[] ARMS={0,1};
  static final RulePlayPolicy POLICY=new RulePlayPolicy();
  record Deal(Map<Seat,List<Card>> hands,List<Card> kitty,Bid award,PreparationPlan plan,String stratum,boolean expiry){}
  record Frame(int move,Seat actor,int trick,Action choice,Action alternative,boolean ally,boolean forced,
    List<Card> hand,List<PublicPlay> present,int points,long ns){}
  static void flags(int mask,boolean old){
    String only=System.getProperty("mighty.study.d08.only","");
    D08ResearchFlags.configure(only.isEmpty()&&mask==1);
    if(mask==1&&!only.isEmpty())for(String k:only.split(","))System.setProperty("mighty.experimental."+k,"true");
  }
  static Deal archived(Map<Seat,List<Card>> h,List<Card> k,String shape,String mode){
    boolean expiry=mode.startsWith("expiry");
    var end=expiry?N20:AWARD;
    var p=new PreparationPlan(end,MUD,new CardFriend(card(mode.equals("seed")?"HA":"CA")),"D08 matched study",
        Optional.of(card(mode.equals("seed")?"H5":"DA")),
        mode.equals("seed")?Optional.empty():Optional.of(card("C4")),expiry?Optional.of(Suit.CLUB):Optional.empty());
    if(mode.equals("d06"))p=new PreparationPlan(N20,mighty.data.CardParser.parseList("D8 HK SJ"),new CardFriend(card("HA")),"D06 exact legal entry",Optional.of(card("DA")),Optional.of(card("H4")),Optional.of(Suit.CLUB));
    return new Deal(h,k,AWARD,p,shape,expiry);
  }
  static Deal independent(int row){
    var l=O05Replay.independent(row,3407056241L);
    var route=l.route();
    var aw=row%4==0?route.initial():new Bid(15+row%6,row%3==0?route.initial().trump():Trump.NO_TRUMP);
    PreparationPlan plan;
    if(row%4==0) plan=new PreparationPlan(route.end(),route.mud(),new CardFriend(route.friend()),"holdout",
        Optional.empty(),Optional.empty(),Optional.of(Suit.valueOf(aw.trump().name())));
    else {
      var d=new Deal(l.hands(),l.kitty(),aw,null,l.stratum(),false);
      try(var ledger=ChipEvaluation.bind(LEDGER,ME)){
        var raw=start(d);
        plan=PLANNER.chooseSampledKeeping(raw.discardView(ME));
      }
    }
    return new Deal(l.hands(),l.kitty(),aw,plan,l.stratum(),false);
  }
  static RoundState start(Deal d){
    var a=d.award().equals(AWARD)?auction():D06PolicyReplay.soloAward(d.award());
    var r=RoundState.start(ORDER,(BiddingResult)a.result().orElseThrow(),d.hands(),d.kitty(),a.history());
    r.takeKitty(ME);return r;
  }
  static List<Action> run(Deal d,int row,String mode,boolean cheap,int mask,boolean old,
      List<Action> prefix,Frame fork,boolean probe){
    flags(mask,old);
    var r=start(d);
    var actions=new ArrayList<Action>();var frames=new ArrayList<Frame>();
    try(var ledger=ChipEvaluation.bind(LEDGER,ME);var draw=ChipEvaluation.withDraw(d.hands(),d.kitty())){
      PreparedRoundEvaluator.applyPreparation(r,d.plan());
      while(r.phase()==GamePhase.PLAY){
        var v=r.currentView();int k=actions.size();
        long start=System.nanoTime();
        Action a;
        if(fork!=null&&k<=fork.move())a=k==fork.move()?fork.alternative():prefix.get(k);
        else{
          a=d.expiry()?D05Expiry.lead(v,"CA","C4"):null;
          if(a==null&&d.expiry()&&((mode.equals("expiry9")&&v.trickNumber().value()<9)||(v.context().history().size()==2&&!v.trick().isEmpty())))a=D05Expiry.tail(v);
          if(a==null||!new PlayFacts(v).legalActions().contains(a))a=cheap?POLICY.chooseForContractTrial(v):POLICY.choose(v);
        }
        long elapsed=System.nanoTime()-start;
        var mighty=Rules.mighty(v.contract().trump());
        if(v.hand().contains(mighty)&&fork==null){
          var f=new PlayFacts(v);
          var ordinary=f.winningActions().stream().filter(x->x.card() instanceof StandardCard&&!x.card().equals(mighty)).findFirst()
            .or(()->f.legalActions().stream().filter(x->x.card() instanceof StandardCard&&!x.card().equals(mighty)).findFirst());
          var special=f.legalActions().stream().filter(x->x.card().equals(mighty)).findFirst();
          var joker=f.winningActions().stream().filter(x->x.card()==Joker.INSTANCE).findFirst()
            .or(()->f.legalActions().stream().filter(x->x.card()==Joker.INSTANCE).findFirst());
          var alt=a.card().equals(mighty)?ordinary:special;
          boolean ally=f.allyWinning();
          boolean forced=f.legalActions().stream().allMatch(x->x.card().equals(mighty));
          frames.add(new Frame(k,v.self(),v.trickNumber().value(),a,alt.orElse(null),ally,forced,
              v.hand(),List.copyOf(v.trick()),f.trickPoints(),elapsed));
          if(probe&&a.card().equals(mighty)&&joker.isPresent())
            frames.add(new Frame(k,v.self(),v.trickNumber().value(),a,joker.orElseThrow(),ally,forced,
                v.hand(),List.copyOf(v.trick()),f.trickPoints(),elapsed));
        }
        actions.add(a);r.play(new PublicPlay(v.self(),a));
      }
      var o=r.result().orElseThrow();Seat fr=o.friend().orElse(null);
      var j=r.history().stream().flatMap(t->t.cards().stream()).filter(x->x.action().card().equals(Rules.mighty(r.contract().trump()))).findFirst().orElse(null);
      var seat=j==null?ME:j.seat();String role=j==null?"not-played":seat.equals(ME)?"declarer":seat.equals(fr)?"friend":"opposition";
      boolean solo=r.friendSelection().orElseThrow()==SpecialFriend.NONE;
      var dec=ChipEvaluation.projection(o,solo,ME);var actor=ChipEvaluation.projection(o,solo,seat);
      int jt=0;boolean jw=false;
      for(var t:r.history())if(t.cards().stream().anyMatch(x->x.action().card().equals(Rules.mighty(r.contract().trump())))){jt=t.number().value();jw=t.winner().equals(seat);}
      System.out.printf("BOARD\t%s\t%d\t%s\t%b\t%d\t%b\t%d\t%s\t%s\t%s\t%d\t%b\t%d\t%d\t%d\t%d\t%d\t%b\t%s%n",
        mode,row,d.stratum(),cheap,mask,old,fork==null?-1:fork.move(),r.contract(),role,seat.index(),jt,jw,
        o.teamPoints(),dec.immediate(),dec.nominal(),actor.immediate(),actor.nominal(),o.succeeded(),actions);
      if(jt>0) {
        final int mt=jt;
        var h=r.history();int next=mt<h.size()?h.get(mt).winner().index():-1;
        int again=h.stream().filter(t->t.number().value()>mt&&t.winner().equals(seat)).mapToInt(t->t.number().value()).findFirst().orElse(0);
        int jt2=h.stream().filter(t->t.cards().stream().anyMatch(p->p.action().card()==Joker.INSTANCE)).mapToInt(t->t.number().value()).findFirst().orElse(0);
        System.out.printf("FLOW\t%s\t%d\t%b\t%d\t%d\t%s\t%d\t%d\t%d\t%d\t%d%n",
          mode,row,cheap,mask,fork==null?-1:fork.move(),role,mt,jt2,next,again,h.get(mt-1).points());
      }
      if(fork!=null)System.out.printf("FORK\t%s\t%d\t%b\t%d\t%d\t%s\t%s\t%d%n",mode,row,cheap,mask,fork.move(),fork.choice(),fork.alternative(),actor.immediate());
      for(var f:frames)System.out.printf("MVIEW\t%s\t%d\t%b\t%d\t%b\t%s\t%d\t%d\t%s\t%s\t%b\t%b\t%d\t%d\t%s\t%s%n",
        mode,row,cheap,mask,old,role,f.move(),f.trick(),f.choice(),f.alternative(),f.ally(),f.forced(),f.points(),f.ns(),f.hand(),f.present());
      if(probe&&mask==0)for(var f:frames.stream().filter(z->z.alternative()!=null)
          .filter(z->z.choice().card().equals(Rules.mighty(r.contract().trump()))||z.trick()>=3).limit(3).toList())
        run(d,row,mode,cheap,mask,old,actions,f,false);
    }
    return actions;
  }
  public static void main(String[] args){
    boolean matrix=Boolean.parseBoolean(args[2]);String mode=args[0];int n=Integer.parseInt(args[1]);
    var enabled=matrix&&args.length>3?Arrays.stream(args[3].split(",")).mapToInt(Integer::parseInt).toArray():matrix?ARMS:new int[]{0};
    var deck=new ArrayList<>(DeckFactory.create());Collections.shuffle(deck,new Random(17501482));
    var own=List.copyOf(deck.subList(0,10));var k=List.copyOf(deck.subList(50,53));
    var unseen=new ArrayList<>(DeckFactory.create());unseen.removeAll(own);unseen.removeAll(k);var rng=new Random(40160531);
    var ids=args.length>=5?Set.of(args[4].split(",")):Set.<String>of();
    for(int i=0;i<n;i++){
      flags(0,false);
      Deal d;
      if(mode.equals("fresh"))d=independent(i);
      else if(mode.equals("toss17")) {
        var init=mighty.data.CardParser.parseList("S5 DK DA H2 H8 HA C4 CK CA JK");
        var rest=new ArrayList<Card>(DeckFactory.create());rest.removeAll(init);
        Collections.shuffle(rest,new Random(90557317L+i*17));
        var kitty=new ArrayList<Card>();for(var c:rest)if(c!=card("SA")&&!c.equals(card("SA"))&&kitty.size()<3)kitty.add(c);rest.removeAll(kitty);
        var hands=new LinkedHashMap<Seat,List<Card>>();hands.put(ME,init);
        for(int t=1;t<5;t++)hands.put(SEATS.get(t),List.copyOf(rest.subList((t-1)*10,t*10)));
        var aw=new Bid(17,Trump.NO_TRUMP);
        d=new Deal(hands,kitty,aw,new PreparationPlan(aw,kitty,new CardFriend(card("SA")),"toss17 reference",
          Optional.of(card("CA")),Optional.of(card("CK"))),"17NT-Mighty-friend-fixed",false);
      }
      else if(mode.equals("opp")) {
        var l=O05Replay.independent(3*i,703037141L);
        var jok=l.hands().entrySet().stream().filter(e->e.getValue().contains(card("SA"))).mapToInt(e->e.getKey().index()).findFirst().orElseThrow();
        var named=l.hands().entrySet().stream().filter(e->!e.getKey().equals(ME)&&e.getKey().index()!=jok)
          .flatMap(e->e.getValue().stream()).filter(c->c instanceof StandardCard&&c.points()>0).findFirst().orElseThrow();
        var aw=new Bid(16+i%3,i%3==0?Trump.HEART:Trump.NO_TRUMP);
        d=new Deal(l.hands(),l.kitty(),aw,new PreparationPlan(aw,l.route().mud(),new CardFriend(named),
          "role-conditioned fixture",Optional.empty(),Optional.empty()),"opposition-conditioned",false);
      }
      else {
        var h=new LinkedHashMap<Seat,List<Card>>();h.put(ME,own);
        do{
          Collections.shuffle(unseen,rng);
          for(int s=1;s<5;s++)h.put(SEATS.get(s),List.copyOf(mode.equals("seed")?deck.subList(s*10,s*10+10):unseen.subList((s-1)*10,s*10)));
        }while(!mode.equals("seed")&&!cases.stream().allMatch(cs->new FirstBidPolicy(BiddingHand.from(morph(h,cs).get(RIVAL))).genuine(THREAT)));
        d=archived(mode.equals("seed")?h:morph(h,mode.startsWith("expiry")?"3":mode.equals("d06")?"2":Integer.toString(i%3+1)),k,mode.startsWith("expiry")?"Q7":"D05-Q5/Q6/Q7",mode);
      }
      if(!ids.isEmpty()&&!ids.contains(Integer.toString(i)))continue;
      System.out.printf("PLAN\t%s\t%d\t%s\t%s%n",mode,i,d.award(),d.plan());
      for(boolean cheap:new boolean[]{false,true}){
        for(int mask:enabled)run(d,i,mode,cheap,mask,false,List.of(),null,!Boolean.getBoolean("mighty.study.d08.noFork"));

      }
    }
  }
}
