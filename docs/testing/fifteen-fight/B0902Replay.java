package mighty.ai.preparation;

import java.util.*;
import mighty.ai.play.RulePlayPolicy;
import mighty.ai.evaluation.PreparedRoundEvaluator;
import mighty.application.round.RoundService;
import mighty.data.CardParser;
import mighty.game.*;
import mighty.game.action.StandardPlay;
import mighty.game.bidding.*;
import mighty.game.deal.DeckFactory;
import mighty.game.friend.*;
import mighty.game.observation.DiscardView;
import mighty.game.round.*;
import mighty.game.rule.Rules;
import mighty.model.*;

public final class B0902Replay {
  static final Seat SELF = new Seat(0);
  static final List<Seat> SEATS = List.of(SELF,new Seat(1),new Seat(2),new Seat(3),new Seat(4));
  static final PlayOrder ORDER = PlayOrder.from(new TableLayout(GameMode.FIVE_PLAYER,SEATS),Set.copyOf(SEATS));
  static final ChipEvaluation.Table TABLE = new ChipEvaluation.Table(SEATS,Map.of(SELF,40,SEATS.get(1),40,SEATS.get(2),40,SEATS.get(3),40,SEATS.get(4),40),0);
  static final Bid AWARD = new Bid(15,Trump.SPADE);
  static final CardFriend FRIEND = new CardFriend(Rules.mighty(Trump.SPADE));
  static final List<Card> KEPT = CardParser.parseList("SJ S7 S6 S4 S3 DK HA HJ H9 H6");
  static final List<Card> KITTY = CardParser.parseList("C2 C4 C5");
  static final List<Card> SEEN = java.util.stream.Stream.concat(KEPT.stream(),KITTY.stream()).toList();
  static final List<PublicBid> AUCTION = List.of(new PublicBid(SELF,new BidOffer(AWARD)),new PublicBid(SEATS.get(1),BidPass.INSTANCE),new PublicBid(SEATS.get(2),BidPass.INSTANCE),new PublicBid(SEATS.get(3),BidPass.INSTANCE),new PublicBid(SEATS.get(4),BidPass.INSTANCE));
  static StandardCard card(String name) {return (StandardCard)CardParser.parse(name);}
  static PreparationPlan fixed(String first,String second) {
    return new PreparationPlan(AWARD,KITTY,FRIEND,"diagnostic fixture",
        Optional.ofNullable(first).map(B0902Replay::card),Optional.ofNullable(second).map(B0902Replay::card),
        Optional.empty(),Optional.empty(),true);
  }
  static void audit() {
    var view = new DiscardView(SELF,AWARD,SEEN,AUCTION);
    var p = new PreparationPlanner();
    try (var l = ChipEvaluation.bind(TABLE,SELF)) {
      System.out.println("LIVE " + p.choose(view,AWARD,List.of(AWARD)));
      System.out.println("LIGHT " + p.chooseSampledKeeping(view));
      var e = new DiscardPlanExplorer();
      e.explore(view,AWARD).stream().filter(x->x.plan().discarded().containsAll(KITTY)&&x.plan().friend().equals(FRIEND))
        .sorted(DiscardPlanExplorer.preference(view)).forEach(x->System.out.println(x.describe()));
    }
  }
  public static void main(String[] args) {
    if (args[0].equals("audit")) {
      if (args.length > 1) {
        var logger=java.util.logging.Logger.getLogger("mighty.ai.contract");
        logger.setUseParentHandlers(false);logger.setLevel(java.util.logging.Level.FINE);
        var handler=new java.util.logging.ConsoleHandler();handler.setLevel(java.util.logging.Level.FINE);
        logger.addHandler(handler);
      }
      audit();return;
    }
    var live = args[0].equals("live");
    var policy = new RulePlayPolicy();
    var service = live ? RoundService.strategic() : new RoundService(new RuleDiscardPolicy(),new RuleFriendPolicy(),policy::chooseForContractTrial);
    var pool = DeckFactory.create().stream().filter(c->!SEEN.contains(c)).toList();
    int n = Integer.parseInt(args[1]);
    var d = new DiscardView(SELF,AWARD,SEEN,AUCTION);
    var planner = new PreparationPlanner();
    PreparationPlan auto;
    try(var ledger=ChipEvaluation.bind(TABLE,SELF)) {
      auto=live ? planner.choose(d,AWARD,List.of(AWARD)) : planner.chooseSampledKeeping(d);
    }
    System.err.println(auto);
    if (!Set.copyOf(auto.discarded()).equals(Set.copyOf(KITTY)) || !auto.friend().equals(FRIEND))
      throw new IllegalStateException("Auto chose a different retained hand/friend: " + auto);
    for (int i=0;i<n;i++) {
      long seed=98290200L+i;
      var deck=new ArrayList<>(pool);Collections.shuffle(deck,new Random(seed));
      var hands=new LinkedHashMap<Seat,List<Card>>();hands.put(SELF,KEPT);
      for(int s=1;s<5;s++)hands.put(SEATS.get(s),List.copyOf(deck.subList((s-1)*10,s*10)));
      for(String arm:args[2].split(",")) {
        var prep=switch(arm){case "B"->fixed("DK",null);case "C"->fixed("DK","S3");case "D"->fixed("HA","S3");case "A","E"->auto;default->fixed("H6",null);};
        try(var ledger=ChipEvaluation.bind(TABLE,SELF);var draw=ChipEvaluation.withDraw(hands,KITTY)){
          var r=RoundState.start(ORDER,new BiddingResult(SELF,AWARD),hands,KITTY,AUCTION);
          r.takeKitty(SELF);PreparedRoundEvaluator.applyPreparation(r,prep);
          while(r.phase()!=GamePhase.FINISHED)service.advance(r);
          var x=r.result().orElseThrow();
          var chips=ChipEvaluation.projection(x,false,SELF).immediate();
          System.out.printf("%s\t%d\t%s\t%d\t%s\t%d\t%s\t%s%n",arm,seed,live,x.teamPoints(),x.succeeded(),chips,hands,r.history());
        }
      }
      System.out.flush();
    }
  }
}
