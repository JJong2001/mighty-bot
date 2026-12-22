package mighty.ai.preparation;
import java.util.*;
import mighty.ai.play.RulePlayPolicy;
import mighty.ai.evaluation.PreparedRoundEvaluator;
import mighty.application.round.RoundService;
import mighty.data.CardParser;
import mighty.game.*;
import mighty.game.bidding.*;
import mighty.game.deal.DeckFactory;
import mighty.game.friend.*;
import mighty.game.observation.DiscardView;
import mighty.game.round.*;
import mighty.model.*;

/** Same legal private allocations for all policies; preparation sees only its own 13 and public auction. */
public final class Phase2JointReplay {
  static final Seat ME=new Seat(0);
  static final List<Seat> SEATS=List.of(ME,new Seat(1),new Seat(2),new Seat(3),new Seat(4));
  static final PlayOrder ORDER=PlayOrder.from(new TableLayout(GameMode.FIVE_PLAYER,SEATS),Set.copyOf(SEATS));
  static final ChipEvaluation.Table TABLE=new ChipEvaluation.Table(SEATS,Map.of(ME,40,SEATS.get(1),40,SEATS.get(2),40,SEATS.get(3),40,SEATS.get(4),40),0);
  static final Bid N16=new Bid(16,Trump.NO_TRUMP),N17=new Bid(17,Trump.NO_TRUMP);
  static final String PREFIX="mighty.experimental.";
  record Form(String id,String original,String kitty,Trump suit,String expected){}
  static final List<Form> FORMS=List.of(
    new Form("A","ST S9 S7 S5 S3 S2 HA H8 H6 JK","D2 C3 C4",Trump.SPADE,"18:SPADE"),
    new Form("B","SJ ST S9 S7 S5 S3 HA H8 H6 JK","D2 C3 C4",Trump.SPADE,"?"),
    new Form("C","SQ SJ ST S8 S6 S4 HA H8 H6 JK","D2 C3 C4",Trump.SPADE,"16:NO_TRUMP"),
    new Form("D","CQ CJ CT C8 C6 C4 HA H8 H6 JK","D2 D3 S4",Trump.CLUB,"16:NO_TRUMP"),
    new Form("E","SA CQ CJ CT C8 C6 HA H8 H6 JK","D2 D3 S4",Trump.CLUB,"16:NO_TRUMP"),
    new Form("F","SA HQ HJ HT H8 CQ CJ CT C8 JK","D2 D3 S4",Trump.HEART,"SUITED"),
    new Form("N1","DT D9 D8 D5 D4 D2 CA C7 C5 JK","H2 S2 C3",Trump.DIAMOND,"?"),
    new Form("N2","HQ HJ HT H9 H7 H3 DA D8 D4 JK","C2 S2 D2",Trump.HEART,"?"),
    new Form("N3","CA CK CQ C9 C7 C4 D9 D6 D3 JK","S3 H2 H4",Trump.CLUB,"?"),
    new Form("N4","SA HK HJ H9 H4 CQ CJ C9 C4 JK","D3 D4 S2",Trump.HEART,"?"),
    new Form("N5","DA DK DQ D9 D8 D5 D3 CT C4 JK","S2 H3 H4",Trump.DIAMOND,"?"),
    new Form("N6","SA HK HQ HJ HT H7 H4 C8 D4 JK","C2 S2 D2",Trump.HEART,"?"));
  static List<PublicBid> auction(){var a=new ArrayList<PublicBid>();a.add(new PublicBid(ME,new BidOffer(N16)));for(int s=1;s<5;s++)a.add(new PublicBid(SEATS.get(s),BidPass.INSTANCE));return a;}
  static void flags(String arm){
    for(String key:List.of("declarerEarlyLossTimingExtended","noTrumpMainControlMightyCall","mightyFriendLateWinnerManagement"))
      System.setProperty(PREFIX+key,""+(!arm.equals("A")));
    System.setProperty(PREFIX+"noTrumpMainFirstMightyCall","false");
    System.setProperty(PREFIX+"noTrumpOrdinaryRaiseProof",""+(arm.equals("C")||arm.equals("E")));
    System.setProperty(PREFIX+"weakNoTrumpRecoveryAlternatives",""+(arm.equals("D")||arm.equals("E")));
  }
  static PreparationPlan select(Form f,List<Card> seen,String arm,boolean live){
    flags(arm);var p=new PreparationPlanner();
    try(var ledger=ChipEvaluation.bind(TABLE,ME)){
      Bid forced=switch(arm){case "HOLD"->N16;case "RAISE"->N17;case "SUIT"->new Bid(18,f.suit());default->null;};
      if(forced!=null){
        if(!ContractChangeRules.canChange(N16,N16,forced,GamePhase.DISCARD))throw new IllegalStateException("illegal "+forced);
        return p.chooseSampledKeeping(new DiscardView(ME,forced,seen,auction()));
      }
      var view=new DiscardView(ME,N16,seen,auction());
      return live?p.choose(view,N16,List.of(N16)):p.chooseSampledConfirmed(view,List.of(N16));
    }
  }
  public static void main(String[] args){
    var logger=java.util.logging.Logger.getLogger("mighty.ai.contract");
    logger.setUseParentHandlers(false);logger.setLevel(java.util.logging.Level.FINE);
    var handler=new java.util.logging.Handler(){
      public void publish(java.util.logging.LogRecord r){
        String m=r.getMessage();
        if(m.startsWith("PREPARED_UPGRADE_CONFIRM")||m.startsWith("SAMPLED_FINALISTS")||
            m.startsWith("INSUFFICIENT_PAIRED_EVIDENCE")||m.startsWith("NO_COMPLETED_SAMPLE")||
            m.startsWith("AFTER_KITTY")||m.contains("MIDRANGE")||m.contains("DOUBLE_BLOCKER"))
          System.out.println("TRACE\t"+m);
      }
      public void flush(){}
      public void close(){}
    };
    handler.setLevel(java.util.logging.Level.FINE);logger.addHandler(handler);
    int n=Integer.parseInt(args[0]);boolean live=args[1].equals("live");
    String selection=args.length>2?args[2]:"all";var arms=args.length>3?List.of(args[3].split(",")):List.of("A","B","C","D","E","HOLD","RAISE","SUIT");
    for(int k=0;k<FORMS.size();k++){
      var f=FORMS.get(k);if(!selection.equals("all")&&!selection.equals(f.id())&&!(selection.equals("rep")&&k<6)&&!(selection.equals("new")&&k>=6))continue;
      var own=CardParser.parseList(f.original());var kitty=CardParser.parseList(f.kitty());var seen=new ArrayList<>(own);seen.addAll(kitty);
      if(own.size()!=10||kitty.size()!=3||new HashSet<>(seen).size()!=13)throw new IllegalStateException(f.toString());
      var plans=new LinkedHashMap<String,PreparationPlan>();
      for(String arm:arms){
        System.out.printf("SELECT_BEGIN\t%s\t%s\t%s%n",f.id(),live,arm);
        long t=System.nanoTime();var p=select(f,seen,arm,live);long ns=System.nanoTime()-t;
        plans.put(arm,p);System.out.printf("PLAN\t%s\t%s\t%s\t%s\t%s\t%s\t%s\t%d\t%s\t%s\t%s%n",f.id(),live,arm,p.contract().points()+":"+p.contract().trump(),p.friend(),p.discarded(),p.openingLead(),ns,f.expected(),own,kitty);System.out.flush();
      }
      var unknown=DeckFactory.create().stream().filter(c->!seen.contains(c)).toList();
      var strategic=RoundService.strategic();
      var quick=new RoundService(new RuleDiscardPolicy(),new RuleFriendPolicy(),new RulePlayPolicy()::chooseForContractTrial);
      for(int i=0;i<n;i++){
        long seed=23390000L+k*10_000+i;var pool=new ArrayList<>(unknown);Collections.shuffle(pool,new Random(seed));
        var hands=new LinkedHashMap<Seat,List<Card>>();hands.put(ME,own);for(int s=1;s<5;s++)hands.put(SEATS.get(s),List.copyOf(pool.subList((s-1)*10,s*10)));
        var finished=new HashMap<List<Object>,String>();
        for(var entry:plans.entrySet()){
          var arm=entry.getKey();var p=entry.getValue();flags(arm);
          var replayKey=List.<Object>of(arm.equals("A"),p);
          if(finished.containsKey(replayKey)){System.out.printf("PLAY\t%s\t%s\t%d\t%s\t%s%n",f.id(),live,seed,arm,finished.get(replayKey));continue;}
          try(var ledger=ChipEvaluation.bind(TABLE,ME);var draw=ChipEvaluation.withDraw(hands,kitty)){
            var r=RoundState.start(ORDER,new BiddingResult(ME,N16),hands,kitty,auction());r.takeKitty(ME);PreparedRoundEvaluator.applyPreparation(r,p);
            while(r.phase()!=GamePhase.FINISHED)(live?strategic:quick).advance(r);
            var result=r.result().orElseThrow();int chips=ChipEvaluation.projection(result,r.friendSelection().orElseThrow()==SpecialFriend.NONE,ME).immediate();
            var tail=String.format("%s\t%s\t%d\t%b\t%b\t%d\t%s\t%s\t%s\t%s",result.contract().points()+":"+result.contract().trump(),r.friendSelection().orElseThrow(),result.teamPoints(),result.succeeded(),result.teamPoints()<=result.contract().points()-10,chips,p.discarded(),hands,kitty,r.history());
            finished.put(replayKey,tail);System.out.printf("PLAY\t%s\t%s\t%d\t%s\t%s%n",f.id(),live,seed,arm,tail);
          }
        }
      }
      System.out.flush();
    }
  }
}
