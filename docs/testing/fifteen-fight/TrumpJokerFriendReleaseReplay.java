import java.util.*;
import mighty.ai.PersonalStrategyDefaults;
import mighty.ai.play.RulePlayPolicy;
import mighty.model.*;
import mighty.game.*;
import mighty.game.action.*;
import mighty.game.bidding.*;
import mighty.game.deal.DeckFactory;
import mighty.game.friend.CardFriend;
import mighty.game.round.*;
import mighty.game.rule.*;
import mighty.game.trick.PublicPlay;

public final class TrumpJokerFriendReleaseReplay {
  private static final Seat D = new Seat(0);
  private static final List<Seat> SEATS = List.of(D,new Seat(1),new Seat(2),new Seat(3),new Seat(4));
  private static final PlayOrder ORDER=PlayOrder.from(new TableLayout(GameMode.FIVE_PLAYER,SEATS),Set.copyOf(SEATS));
  private static final ChipEvaluation.Table TABLE=new ChipEvaluation.Table(SEATS,
      Map.of(D,40,SEATS.get(1),40,SEATS.get(2),40,SEATS.get(3),40,SEATS.get(4),40),0);
  record Deal(long seed, Map<Seat,List<Card>> hands, List<Card> kitty, Bid bid, Action lead, Seat friend) {}
  record Outcome(int chips, int points, List<String> turns, int joker, int recovery) {}

  static Deal make(long seed) {
    var deck=new ArrayList<>(DeckFactory.create());
    Collections.shuffle(deck,new Random(seed));
    var hands=new LinkedHashMap<Seat,List<Card>>();
    for(int i=0;i<5;i++)hands.put(SEATS.get(i),List.copyOf(deck.subList(10*i,10*i+10)));
    var ours=hands.get(D);
    var trump=Arrays.stream(Trump.values()).filter(t->t!=Trump.NO_TRUMP)
        .max(Comparator.comparingLong(t->ours.stream().filter(c->c instanceof StandardCard p
            && t.matches(p.suit())&&!c.equals(Rules.mighty(t))).count())).orElseThrow();
    long length=ours.stream().filter(c->c instanceof StandardCard p
        && trump.matches(p.suit())&&!c.equals(Rules.mighty(trump))).count();
    if(length<4||!ours.contains(Rules.mighty(trump))||ours.contains(Joker.INSTANCE))return null;
    var lead=LegalActions.legalActions(new LegalActionContext(ours,trump,new TrickNumber(1),List.of()))
        .stream().filter(a->a.card() instanceof StandardCard c&&!c.equals(Rules.mighty(trump))
            &&c.rank().value()<Rank.EIGHT.value())
        .min(Comparator.comparingInt(a->((StandardCard)a.card()).rank().value())).orElse(null);
    if(lead==null)return null;
    Seat friend=SEATS.stream().filter(p->hands.get(p).contains(Joker.INSTANCE)).findFirst().orElse(null);
    if(friend==null)return null; // Joker in the kitty, not an available friend.
    return new Deal(seed,hands,List.copyOf(deck.subList(50,53)),new Bid(16,trump),lead,friend);
  }

  static Outcome replay(Deal d,boolean enabled, boolean live, boolean openingOnly) {
    var key=PersonalStrategyDefaults.F01;
    var old=System.getProperty(key);
    System.setProperty(key,Boolean.toString(enabled));
    try {
      var round=RoundState.start(ORDER,new BiddingResult(D,d.bid()),d.hands(),d.kitty(),
          List.of(new PublicBid(D,new BidOffer(d.bid()))));
      round.takeKitty(D);round.discard(D,d.kitty());round.chooseFriend(D,new CardFriend(Joker.INSTANCE));
      var play=new RulePlayPolicy();
      round.play(new PublicPlay(D,d.lead()));
      var lines=new ArrayList<String>();
      int jk=0,recovery=0;
      while(round.phase()!=GamePhase.FINISHED){
        var v=round.currentView();
        var a=live?play.choose(v):play.chooseForContractTrial(v);
        if(a.card()==Joker.INSTANCE)jk=v.trickNumber().value();
        round.play(new PublicPlay(v.self(),a));
        if(round.history().size()==v.trickNumber().value()){
          var t=round.history().get(v.trickNumber().value()-1);
          if(t.number().isFirst() && (t.winner().equals(D)||t.winner().equals(d.friend()))) return null;
          if(openingOnly)return new Outcome(0,0,List.of(),0,0);
          if(recovery==0 && t.winner().equals(D))recovery=t.number().value();
        }
      }
      for(var t:round.history())lines.add(t.number().value()+":"+t.cards()+">"+t.winner().index());
      var result=round.result().orElseThrow();
      try(var ledger=ChipEvaluation.bind(TABLE,D);var draw=ChipEvaluation.withDraw(d.hands(),d.kitty())){
        return new Outcome(ChipEvaluation.projection(result,false,D).immediate(),result.teamPoints(),lines,jk,recovery);
      }
    } finally {if(old==null)System.clearProperty(key);else System.setProperty(key,old);}
  }

  public static void main(String[] args){
    int target=Integer.parseInt(args[0]);
    boolean live=Arrays.asList(args).contains("live");
    int seen=0,changed=0, prematureOff=0,prematureOn=0,center=0,lowest=0;
    for(long seed=10981000;seed<10994000&&seen<target;seed++){
      var d=make(seed);if(d==null||replay(d,false,live,true)==null)continue;
      var before=replay(d,false,live,false);
      var after=replay(d,true,live,false);
      if(before==null||after==null)throw new AssertionError();
      seen++;
      if(!before.turns().equals(after.turns()))changed++;
      if(before.joker()==2)prematureOff++;
      if(after.joker()==2)prematureOn++;
      int delta=after.chips()-before.chips();
      lowest=Math.min(lowest,delta);center+=delta;
      System.out.printf("%d\t%s\t%d\t%s\t%s\t%s\t%s%n",seed,d.bid(),d.friend().index(),
          d.hands().get(D),d.kitty(),before,after);
      System.out.flush();
    }
    System.out.printf("SUMMARY\t%d\t%d\t%d\t%d\t%d\t%d%n",seen,changed,prematureOff,prematureOn,center,lowest);
    if(seen!=target)throw new AssertionError("Insufficient fixed-policy deals");
  }
}
