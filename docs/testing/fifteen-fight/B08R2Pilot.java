package mighty.ai.bidding;

import java.nio.file.*;
import java.util.*;
import java.util.stream.*;
import mighty.application.round.RoundService;
import mighty.game.*;
import mighty.game.round.ChipEvaluation;
import mighty.game.bidding.*;
import mighty.game.deal.*;
import mighty.game.observation.BiddingView;
import mighty.model.*;

/** Paired sensitivity check. Only the first challenge in the archived suit is in scope. */
public class B08R2Pilot {
  static final List<Seat> seats = IntStream.range(0,5).mapToObj(Seat::new).toList();
  static final Seat me=seats.get(0), rival=seats.get(1);
  static final PlayOrder order=PlayOrder.from(new TableLayout(GameMode.FIVE_PLAYER,seats),Set.copyOf(seats));
  static final ChipEvaluation.Table table=new ChipEvaluation.Table(seats,
      seats.stream().collect(Collectors.toMap(s->s,s->40)),0);
  static final RoundService trial=new RoundService(new mighty.ai.preparation.RuleDiscardPolicy(),
      new mighty.ai.preparation.RuleFriendPolicy(),new mighty.ai.play.RulePlayPolicy()::chooseForContractTrial);
  static BidOffer bid(int n, Trump t){return new BidOffer(new Bid(n,t));}
  static BiddingAction parse(String x){
    if(x.equals("PASS")) return BidPass.INSTANCE;
    String[] f=x.split(":");return bid(Integer.parseInt(f[0]),Trump.valueOf(f[1]));
  }
  // Scenario, not a fitted opponent policy. Extend passes only.
  static int ceiling(List<Card> cards,Trump suit){
    var r=CandidateResources.from(BiddingHand.from(cards),suit);
    boolean k=r.has(Rank.KING), q=r.has(Rank.QUEEN);
    boolean sideA=cards.stream().anyMatch(c->c instanceof StandardCard s &&
        !s.suit().name().equals(suit.name()) && s.rank()==Rank.ACE && s.suit()!=Suit.SPADE);
    boolean sideK=cards.stream().anyMatch(c->c instanceof StandardCard s &&
        !s.suit().name().equals(suit.name()) && s.rank()==Rank.KING);
    if(r.length()>=4 && ((k && (sideA||r.joker())) || (q && sideA && sideK))) return 17;
    if(r.length()>=5 && (r.has(Rank.ACE)||k||q||r.has(Rank.JACK))) return 16;
    return 0;
  }
  static String play(BiddingView view,BiddingAction act,Map<Seat,List<Card>> hands,List<Card> kitty,
                     Trump suit,boolean aggressive){
    var base=AuctionContinuation.lightPolicy(me,AuctionContinuation::pairedEntryRoll);
    var auction=AuctionContinuation.finish(view,act,hands,v->{
      var move=base.apply(v);
      if(aggressive && v.self().equals(rival) && move==BidPass.INSTANCE
          && act.equals(bid(16,Trump.NO_TRUMP)) && ceiling(v.hand(),suit)>=17)
        return bid(17,suit);
      return move;
    });
    var result=ContestedSuitAuction.playQuickAward(view,auction,order,hands,kitty,trial).result();
    var chips=ChipEvaluation.projection(result,result.friend().isEmpty(),me);
    return chips.immediate()+","+auction.opponentRaised()+","+result.declarer().index();
  }
  public static void main(String[] args)throws Exception{
    Path dir=Path.of(args[0]);
    var actions=new TreeMap<String,Map<String,BiddingAction>>();
    for(String file:List.of("d17-final-b08r-data/live.tsv","b08r2-actions.tsv"))
      for(String line:Files.readAllLines(dir.resolve(file))){
        var f=line.split("\t");
        if(f[0].equals("DECISION") && Set.of("E","E_B08R","R2").contains(f[4]))
          actions.computeIfAbsent(f[1],k->new HashMap<>()).put(f[4],parse(f[5]));
      }
    if(actions.size()!=16)throw new AssertionError();
    for(String row:Files.readAllLines(dir.resolve("b08r-user-hands.tsv"))){
      var f=row.split("\t");var choices=actions.get(f[0]);
      if(choices.size()!=3 || !choices.get("R2").equals(parse(f[8].replace(":NT",":NO_TRUMP").replace(":D",":DIAMOND"))))throw new AssertionError(row);
      long seed=Long.parseLong(f[1]);var deck=new ArrayList<>(DeckFactory.create());
      Collections.shuffle(deck,new Random(seed));var own=List.copyOf(deck.subList(0,10));
      var suit=Arrays.stream(Trump.values()).filter(t->t.name().startsWith(f[7].substring(2))).findFirst().orElseThrow();
      var opening=BiddingState.start(new DealParticipants(DealFormat.FIVE_PLAYER_OPENING,seats),me)
          .submit(new PublicBid(me,bid(15,Trump.NO_TRUMP)));
      var attack=bid(16,suit);var state=opening.submit(new PublicBid(rival,attack));
      for(int i=2;i<5;i++)state=state.submit(new PublicBid(seats.get(i),BidPass.INSTANCE));
      var view=new BiddingView(me,own,40,state);
      try(var ledger=ChipEvaluation.bind(table,me)){
        for(int i=0;i<Integer.parseInt(args[1]);i++){
          var rest=new ArrayList<>(deck.subList(10,53));Collections.shuffle(rest,new Random(seed*100003+i));
          var hands=new HashMap<Seat,List<Card>>();hands.put(me,own);
          for(int k=1;k<5;k++)hands.put(seats.get(k),List.copyOf(rest.subList(10*k-10,10*k)));
          var other=hands.get(rival);
          var move=AuctionContinuation.lightPolicy(me,AuctionContinuation::pairedEntryRoll)
              .apply(new BiddingView(rival,other,40,opening));
          boolean normal=attack.equals(move);
          if(!normal && !(move==BidPass.INSTANCE && ceiling(other,suit)>=16))continue;
          for(boolean follow:List.of(false,true)){
            var cache=new HashMap<BiddingAction,String>();
            var result=new StringJoiner("\t");
            for(String key:List.of("E","E_B08R","R2"))
              result.add(cache.computeIfAbsent(choices.get(key),a->play(view,a,hands,rest.subList(40,43),suit,follow)));
            System.out.println(f[0]+"\t"+i+"\t"+normal+"\t"+follow+"\t"+result);
          }
        }
      }
    }
  }
}
