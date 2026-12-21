package mighty.ai.bidding;

import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.stream.Collectors;
import mighty.ai.play.RulePlayPolicy;
import mighty.ai.preparation.PreparationPlan;
import mighty.ai.evaluation.PreparedRoundEvaluator;
import mighty.ai.play.opposition.OppositionSuitSharing;
import mighty.game.*;
import mighty.game.bidding.*;
import mighty.game.deal.DealFormat;
import mighty.game.deal.DealParticipants;
import mighty.game.deal.DeckFactory;
import mighty.game.friend.*;
import mighty.game.observation.DeclarerInfo;
import mighty.game.round.*;
import mighty.game.rule.Rules;
import mighty.game.setting.SettingProof;
import mighty.game.trick.PublicPlay;
import mighty.model.*;

/** D06 paired ON/OFF preparation replay: preparation is genuinely selected before reading payoff layouts. */
public final class D06PolicyReplay extends D05 {
  static final String FLAG_D06="mighty.experimental.friendEntryPlanning";
  static final String FLAG_O04=OppositionSuitSharing.EXPERIMENT;
  static final RulePlayPolicy POLICY=new RulePlayPolicy();
  record Input(Map<Seat,List<Card>> hands,List<Card> kitty,BiddingState auction,
               List<Bid> startingHistory,String shape) {}
  record Plan(List<Bid> beforeDiscard,List<Bid> beforeFriend,List<Card> buried,FriendSelection friend,
              Optional<StandardCard> lead,Optional<StandardCard> second,Optional<Suit> toss,
              Bid contract,long preparationNanos) {
    List<Object> key() {
      return List.of(beforeDiscard,beforeFriend,buried,friend,lead,second,toss,contract);
    }
  }
  record Outcome(int points,int immediate,int nominal,boolean made,int friend,int callAt,
                 boolean calledWin,int firstFriendWin,int extraWins,Optional<Suit> returnSuit,
                 boolean directRecovery, int mightyAt,int jokerAt,int mainOwnWins,int sideLoss,
                 long playNanos,int played) {}

