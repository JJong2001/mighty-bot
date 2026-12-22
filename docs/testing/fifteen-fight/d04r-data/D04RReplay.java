package mighty.ai.preparation;

import java.util.*;
import java.util.logging.*;
import mighty.ai.PersonalStrategyDefaults;
import mighty.ai.evaluation.PreparedRoundEvaluator;
import mighty.ai.play.RulePlayPolicy;
import mighty.application.round.RoundService;
import mighty.data.CardParser;
import mighty.game.*;
import mighty.game.bidding.*;
import mighty.game.deal.DeckFactory;
import mighty.game.friend.*;
import mighty.game.observation.DiscardView;
import mighty.game.round.*;
import mighty.game.rule.Rules;
import mighty.model.*;

/** Offline, paired D04-R study. Fixed paths are diagnostics, not production rules. */
public final class D04RReplay {
  static final Seat ME=new Seat(0);
  static final List<Seat> SEATS=List.of(ME,new Seat(1),new Seat(2),new Seat(3),new Seat(4));
  static final PlayOrder ORDER=PlayOrder.from(new TableLayout(GameMode.FIVE_PLAYER,SEATS),Set.copyOf(SEATS));
  static final Bid BID=new Bid(16,Trump.NO_TRUMP);
  static final ChipEvaluation.Table TABLE=new ChipEvaluation.Table(SEATS,Map.of(ME,40,SEATS.get(1),40,SEATS.get(2),40,SEATS.get(3),40,SEATS.get(4),40),0);
  static final String D04="mighty.experimental.noTrumpNamedAcePromotion";
  static final RoundService LIVE=RoundService.strategic();
  static final RoundService QUICK=new RoundService(new RuleDiscardPolicy(),new RuleFriendPolicy(),new RulePlayPolicy()::chooseForContractTrial);
  static final List<PublicBid> AUCTION=List.of(new PublicBid(ME,new BidOffer(BID)),new PublicBid(SEATS.get(1),BidPass.INSTANCE),new PublicBid(SEATS.get(2),BidPass.INSTANCE),new PublicBid(SEATS.get(3),BidPass.INSTANCE),new PublicBid(SEATS.get(4),BidPass.INSTANCE));
  record Form(String id,List<Card> own,List<Card> kitty,Suit primary,StandardCard call,StandardCard side) {
    List<Card> seen(){var x=new ArrayList<>(own);x.addAll(kitty);return x;}
    StandardCard ace(){return new StandardCard(primary,Rank.ACE);}
  }
  record Arm(PreparationPlan plan,boolean old,boolean d04){}
  record Outcome(int chips,int nominal,int points,boolean makes,boolean back, String friend,int friendSeat,int friendWins,
      int returnMain,int mainCash,int mainHeld,boolean allMainCash,int blockersRemoved,String mighty,String joker,
      String opening,String history){}
  static StandardCard card(String code){return (StandardCard)CardParser.parse(code);}
  static List<Form> forms(){
    var out=new ArrayList<Form>();
    out.add(new Form("E",CardParser.parseList("SA CQ CJ CT C8 C6 HA H8 H6 JK"),CardParser.parseList("D2 D3 S4"),Suit.CLUB,card("C6"),card("HA")));
    for(int i=0;i<32;i++){
      var rng=new Random(301980001L+i*113L);
      Suit primary=List.of(Suit.CLUB,Suit.DIAMOND,Suit.HEART).get(i%3);
      Rank top=List.of(Rank.QUEEN,Rank.KING,Rank.JACK,Rank.QUEEN).get(i%4);
      int len=4+(i/4)%4;
      // J-top 4 omitted in favor of J-top 5; preserve diverse 4/5/6/7 lengths.
      if(top==Rank.JACK&&len==4)len=5;
      var ranks=new ArrayList<>(Arrays.stream(Rank.values()).filter(r->r.value()<top.value()).toList());
      Collections.shuffle(ranks,rng);
      var my=new ArrayList<Card>();my.add(new StandardCard(primary,top));
      for(int r=0;r<len-1;r++)my.add(new StandardCard(primary,ranks.get(r)));
      // Always a nonpoint call card, not the Joker call itself.
      var gun=Rules.gun(Trump.NO_TRUMP);
      var lows=my.stream().filter(c->c instanceof StandardCard s&&s.points()==0&&!s.equals(gun)).map(c->(StandardCard)c).toList();
      if(lows.isEmpty()){my.set(my.size()-1,new StandardCard(primary,Rank.TWO));}
      var call=my.stream().filter(c->c instanceof StandardCard s&&s.points()==0&&!s.equals(gun)).map(c->(StandardCard)c).min(Comparator.comparingInt(s->s.rank().value())).orElseThrow();
      int special=i%8;
      if(special!=6)my.add(card("SA"));
      if(special!=7)my.add(Joker.INSTANCE);
      Suit sideSuit=primary==Suit.HEART?Suit.DIAMOND:Suit.HEART;
      StandardCard side=null;
      if(i%5!=0&&my.size()<10){side=new StandardCard(sideSuit,Rank.ACE);my.add(side);}
      var pool=new ArrayList<>(DeckFactory.create());
      // No hidden top cards in kitty; fixed burden is genuinely external. If special absent, keep it external.
      pool.removeAll(my);pool.removeIf(c->c instanceof StandardCard s&&(s.suit()==primary||s.equals(card("SA")))||c==Joker.INSTANCE);
      Collections.shuffle(pool,rng);while(my.size()<10)my.add(pool.remove(0));
      // Some randomly filled hands also have ordinary side A.
      if(side==null)side=my.stream().filter(c->c instanceof StandardCard s&&s.rank()==Rank.ACE&&s.suit()!=primary&&!s.equals(card("SA"))).map(c->(StandardCard)c).findFirst().orElse(null);
      Collections.shuffle(pool,rng);var kitty=List.copyOf(pool.subList(0,3));
      out.add(new Form("I"+String.format("%02d",i+1),List.copyOf(my),kitty,primary,call,side));
    }
    return out;
  }
  static void flags(boolean old,boolean d04){
    for(String key:List.of(PersonalStrategyDefaults.D15_R,PersonalStrategyDefaults.D08_R2,PersonalStrategyDefaults.D16,
        PersonalStrategyDefaults.D18_R,PersonalStrategyDefaults.D20_R,PersonalStrategyDefaults.F11))System.setProperty(key,Boolean.toString(!old));
    System.setProperty(D04,Boolean.toString(d04));
    for(String key:List.of(PersonalStrategyDefaults.D20,"mighty.experimental.noTrumpOrdinaryRaiseProof","mighty.experimental.weakNoTrumpRecoveryAlternatives"))System.setProperty(key,"false");
  }
  static PreparationPlan fixed(Form f,String kind,List<Card> bury){
    var kept=new ArrayList<>(f.seen());kept.removeAll(bury);
    if(!kept.contains(f.call())||kept.contains(f.ace())||bury.contains(f.ace()))return null;
    var friend=kind.equals("FIRST")?SpecialFriend.FIRST_TRICK:new CardFriend(f.ace());
    boolean side=kind.equals("SIDE");
    if(side&&(f.side()==null||!kept.contains(f.side())))return null;
    return new PreparationPlan(BID,bury,friend,"D04-R offline "+kind,Optional.of(side?f.side():f.call()),side?Optional.of(f.call()):Optional.empty()).withExactFriend();
  }
  static List<List<Card>> burials(Form f,List<DiscardPlanExplorer.Candidate> inv,String kind){
    var out=new LinkedHashSet<List<Card>>();
    out.add(f.kitty());
    // Candidate inventory ranks diverse legal burials before a disjoint training comparison.
    for(var c:inv){
      if(c.purpose().primary()!=f.primary())continue;
      var p=c.plan();if(!p.contract().equals(BID)||fixed(f,kind,p.discarded())==null)continue;
      var keep=new ArrayList<>(f.seen());keep.removeAll(p.discarded());
      long line=keep.stream().filter(x->x instanceof StandardCard sc&&sc.suit()==f.primary()).count();
      long original=f.own().stream().filter(x->x instanceof StandardCard sc&&sc.suit()==f.primary()).count();
      if(line<original||f.own().contains(card("SA"))&&!keep.contains(card("SA"))||f.own().contains(Joker.INSTANCE)&&!keep.contains(Joker.INSTANCE))continue;
      var sorted=p.discarded().stream().sorted(Comparator.comparing(Card::toCode)).toList();
      out.add(sorted);
      if(out.size()>=3)break;
    }
    return List.copyOf(out);
  }
  static PreparationPlan optimize(Form f,String kind,List<DiscardPlanExplorer.Candidate> inv,int k){
    PreparationPlan best=null;long bestScore=Long.MIN_VALUE;
    for(var bury:burials(f,inv,kind)){
      var p=fixed(f,kind,bury);
      if(p==null)continue;
      long score=0;for(int j=0;j<4;j++)score+=replay(f,p,false,303040000L+k*1000L+j).chips();
      if(score>bestScore){best=p;bestScore=score;}
    }
    return best;
  }
  static String code(Card c){return c.toCode();}
  static String cards(Collection<Card> cs){return cs.stream().map(Card::toCode).reduce((a,b)->a+" "+b).orElse("");}
  static Outcome replay(Form f,PreparationPlan p,boolean live,long seed){
    var pool=new ArrayList<>(DeckFactory.create());pool.removeAll(f.seen());Collections.shuffle(pool,new Random(seed));
    var hands=new LinkedHashMap<Seat,List<Card>>();hands.put(ME,f.own());
    for(int s=1;s<5;s++)hands.put(SEATS.get(s),List.copyOf(pool.subList((s-1)*10,s*10)));
    try(var ledger=ChipEvaluation.bind(TABLE,ME);var draw=ChipEvaluation.withDraw(hands,f.kitty())){
      var r=RoundState.start(ORDER,new BiddingResult(ME,BID),hands,f.kitty(),AUCTION);r.takeKitty(ME);
      PreparedRoundEvaluator.applyPreparation(r,p);
      var service=live?LIVE:QUICK;
      while(r.phase()!=GamePhase.FINISHED)service.advance(r);
      var result=r.result().orElseThrow();var projected=ChipEvaluation.projection(result,r.friendSelection().orElseThrow()==SpecialFriend.NONE,ME);
      var fseat=result.friend();int fw=0,returned=0,mainCash=0,mainHeld=0,blockers=0;boolean entry=false;
      var kept=new ArrayList<>(f.seen());kept.removeAll(p.discarded());
      for(Card c:kept)if(c instanceof StandardCard sc&&sc.suit()==f.primary())mainHeld++;
      var top=kept.stream().filter(c->c instanceof StandardCard sc&&sc.suit()==f.primary()).map(c->(StandardCard)c).max(Comparator.comparingInt(sc->sc.rank().value())).orElse(f.call());
      var external=new HashSet<StandardCard>();
      for(var rank:Rank.values())if(rank.value()>top.rank().value()){
        var c=new StandardCard(f.primary(),rank);
        if(!f.seen().contains(c))external.add(c);
      }
      String mighty="-",joker="-";StringBuilder hh=new StringBuilder();int ti=0;
      for(var tr:r.history()){
        ti++;
        var first=tr.cards().get(0);var winner=tr.winner();
        var leadSuit=Rules.conditionsFor(result.contract().trump(),new TrickNumber(ti),first.action()).leadSuit();
        if(entry&&fseat.filter(first.seat()::equals).isPresent()&&leadSuit==f.primary())returned++;
        if(fseat.filter(winner::equals).isPresent()){fw++;entry=true;}
        for(var play:tr.cards()){
          Card c=play.action().card();
          if(external.remove(c))blockers++;
          if(play.seat().equals(ME)){
            if(c.equals(Rules.mighty(result.contract().trump())))mighty=ti+":"+leadSuit+":"+first.seat().index()+":"+winner.index();
            if(c==Joker.INSTANCE)joker=ti+":"+leadSuit+":"+first.seat().index()+":"+winner.index()+":"+play.action();
            if(c instanceof StandardCard sc&&sc.suit()==f.primary()&&winner.equals(ME)&&leadSuit==f.primary())mainCash++;
          }
        }
        hh.append(ti).append(":").append(tr.cards().stream().map(x->x.seat().index()+"/"+x.action().card().toCode()+"/"+x.action()).toList()).append(">").append(winner.index()).append(";");
      }
      return new Outcome(projected.immediate(),projected.nominal(),result.teamPoints(),result.succeeded(),
          result.teamPoints()<=result.contract().points()-10,r.friendSelection().orElseThrow().toString(),fseat.map(Seat::index).orElse(-1),
          fw,returned,mainCash,mainHeld,mainCash>=mainHeld-1,blockers,mighty,joker,
          r.history().get(0).cards().get(0).action().card().toCode(),hh.toString());
    }
  }
  public static void main(String[] args){
    boolean live=!args[0].equals("quick");int start=Integer.parseInt(args[1]),end=Integer.parseInt(args[2]),n=Integer.parseInt(args[3]);
    boolean oldAll=args.length>4&&args[4].equals("oldall");
    boolean lean=args.length>4&&args[4].equals("lean");
    var all=forms();
    Logger log=Logger.getLogger("mighty.ai.contract");log.setLevel(Level.FINE);log.setUseParentHandlers(false);
    Handler handler=new Handler(){public void publish(LogRecord r){
      var m=r.getMessage();if(m.contains("PREPARED")||m.contains("DISCARD")||m.contains("SAMPLED_FINALISTS")||m.contains("NO_COMPLETED")||m.contains("INSUFFICIENT")||m.contains("FINAL_SETTLEMENT")||m.startsWith("LOWER_SETTLEMENT")||m.startsWith("PROVISIONAL_BEST")||m.startsWith("TIED")||m.startsWith("MAIN_SUIT_RISK"))System.out.println("TRACE\t"+m);
    }public void flush(){}public void close(){}};
    handler.setLevel(Level.FINE);log.addHandler(handler);
    for(int k=start;k<Math.min(end,all.size());k++){
      var f=all.get(k);var view=new DiscardView(ME,BID,f.seen(),AUCTION);var arms=new LinkedHashMap<String,Arm>();
      System.out.printf("FORM\t%s\t%s\t%s\t%s\t%s\t%s\n",f.id(),cards(f.own()),cards(f.kitty()),f.primary(),f.call(),f.side());
      List<DiscardPlanExplorer.Candidate> inv=List.of();
      for(String name:List.of("BASE","D04","OLD","OLD_D04")){
        boolean old=name.startsWith("OLD"),d04=name.endsWith("D04");
        if(old&&live&&(lean||k>0&&!oldAll))continue;
        flags(old,d04);long t=System.nanoTime();
        try(var ledger=ChipEvaluation.bind(TABLE,ME)){
          var planner=args[0].equals("noclock")?new PreparationPlanner(new PreparedRoundEvaluator(()->0L)):new PreparationPlanner();var plan=live?planner.choose(view,BID,List.of(BID)):planner.chooseSampledConfirmed(view,List.of(BID));
          arms.put(name,new Arm(plan,old,d04));
          System.out.printf("SELECT\t%s\t%s\t%s\t%d\t%s\n",f.id(),live,name,System.nanoTime()-t,plan);
          if(!old){
            var explorer=new DiscardPlanExplorer();
            var inventory=(live?explorer.explore(view,BID):explorer.sampledCandidates(view,BID)).stream().filter(c->c.plan().contract().equals(BID)).sorted(DiscardPlanExplorer.preference(view)).toList();
            var named=inventory.stream().filter(c->c.plan().friend().equals(new CardFriend(f.ace()))).toList();
            System.out.printf("CAND\t%s\t%s\t%s\t%d\t%d\t%s\n",f.id(),live,name,inventory.size(),named.size(),named.stream().map(c->inventory.indexOf(c)+":"+c.purpose().route()+":"+c.plan()).toList());
            if(d04)inv=inventory;
          }
        }
      }
      flags(false,false);
      for(String name:List.of("FIRST","NAMED","SIDE")){
        var p=fixed(f,name,f.kitty());if(p==null)continue;
        arms.put(name,new Arm(p,false,false));
        if(k==0&&!lean) {arms.put(name+"_ON",new Arm(p,false,true));arms.put(name+"_OLD",new Arm(p,true,false));}
        var optimized=lean?null:optimize(f,name,inv,k);if(optimized!=null)arms.put("OPT_"+name,new Arm(optimized,false,false));
      }
      for(var e:arms.entrySet())System.out.printf("PLAN\t%s\t%s\t%s\t%s\n",f.id(),live,e.getKey(),e.getValue().plan());
      for(int j=0;j<n;j++){
        long seed=304100000L+k*10000L+j;
        var memo=new HashMap<List<Object>,Outcome>();
        for(var e:arms.entrySet()){
          var arm=e.getValue();flags(arm.old(),arm.d04());var p=arm.plan();
          boolean effectiveD04=arm.d04()&&p.friend() instanceof CardFriend cf&&cf.card() instanceof StandardCard sc&&sc.rank()==Rank.ACE;
          var key=lean?List.<Object>of(arm.old(),effectiveD04,p.contract(),new HashSet<>(p.discarded()),p.friend(),p.openingLead(),p.secondLead(),p.publicReturn(),p.lateTossMain()):List.<Object>of(arm);
          var o=memo.computeIfAbsent(key,a->replay(f,p,live,seed));
          System.out.printf("PLAY\t%s\t%s\t%d\t%s\t%d\t%d\t%d\t%b\t%b\t%s\t%d\t%d\t%d\t%d\t%d\t%b\t%d\t%s\t%s\t%s\t%s\n",
            f.id(),live,seed,e.getKey(),o.chips(),o.nominal(),o.points(),o.makes(),o.back(),o.friend(),o.friendSeat(),o.friendWins(),o.returnMain(),o.mainCash(),o.mainHeld(),o.allMainCash(),o.blockersRemoved(),o.mighty(),o.joker(),o.opening(),o.history());
        }
        System.out.flush();
      }
    }
  }
}