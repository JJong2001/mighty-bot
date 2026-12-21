package mighty.ai.play;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.stream.IntStream;
import mighty.data.CardParser;
import mighty.game.GameMode;
import mighty.game.GamePhase;
import mighty.game.PlayOrder;
import mighty.game.Seat;
import mighty.game.TableLayout;
import mighty.game.action.StandardPlay;
import mighty.game.bidding.Bid;
import mighty.game.bidding.BidOffer;
import mighty.game.bidding.BidPass;
import mighty.game.bidding.BiddingResult;
import mighty.game.bidding.PublicBid;
import mighty.game.deal.DeckFactory;
import mighty.game.friend.SpecialFriend;
import mighty.game.round.ChipEvaluation;
import mighty.game.round.RoundState;
import mighty.game.setting.SettingProof;
import mighty.game.trick.PublicPlay;
import mighty.model.Card;
import mighty.model.StandardCard;
import mighty.model.Trump;

/** D08-R-M01 paired replays. Same public prefix; all later decisions are public-view choices. */
public final class D08RRotationReplay {
  private static final Trump NT = Trump.NO_TRUMP;
  private static final List<Seat> SEATS = IntStream.range(0,5).mapToObj(Seat::new).toList();
  private static final Seat SELF = SEATS.get(0);
  private static final PlayOrder ORDER = PlayOrder.from(new TableLayout(GameMode.FIVE_PLAYER,SEATS),
      Set.copyOf(SEATS));
  private static final ChipEvaluation.Table CASH = new ChipEvaluation.Table(SEATS,
      Map.of(SEATS.get(0),40,SEATS.get(1),40,SEATS.get(2),40,SEATS.get(3),40,SEATS.get(4),40),0);
  private static final RulePlayPolicy POLICY = new RulePlayPolicy();
  private static final List<Card> KITTY = CardParser.parseList("D9 C3 SJ");
  private static final List<Card> OWN = CardParser.parseList("HQ JK C4 H4 HA SA C9 S9 CA SK");
  private static final List<Card> BURIAL = CardParser.parseList("SJ D9 HQ");
  private static final List<String> L6 = List.of("HQ JK C4 H4 HA SA C9 S9 CA SK",
      "H10 S10 HK S6 D5 H8 H7 D8 H2 S5", "S8 H9 H5 CK D3 CJ DQ D2 C7 C6",
      "SQ CQ H3 C5 S2 S3 C10 S4 HJ C2", "D4 D6 H6 C8 S7 DJ D10 DK D7 DA");
  private static final Map<Integer,String> KNOWN = Map.of(1,"D5",2,"C7",3,"CQ C10",4,"C8 H6");

  private static PublicPlay play(int seat,String card) {
    return new PublicPlay(SEATS.get(seat),new StandardPlay((StandardCard)CardParser.parse(card),false));
  }

  private static RoundState round(Map<Seat,List<Card>> hands) {
    var award = new Bid(16,NT);
    var r = RoundState.start(ORDER,new BiddingResult(SELF,award),hands,KITTY,
        List.of(new PublicBid(SELF,new BidOffer(new Bid(15,NT))),
            new PublicBid(SEATS.get(1),new BidOffer(new Bid(16,Trump.HEART))),
            new PublicBid(SEATS.get(2),BidPass.INSTANCE),new PublicBid(SEATS.get(3),BidPass.INSTANCE),
            new PublicBid(SEATS.get(4),BidPass.INSTANCE),new PublicBid(SELF,new BidOffer(award)),
            new PublicBid(SEATS.get(1),BidPass.INSTANCE)));
    r.takeKitty(SELF);
    r.discard(SELF,BURIAL);
    r.chooseFriend(SELF,SpecialFriend.FIRST_TRICK);
    List.of(play(0,"C3"),play(1,"D5"),play(2,"C7"),play(3,"CQ"),play(4,"C8"),
        play(3,"C10"),play(4,"H6")).forEach(r::play);
    return r;
  }

  private static Map<Seat,List<Card>> original() {
    var h=new LinkedHashMap<Seat,List<Card>>();
    for(int i=0;i<SEATS.size();i++) h.put(SEATS.get(i),CardParser.parseList(L6.get(i)));
    return h;
  }

