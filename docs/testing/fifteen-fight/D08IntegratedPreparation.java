package mighty.ai.bidding;

import java.time.Duration;
import java.util.*;
import java.util.logging.*;
import mighty.ai.play.RulePlayPolicy;
import mighty.application.round.RoundService;
import mighty.game.GamePhase;
import mighty.game.Seat;
import mighty.game.bidding.*;
import mighty.game.deal.*;
import mighty.game.friend.SpecialFriend;
import mighty.game.observation.BiddingView;
import mighty.game.observation.DeclarerInfo;
import mighty.game.round.*;
import mighty.game.rule.Rules;
import mighty.game.trick.PublicPlay;
import mighty.model.*;

/** Paired live preparation, fresh payout draws, and actual 10-second bid decisions. */
public final class D08IntegratedPreparation {
  private static final RoundService LIVE=RoundService.strategic();
  private static final Seat ME=E03Independent.ME;
  private static final RulePlayPolicy POLICY=new RulePlayPolicy();
  private static int row;
  private static boolean profile;
  private static String omitted="";
  private static void trace() {
    var log=Logger.getLogger("mighty.ai.contract");log.setLevel(Level.FINE);log.setUseParentHandlers(false);
    log.addHandler(new Handler() {
      public void publish(LogRecord r) {
        var s=r.getMessage();
        if(s.startsWith("E02 timeout") || s.startsWith("E02 selected") || s.startsWith("E04 risk"))
          System.out.printf("EVAL\t%d\t%b\t%s%n",row,profile,s);
      }
      public void flush(){}
      public void close(){}
    });
  }
  static D06PolicyReplay.Plan prepare(D06PolicyReplay.Input i,boolean on) {
    D08ResearchFlags.configure(on); profile=on;
    try(var ledger=ChipEvaluation.bind(D06PolicyReplay.LEDGER,ME)) {
      var r=D06PolicyReplay.start(i);
      int init=r.contractHistory().size();
      long t=System.nanoTime();
      LIVE.advance(r);
      int disc=r.contractHistory().size();
      LIVE.advance(r);
      var history=r.contractHistory();
      var info=(DeclarerInfo)r.currentView().privateInfo();
      return new D06PolicyReplay.Plan(history.subList(init,disc),history.subList(disc,history.size()),
          info.discardedCards(),r.friendSelection().orElseThrow(),info.openingLead(),info.secondLead(),
          info.lateTossMain(),r.contract(),System.nanoTime()-t);
    }
  }
  static void replay(D06PolicyReplay.Input i,D06PolicyReplay.Plan p,int draw,boolean on,boolean cheap) {
    D08ResearchFlags.configure(on);
    if (!omitted.isEmpty()) System.setProperty("mighty.experimental."+omitted,"false");
    if (!omitted.isEmpty()) System.out.println("ABLATE\t"+row+"\t"+draw+"\t"+omitted);
    var r=D06PolicyReplay.start(i);
    for(var b:p.beforeDiscard())r.reviseContract(ME,b);
    r.discard(ME,p.buried());
    for(var b:p.beforeFriend())r.reviseContract(ME,b);
    r.chooseFriend(ME,p.friend());
    p.lead().ifPresent(c->r.planOpeningLeads(ME,c,p.second(),p.toss()));
    if(!p.contract().equals(r.contract()))throw new IllegalStateException("divergent applied plan");
    try(var ledger=ChipEvaluation.bind(D06PolicyReplay.LEDGER,ME);
        var scope=ChipEvaluation.withDraw(i.hands(),i.kitty())) {
      long t=System.nanoTime();
      while(r.phase()==GamePhase.PLAY) {
        if(cheap){var view=r.currentView();r.play(new PublicPlay(view.self(),POLICY.chooseForContractTrial(view)));}
        else LIVE.advance(r);
      }
      long time=System.nanoTime()-t;
      var o=r.result().orElseThrow();
      var chips=ChipEvaluation.projection(o,p.friend()==SpecialFriend.NONE,ME);
      var m=Rules.mighty(p.contract().trump());
      int mi=0,j=0,role=-1;boolean take=false;
      for(var trick:r.history())for(var play:trick.cards()){
        if(play.action().card().equals(m)){
          mi=trick.number().value();role=play.seat().index();take=trick.winner().equals(play.seat());
        }
        if(play.action().card()==Joker.INSTANCE)j=trick.number().value();
      }
      System.out.printf("PAY\t%d\t%d\t%b\t%b\t%s\t%d\t%d\t%d\t%b\t%b\t%d\t%d\t%d\t%b\t%d%n",
          row,draw,on,cheap,p.contract(),chips.immediate(),chips.nominal(),o.teamPoints(),o.succeeded(),
          o.teamPoints()<=p.contract().points()-10,mi,j,role,take,time);
    }
  }
  static void preparations() {
    trace();
    for(int n:new int[]{0,5,11,15,20,31,32,34}){
      row=n;var i=E03Independent.shape(n);
      var arms=new D06PolicyReplay.Plan[2];
      for(int k=0;k<2;k++){
        int a=(k+n)%2;
        arms[a]=prepare(i,a==1);
        System.out.printf("PREP\t%d\t%b\t%d\t%s%n",n,a==1,arms[a].preparationNanos(),arms[a].key());
      }
      for(int draw=0;draw<2;draw++)for(int a=0;a<2;a++)for(boolean cheap:new boolean[]{false,true})
        replay(E03Independent.draw(i,n,draw),arms[a],draw,a==1,cheap);
    }
  }
  static void auctions() throws InterruptedException {
    var seats=D06PolicyReplay.SEATS;
    for(String k:new String[]{"17501482:DIAMOND","19120920:SPADE","19409727:HEART"}) {
      var x=k.split(":");long seed=Long.parseLong(x[0]);var suit=Trump.valueOf(x[1]);
      var deck=new ArrayList<>(DeckFactory.create());Collections.shuffle(deck,new Random(seed));
      var state=BiddingState.start(new DealParticipants(DealFormat.FIVE_PLAYER_OPENING,seats),ME)
          .submit(new PublicBid(ME,new BidOffer(new Bid(15,Trump.NO_TRUMP))))
          .submit(new PublicBid(seats.get(1),new BidOffer(new Bid(16,suit))));
      for(int s=2;s<5;s++)state=state.submit(new PublicBid(seats.get(s),BidPass.INSTANCE));
      var view=new BiddingView(ME,deck.subList(0,10),40,state);
      for(boolean on:new boolean[]{false,true}){
        D08ResearchFlags.configure(on);
        var diag=new AuctionDiagnostics();var p=new RuleBiddingPolicy(Duration.ofSeconds(10));
        BiddingAction a;long t=System.nanoTime(),w;
        try(var frame=ChipEvaluation.bind(D06PolicyReplay.LEDGER,ME)){
          a=p.choose(view,diag);w=(System.nanoTime()-t)/1_000_000;
          if(diag.worker!=null){diag.worker.join(3000);if(diag.worker.isAlive())throw new IllegalStateException("unsettled bidder");}
        }
        System.out.printf("BID\t%d\t%s\t%b\t%s\t%d\t%s\t%d\t%d%n",seed,suit,on,a,w,diag.stop,
            diag.counts.get(AuctionDiagnostics.Counter.BASE_PAIRS.ordinal()),
            diag.counts.get(AuctionDiagnostics.Counter.EXTRA_PAIRS.ordinal()));
      }
    }
  }
  static D06PolicyReplay.Plan fixed(int n,boolean on) {
    var bid=new Bid(n==5?20:17,n==5?Trump.DIAMOND:Trump.NO_TRUMP);
    var discard=n==5?(on?"H9 S3 S9":"CA S3 S9"):"D4 D5 H5";
    var opener=n==5?(on?"HA":"H9"):"DA";
    mighty.game.friend.FriendSelection friend=n==5&&!on?SpecialFriend.FIRST_TRICK:
        new mighty.game.friend.CardFriend(mighty.data.CardParser.parse(n==5?"JK":"SA"));
    return new D06PolicyReplay.Plan(n==5?List.of(bid):List.of(),List.of(),
        mighty.data.CardParser.parseList(discard),friend,
        Optional.of((StandardCard)mighty.data.CardParser.parse(opener)),
        n==5?Optional.empty():Optional.of((StandardCard)mighty.data.CardParser.parse("C2")),
        Optional.empty(),bid,0L);
  }
  static void cross() {
    row=5;
    var shape=E03Independent.shape(row);
    for(int draw=0;draw<2;draw++)for(boolean plan:new boolean[]{false,true})for(boolean play:new boolean[]{false,true}) {
      System.out.printf("LABEL\t%d\t%d\t%b\t%b%n",row,draw,plan,play);
      replay(E03Independent.draw(shape,row,draw),fixed(row,plan),draw,play,false);
    }
    row=15;
    shape=E03Independent.shape(row);
    for(String flag:List.of("","oppositionSuitSharing","trialJokerRecovery","declarerJokerManagement",
        "friendJokerManagement","oppositionJokerManagement","noTrumpNamedAcePromotion")) {
      omitted=flag;
      replay(E03Independent.draw(shape,row,0),fixed(row,false),0,true,false);
      replay(E03Independent.draw(shape,row,0),fixed(row,false),0,true,true);
    }
  }
  public static void main(String[] args) throws Exception {
    if(args[0].equals("bid"))auctions(); else if(args[0].equals("cross"))cross(); else preparations();
  }
}