  static void flags(boolean d06,boolean o04) {
    System.setProperty(FLAG_D06,Boolean.toString(d06));
    System.setProperty(FLAG_O04,Boolean.toString(o04));
  }
  static Bid declaredAward(Input i) {return ((BiddingResult)i.auction().result().orElseThrow()).contract();}
  static RoundState start(Input i) {
    var a=(BiddingResult)i.auction().result().orElseThrow();
    var r=RoundState.start(ORDER,a,i.hands(),i.kitty(),i.auction().history());
    r.takeKitty(ME);
    for(var b:i.startingHistory())r.reviseContract(ME,b);
    return r;
  }
  static Plan prepare(Input i, boolean on, boolean keep) {
    flags(on,false);
    long start=System.nanoTime();
    try(var ledger=ChipEvaluation.bind(LEDGER,ME)) {
      var r=start(i);
      int prior=r.contractHistory().size();
      int discard;
      if(keep) {
        var view=r.discardView(ME);
        var base=PLANNER.chooseSampledKeeping(view);
        var selected=PLANNER.withOptionalNoTrumpPlans(view,r.contractHistory(),base,Boolean.getBoolean("mighty.study.d06.quick"));
        var resolved=PreparedRoundEvaluator.resolvePreparation(r,selected);
        discard=prior+resolved.beforeDiscard().size();
      } else {
        LIVE.advance(r);
        discard=r.contractHistory().size();
        LIVE.advance(r);
      }
      var history=r.contractHistory();
      var info=(DeclarerInfo)r.currentView().privateInfo();
      return new Plan(history.subList(prior,discard),history.subList(discard,history.size()),
          info.discardedCards(),r.friendSelection().orElseThrow(),info.openingLead(),info.secondLead(),
          info.lateTossMain(),r.contract(),System.nanoTime()-start);
    }
  }
  static Outcome play(Input i, Plan prep, boolean o04, boolean cheap) {
    flags(false,o04);
    var r=start(i);
    for(var b:prep.beforeDiscard())r.reviseContract(ME,b);
    r.discard(ME,prep.buried());
    for(var b:prep.beforeFriend())r.reviseContract(ME,b);
    r.chooseFriend(ME,prep.friend());
    prep.lead().ifPresent(c->r.planOpeningLeads(ME,c,prep.second(),prep.toss()));
    if(!r.contract().equals(prep.contract()))throw new IllegalStateException("preparation replay diverged");
    var main=expectedMain(r);
    var keep=new ArrayList<Card>();keep.addAll(r.currentView().hand());
    if(main.isEmpty())main=longShape(keep,r.contract().trump());
    final var target=main;
    int moves=0;
    long playStart=System.nanoTime();
    try(var ledger=ChipEvaluation.bind(LEDGER,ME);var draw=ChipEvaluation.withDraw(i.hands(),i.kitty())) {
      while(r.phase()==GamePhase.PLAY) {
        var v=r.currentView();
        if(SettingProof.canDeclare(v)) {r.declareSetting(v.self());break;}
        if(cheap)r.play(new PublicPlay(v.self(), POLICY.chooseForContractTrial(v)));
        else LIVE.advance(r);
        moves++;
      }
      var result=r.result().orElseThrow();
      var chips=ChipEvaluation.projection(result,prep.friend()==SpecialFriend.NONE,ME);
      int namedAt=0,firstFriendWin=0,wins=0,mightyAt=0,jokerAt=0,mainWins=0,sideLoss=0;
      boolean calledWin=false,recovered=false;
      int f=result.friend().map(Seat::index).orElse(-1);
      Optional<Suit> returned=Optional.empty();
      var hist=r.history();
      for(var t:hist) {
        int tr=t.number().value();
        Suit s=Rules.conditionsFor(r.contract().trump(),t.number(),t.cards().get(0).action()).leadSuit();
        if(t.winner().index()==f){wins++;if(firstFriendWin==0)firstFriendWin=tr;}
        if(prep.friend() instanceof CardFriend named && t.cards().stream().anyMatch(p->p.seat().index()==f
            && p.action().card().equals(named.card()))) {namedAt=tr;calledWin=t.winner().index()==f;}
        if(firstFriendWin>0&&tr==firstFriendWin+1&&t.cards().get(0).seat().index()==f) {
          returned=Optional.of(s); recovered=t.winner().equals(ME);
        }
        var own=t.cards().stream().filter(p->p.seat().equals(ME)).findFirst().orElseThrow().action().card();
        if(own.equals(Rules.mighty(r.contract().trump())))mightyAt=tr;
        if(own instanceof Joker)jokerAt=tr;
        if(t.winner().equals(ME) && own instanceof StandardCard c && target.filter(c.suit()::equals).isPresent()
            && !own.equals(Rules.mighty(r.contract().trump())))mainWins++;
        if(!t.winner().equals(ME)&&t.winner().index()!=f&&target.filter(s::equals).isEmpty())sideLoss+=t.points();
      }
      return new Outcome(result.teamPoints(),chips.immediate(),chips.nominal(),result.succeeded(),f,namedAt,
          calledWin,firstFriendWin,Math.max(0,wins-1),returned,recovered,mightyAt,jokerAt,mainWins,sideLoss,
          System.nanoTime()-playStart,moves);
    }
  }
  static Optional<Suit> expectedMain(RoundState r) {
    if(r.contract().trump()!=Trump.NO_TRUMP)return Optional.empty();
    var h=r.contractHistory();
    for(int j=h.size()-2;j>=0;j--) {
      var b=h.get(j);
      if(b.trump()!=Trump.NO_TRUMP&&b.points()==r.contract().points())
        return Optional.of(Suit.valueOf(b.trump().name()));
    }
    return Optional.empty();
  }
  static Optional<Suit> longShape(List<Card> cards,Trump t) {
    return Arrays.stream(Suit.values()).max(Comparator.comparingLong(s->cards.stream().filter(c->
        c instanceof StandardCard cc&&cc.suit()==s&&!c.equals(Rules.mighty(t))).count()));
  }
  static String codes(List<Card> c) {return c.stream().map(Card::toCode).collect(Collectors.joining(","));}
  static String code(Optional<StandardCard> c) {return c.map(Card::toCode).orElse("-");}
  static String tag(FriendSelection f) {return f instanceof CardFriend c?"CARD:"+c.card().toCode():f.toString();}
  static String bid(Bid b) {return b.points()+":"+b.trump();}
  static void emit(String group,int row,Input input,Plan[] cached,boolean cheap) {
    Plan g=cached[0],h=cached[1];
    Outcome[] off=new Outcome[2];
    for(int x=0;x<4;x++) {
      var p=x%2==0?g:h;
      boolean on=x%2!=0;
      boolean o04=x>=2;
      int j=x/2;
      boolean changed=!g.key().equals(h.key());
      var o=on&&!changed?off[j]:play(input,p,o04,cheap);
      if(!on)off[j]=o;
      System.out.printf(Locale.ROOT,
          "D06P\t%s\t%d\t%s\t%s\t%b\t%b\t%s\t%s\t%s\t%s\t%s\t%s\t%b\t%d\t%d\t%d\t%b\t%d\t%d\t%b\t%d\t%d\t%s\t%b\t%d\t%d\t%d\t%d\t%d\t%d\t%d%n",
          group,row,input.shape(),cheap?"trial":"live",on,o04,bid(declaredAward(input)),bid(p.contract()),
          tag(p.friend()),codes(p.buried()),code(p.lead()),code(p.second()),!g.key().equals(h.key()),
          o.points(),o.immediate(),o.nominal(),o.made(),o.friend(),o.callAt(),o.calledWin(),o.firstFriendWin(),
          o.extraWins(),o.returnSuit().map(Enum::name).orElse("-"),o.directRecovery(),o.mightyAt(),o.jokerAt(),
          o.mainOwnWins(),o.sideLoss(),p.preparationNanos(),o.playNanos(),o.played());
    }
  }
  static BiddingState soloAward(Bid first) {
    var b=BiddingState.start(new DealParticipants(DealFormat.FIVE_PLAYER_OPENING,SEATS),ME);
    b=b.submit(new PublicBid(ME,new BidOffer(first)));
    for(int i=1;i<5&&!b.isFinished();i++)b=b.submit(new PublicBid(SEATS.get(i),BidPass.INSTANCE));
    return b;
  }
  static Plan[] independentlyPrepare(Input input, boolean keep, boolean warmOnFirst) {
    // Same observed hand/history, same public ledger, no payoff layouts are passed to evaluation.
    if(warmOnFirst) {
      var on=prepare(input,true,keep);return new Plan[]{prepare(input,false,keep),on};
    }
    return new Plan[]{prepare(input,false,keep),prepare(input,true,keep)};
  }
  static void plans(String group,int row,Input i,Plan[] p) {
    var own=new ArrayList<Card>(i.hands().get(ME));own.addAll(i.kitty());
    for(int a=0;a<2;a++) {
      var ch=p[a];
      System.out.printf("D06PLAN\t%s\t%d\t%s\t%d\t%s\t%s\t%s\t%s\t%s\t%s\t%d%n",
          group,row,i.shape(),a,codes(own),bid(ch.contract()),tag(ch.friend()),codes(ch.buried()),
          code(ch.lead()),code(ch.second()),ch.preparationNanos());
    }
  }
  static void fixed(int n, boolean keep) {
    String group=keep?(Boolean.getBoolean("mighty.study.d06.quick")?"original-nt-quick":"original-nt"):"original";
    var d=new ArrayList<>(DeckFactory.create());Collections.shuffle(d,new Random(17501482));
    var own=List.copyOf(d.subList(0,10));var kitty=List.copyOf(d.subList(50,53));
    var unseen=new ArrayList<>(DeckFactory.create());unseen.removeAll(own);unseen.removeAll(kitty);
    var base=new LinkedHashMap<Seat,List<Card>>();base.put(ME,own);
    var rng=new Random(40160531);
    Plan[] cached=null;
    for(int row=0;row<n;row++) {
      do {
        Collections.shuffle(unseen,rng);
        for(int seat=1;seat<5;seat++)base.put(SEATS.get(seat),List.copyOf(unseen.subList((seat-1)*10,seat*10)));
      }while(!cases.stream().allMatch(cs->new FirstBidPolicy(BiddingHand.from(morph(base,cs).get(RIVAL))).genuine(THREAT)));
      var i=new Input(morph(base,"2"),kitty,auction(),List.of(C20,N20),"Q6-HA-entry");
      if(cached==null){cached=independentlyPrepare(i,keep,false);plans(group,row,i,cached);}
      emit(group,row,i,cached,false);
      emit(group,row,i,cached,true);
    }
  }
  static void independent(int offset,int n,boolean keep) {
    String group=keep?"new":"new-live";
    for(int row=offset;row<offset+n;row++) {
      var b=O05Replay.independent(row,813721209L);
      boolean forcedFull=(row%4)!=3;
      Bid auction=forcedFull?b.route().initial():new Bid(15+(row/4)%5,Trump.NO_TRUMP);
      var i=new Input(b.hands(),b.kitty(),soloAward(auction),forcedFull?List.of(N20):List.of(),
          b.stratum()+(forcedFull?"-full":"-lower"));
      System.out.printf("D06START\tnew\t%d\t%s%n",row,i.shape());
      var p=independentlyPrepare(i,keep,row%2==1);
      plans(group,row,i,p);
      emit(group,row,i,p,false);
      emit(group,row,i,p,true);
    }
  }
  public static void main(String[] args) {
    String out=System.getProperty("mighty.study.d06.replayOutput");
    if(out!=null)try { System.setOut(new java.io.PrintStream(new java.io.FileOutputStream(out),true,StandardCharsets.UTF_8)); } catch(java.io.IOException e) { throw new java.io.UncheckedIOException(e); }
    if(args[0].startsWith("original"))fixed(Integer.parseInt(args[1]),args[0].endsWith("-nt"));
    else if(args[0].startsWith("new"))independent(Integer.parseInt(args[1]),Integer.parseInt(args[2]),args[0].equals("new"));
    else throw new IllegalArgumentException("original N | new OFFSET N");
  }
}