  private static Map<Seat,List<Card>> reallocate(Random rng) {
    var pool=new ArrayList<>(DeckFactory.create());
    pool.removeAll(OWN); pool.removeAll(KITTY);
    for (var k:KNOWN.values()) pool.removeAll(CardParser.parseList(k));
    for (int attempt=0;attempt<10000;attempt++) {
      Collections.shuffle(pool,rng);
      var hands=new LinkedHashMap<Seat,List<Card>>();
      hands.put(SELF,OWN);
      int next=0;
      for(int j=1;j<=4;j++) {
        var h=new ArrayList<>(CardParser.parseList(KNOWN.get(j)));
        while(h.size()<10) h.add(pool.get(next++));
        hands.put(SEATS.get(j),List.copyOf(h));
      }
      // Off-suit plays in both club rounds publicly prove clubs absent at that
      // time: seat 1 never had clubs, seat 4 had only the already-played C8.
      if(!containsClubsExcept(hands.get(SEATS.get(1)),null)
          && !containsClubsExcept(hands.get(SEATS.get(4)),CardParser.parse("C8"))) return hands;
    }
    throw new IllegalStateException("No feasible public-prefix allocation");
  }

  private static boolean containsClubsExcept(List<Card> cards, Card except) {
    return cards.stream().anyMatch(c -> c instanceof StandardCard s
        && s.suit()==mighty.model.Suit.CLUB && !c.equals(except));
  }

  private record Outcome(int points,int chips,int nominal,String first,long ns,
                         boolean succeeded,String trace) {}

  private static Outcome evaluate(Map<Seat,List<Card>> h, boolean trial, boolean active) {
    var r=round(h);
    try(var cash=ChipEvaluation.bind(CASH,SELF);var draw=ChipEvaluation.withDraw(h,KITTY)) {
      String first=null;
      long decision=0L;
      while(r.phase()==GamePhase.PLAY) {
        var v=r.currentView();
        if(SettingProof.canDeclare(v)) {r.declareSetting(v.self());break;}
        System.setProperty(NoTrumpMightyRotation.OPTION,Boolean.toString(active&&v.self().equals(SELF)));
        var start=System.nanoTime();
        var action=trial? POLICY.chooseForContractTrial(v):POLICY.choose(v);
        if(first==null){decision=System.nanoTime()-start;first=action.card().toCode();}
        r.play(new PublicPlay(v.self(),action));
      }
      var result=r.result().orElseThrow();
      var chip=ChipEvaluation.projection(result,false,SELF);
      return new Outcome(result.teamPoints(),chip.immediate(),chip.nominal(),first,decision,result.succeeded(),
          r.history().stream().map(t->t.cards().stream().map(c->c.action().card().toCode()).toList()
              +">"+t.winner().index()).toList().toString());
    }
  }

  public static void main(String[] args) {
    int draws=args.length==0 ? 16 : Integer.parseInt(args[0]);
    var rng=new Random(1778854206L);
    var old=System.getProperty(NoTrumpMightyRotation.OPTION);
    if (Boolean.getBoolean("mighty.diagnostic.d08rRotation")) {
      for (boolean enabled : new boolean[]{false,true}) {
        System.setProperty(NoTrumpMightyRotation.OPTION,Boolean.toString(enabled));
        POLICY.recommend(round(original()).currentView(),t->System.err.println("D08-R-M01 "+enabled+" "+t));
      }
    }
    System.out.println("cohort\tpair\tmode\tactive\tpoints\tchips\tnominal\trecovery\tdecisionNs\tsucceeded\ttrace");
    try {
      for(int i=0;i<=draws;i++) {
        var h=i==0?original():reallocate(rng);
        for(var trial:List.of(false,true)) {
          for(boolean enabled:i%2==0?new boolean[]{false,true}:new boolean[]{true,false}) {
            var o=evaluate(h,trial,enabled);
            System.out.printf("%s\t%d\t%s\t%s\t%d\t%d\t%d\t%s\t%d\t%s\t%s%n",
                i==0?"exact":"same-prefix",i,trial?"trial":"live",enabled,
                o.points(),o.chips(),o.nominal(),o.first(),o.ns(),o.succeeded(),o.trace());
          }
        }
      }
    } finally {
      if(old==null) System.clearProperty(NoTrumpMightyRotation.OPTION);
      else System.setProperty(NoTrumpMightyRotation.OPTION,old);
    }
  }
}
