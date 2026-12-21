package mighty.ai.bidding;

import java.util.*;
import java.util.stream.IntStream;
import mighty.ai.play.RulePlayPolicy;
import mighty.application.round.RoundService;
import mighty.data.CardParser;
import mighty.game.*;
import mighty.game.bidding.*;
import mighty.game.friend.CardFriend;
import mighty.game.round.*;
import mighty.game.setting.SettingProof;
import mighty.game.trick.PublicPlay;
import mighty.game.action.StandardPlay;
import mighty.model.*;

/** D14-S01 fixed-preparation replay. The actual hand-off is forced, not its return. */
public final class D14ReceiverReplay {
  private static final String FLAG = "mighty.experimental.friendOrderedFullReturn";
  private static final List<Seat> SEATS = IntStream.range(0,5).mapToObj(Seat::new).toList();
  private static final Seat ME = SEATS.get(0);
  private static final Seat FRIEND = SEATS.get(1);
  private static final PlayOrder ORDER = PlayOrder.from(new TableLayout(GameMode.FIVE_PLAYER,SEATS),Set.copyOf(SEATS));
  private static final Map<Seat,Integer> BALANCES = Map.of(SEATS.get(0),40,SEATS.get(1),40,SEATS.get(2),40,SEATS.get(3),40,SEATS.get(4),40);
  private static final ChipEvaluation.Table TABLE = new ChipEvaluation.Table(SEATS,BALANCES,0);
  private static final List<List<Card>> SOURCE = List.of(
      CardParser.parseList("HQ JK C4 H4 HA SA C9 S9 CA SK"),
      CardParser.parseList("D6 S3 H5 H6 C3 H7 S8 H3 D9 HK"),
      CardParser.parseList("S4 C5 C2 DJ H10 CQ S7 D5 H9 DA"),
      CardParser.parseList("H2 S10 D10 S2 C8 C7 S6 D2 D3 D8"),
      CardParser.parseList("CK S5 C10 SQ D4 CJ SJ D7 C6 DK"));
  private static final List<Card> KITTY = CardParser.parseList("DQ HJ H8");
  private static final RoundService LIVE = RoundService.strategic();
  private static final RulePlayPolicy PLAY = new RulePlayPolicy();
  private static final Bid AWARD = new Bid(16,Trump.NO_TRUMP);

  private static Map<Seat,List<Card>> cards(int id,boolean voidPrimary) {
    var hands = new LinkedHashMap<Seat,List<Card>>();
    if (id==0) {
      for (int i=0;i<5;i++) hands.put(SEATS.get(i),SOURCE.get(i));
      return hands;
    }
    hands.put(ME,SOURCE.get(0));
    hands.put(FRIEND,SOURCE.get(1));
    var opponents=new ArrayList<Card>();
    SOURCE.subList(2,5).forEach(opponents::addAll);
    if (voidPrimary) {
      var king=CardParser.parse("HK");
      opponents.addAll(SOURCE.get(1));
      opponents.remove(king);
      var rng=new Random(2777000L+id);
      do {
        Collections.shuffle(opponents,rng);
      } while(opponents.subList(0,9).stream()
          .anyMatch(c->c instanceof StandardCard card && card.suit()==Suit.HEART));
      var friend=new ArrayList<Card>(opponents.subList(0,9));
      friend.add(king);
      hands.put(FRIEND,List.copyOf(friend));
      opponents=new ArrayList<>(opponents.subList(9,39));
    } else {
      Collections.shuffle(opponents,new Random(2642000L+id));
    }
    for (int i=2;i<5;i++) hands.put(SEATS.get(i),List.copyOf(opponents.subList(10*(i-2),10*(i-1))));
    return hands;
  }

  public static void main(String[] args) {
    int n=Integer.parseInt(args[0]);
    boolean voidPrimary=args.length>1 && args[1].equals("void");
    System.out.println("pair\tmode\tsignal\tordered\treturn\treturnActor\tpoints\tactual\tnominal\tsuccess\treturnNanos\ttrace");
    var previous=System.getProperty(FLAG);
    try {
      for (int id=voidPrimary?1:0;id<=n;id++) {
        var deal=cards(id,voidPrimary);
        for (boolean trial : List.of(false,true)) {
          for (String signal : id==0 ? List.of("HS","H","NONE","LOWER") : voidPrimary ? List.of("HSD") : List.of("HS")) {
            run(id,signal,id%2==1,trial,deal);
            run(id,signal,id%2==0,trial,deal);
          }
        }
      }
    } finally {
      if (previous==null) System.clearProperty(FLAG);
      else System.setProperty(FLAG,previous);
    }
  }

  private static void run(int id,String signal,boolean ordered,boolean trial,Map<Seat,List<Card>> hands) {
    var round = RoundState.start(ORDER,new BiddingResult(ME,AWARD),hands,KITTY,List.of(
        new PublicBid(ME,new BidOffer(new Bid(15,Trump.NO_TRUMP))),
        new PublicBid(FRIEND,new BidOffer(new Bid(16,Trump.HEART))),
        new PublicBid(ME,new BidOffer(AWARD))));
    round.takeKitty(ME);
    if (signal.startsWith("H")) round.reviseContract(ME,new Bid(20,Trump.HEART));
    if (signal.startsWith("HS")) round.reviseContract(ME,new Bid(20,Trump.SPADE));
    if (signal.equals("HSD")) round.reviseContract(ME,new Bid(20,Trump.DIAMOND));
    round.reviseContract(ME,new Bid(signal.equals("LOWER")?17:20,Trump.NO_TRUMP));
    round.discard(ME,CardParser.parseList("DQ C9 C4"));
    round.chooseFriend(ME,new CardFriend(CardParser.parse("HK")));
    long runtime=-1;
    String ret="-";
    int actor=-1;
    try (var scope=ChipEvaluation.bind(TABLE,ME); var draw=ChipEvaluation.withDraw(hands,KITTY)) {
      for (int step=0;round.phase()!=GamePhase.FINISHED;step++) {
        if(step>=50) throw new IllegalStateException("Round did not finish");
        var who=round.currentSeat().orElseThrow();
        System.setProperty(FLAG,Boolean.toString(ordered && who.equals(FRIEND)));
        var current=round.currentView();
        if ((step==0 || step==5) && who.equals(ME)) {
          round.play(new PublicPlay(who,new StandardPlay((StandardCard) CardParser.parse(step==0?"CA":"H4"),false)));
        } else {
          long start=System.nanoTime();
          if(!trial) {
            LIVE.advance(round);
          } else if(SettingProof.canDeclare(current)) {
            round.declareSetting(who);
          } else {
            round.play(new PublicPlay(who,PLAY.chooseForContractTrial(current)));
          }
          if(step==10 && !round.currentTrick().isEmpty()) {
            runtime=System.nanoTime()-start;
            ret=round.currentTrick().get(0).action().card().toCode();
            actor=who.index();
          }
        }
      }
      var end=round.result().orElseThrow();
      var chips=ChipEvaluation.projection(end,false,ME);
      System.out.printf("%d\t%s\t%s\t%b\t%s\t%d\t%d\t%d\t%d\t%b\t%d\t%s%n",id,trial?"trial":"live",signal,ordered,
          ret,actor,end.teamPoints(),chips.immediate(),chips.nominal(),end.succeeded(),runtime,
          round.history().stream().map(t->t.cards().stream().map(c->c.action().card().toCode()).toList()+">"+t.winner().index()).toList());
    }
  }
}
