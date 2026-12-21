package mighty.ai.bidding;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.*;
import java.util.stream.IntStream;
import mighty.ai.play.NoTrumpOpeningHonorSignal;
import mighty.ai.play.RulePlayPolicy;
import mighty.application.round.RoundService;
import mighty.game.*;
import mighty.game.action.Action;
import mighty.game.action.StandardPlay;
import mighty.game.bidding.*;
import mighty.game.deal.*;
import mighty.game.friend.CardFriend;
import mighty.game.friend.SpecialFriend;
import mighty.game.observation.DeclarerInfo;
import mighty.game.round.*;
import mighty.game.rule.Rules;
import mighty.game.setting.SettingProof;
import mighty.game.trick.PublicPlay;
import mighty.model.*;

/** D09 same-table audit: preparation choice and play-only policy effects are separate. */
public final class D09Replay {
  private static final long ORIGINAL = 19409727L;
  private static final List<Seat> SEATS = IntStream.range(0,5).mapToObj(Seat::new).toList();
  private static final Seat ME = SEATS.get(0), RIVAL = SEATS.get(1);
  private static final PlayOrder ORDER = PlayOrder.from(
      new TableLayout(GameMode.FIVE_PLAYER, SEATS), Set.copyOf(SEATS));
  private static final ChipEvaluation.Table LEDGER = new ChipEvaluation.Table(
      SEATS, Map.of(SEATS.get(0),40,SEATS.get(1),40,SEATS.get(2),40,SEATS.get(3),40,SEATS.get(4),40), 0);
  private static final RoundService LIVE = RoundService.strategic();
  private static final RulePlayPolicy POLICY = new RulePlayPolicy();
  private static final String FRIEND = "mighty.experimental.noTrumpJokerReturnSignal";
  private static final Bid AWARD = new Bid(16,Trump.NO_TRUMP), FINAL = new Bid(17,Trump.NO_TRUMP);
  private static final CardFriend JOKER = new CardFriend(Joker.INSTANCE);
  private static final StandardCard GUN = new StandardCard(Suit.DIAMOND,Rank.TWO);
  private static final StandardCard OPENING = new StandardCard(Suit.SPADE,Rank.QUEEN);
  private static final BidOffer ATTACK = new BidOffer(new Bid(16,Trump.HEART));
  private static final Bid OPEN = new Bid(15,Trump.NO_TRUMP);
  private static final Comparator<Card> LOW = Comparator.comparingInt(c -> ((StandardCard)c).rank().value());

  private record Layout(String cohort,long id,Map<Seat,List<Card>> hands,List<Card> kitty) {}
  private record Prep(List<Bid> beforeKitty,List<Bid> beforeDiscard,List<Bid> beforeFriend,
                      List<Card> buried, mighty.game.friend.FriendSelection friend,
                      Optional<StandardCard> lead,Optional<StandardCard> next,Optional<Suit> toss,
                      long elapsedNanos) {}
  private static void flags(boolean opening,boolean friend) {
    System.setProperty(NoTrumpOpeningHonorSignal.OPTION,Boolean.toString(opening));
    System.setProperty(FRIEND,Boolean.toString(friend));
  }

  private static RoundState start(Layout l) {
    var state = BiddingState.start(new DealParticipants(DealFormat.FIVE_PLAYER_OPENING,SEATS),ME);
    state=state.submit(new PublicBid(ME,new BidOffer(OPEN)));
    state=state.submit(new PublicBid(RIVAL,ATTACK));
    for(int i=2;i<5;i++)state=state.submit(new PublicBid(SEATS.get(i),BidPass.INSTANCE));
    state=state.submit(new PublicBid(ME,new BidOffer(AWARD)));
    state=state.submit(new PublicBid(RIVAL,BidPass.INSTANCE));
    return RoundState.start(ORDER,(BiddingResult)state.result().orElseThrow(),l.hands(),l.kitty(),
        state.history());
  }

  private static Prep prepare(Layout l,boolean both) {
    flags(both,both);
    try(var ledger=ChipEvaluation.bind(LEDGER,ME)) {
      var r=start(l);
      var t=System.nanoTime();
      int init=r.contractHistory().size();
      LIVE.advance(r);
      int pre=r.contractHistory().size();
      LIVE.advance(r);
      int post=r.contractHistory().size();
      LIVE.advance(r);
      var h=r.contractHistory();
      var info=(DeclarerInfo)r.currentView().privateInfo();
      return new Prep(h.subList(init,pre),h.subList(pre,post),h.subList(post,h.size()),
          info.discardedCards(),r.friendSelection().orElseThrow(),info.openingLead(),
          info.secondLead(),info.lateTossMain(),System.nanoTime()-t);
    } finally { flags(false,false); }
  }

  private static Prep controlled(Layout l) {
    var combined=new ArrayList<>(l.hands().get(ME)); combined.addAll(l.kitty());
    var clubs=combined.stream().filter(c->c instanceof StandardCard s && s.suit()==Suit.CLUB)
        .sorted(LOW).toList();
    if(clubs.size()!=4 || !clubs.contains(new StandardCard(Suit.CLUB,Rank.QUEEN)))
      throw new IllegalArgumentException("Controlled arm only uses original club kitty");
    return new Prep(List.of(),List.of(FINAL),List.of(),
        List.of(clubs.get(0), clubs.get(1), new StandardCard(Suit.CLUB,Rank.QUEEN)),JOKER,
        Optional.empty(),Optional.empty(),Optional.empty(),0L);
  }

  private static void play(Layout l,String preparation,Prep p,String arm,boolean trial) {
    flags(false,false);
    var r=start(l);
    for(var bid:p.beforeKitty())r.reviseContract(ME,bid);
    r.takeKitty(ME);
    for(var bid:p.beforeDiscard())r.reviseContract(ME,bid);
    r.discard(ME,p.buried());
    for(var bid:p.beforeFriend())r.reviseContract(ME,bid);
    r.chooseFriend(ME,p.friend());
    p.lead().ifPresent(c->r.planOpeningLeads(ME,c,p.next(),p.toss()));
    long elapsed=0;
    var actionTimes=new ArrayList<Long>();
    var actualPaths=new ArrayList<String>();
    try(var ledger=ChipEvaluation.bind(LEDGER,ME);
        var draw=ChipEvaluation.withDraw(l.hands(),l.kitty())) {
      while(r.phase()==GamePhase.PLAY) {
        var v=r.currentView();
        if(SettingProof.canDeclare(v)){r.declareSetting(v.self());break;}
        boolean opener=(arm.equals("B")||arm.equals("D")) && v.role()==Role.DECLARER;
        boolean receiver=(arm.equals("C")||arm.equals("D")) && v.role()==Role.FRIEND;
        flags(opener,receiver);
        long begin=System.nanoTime();
        Action move;
        if(arm.equals("E") && v.role()==Role.DECLARER && v.trick().isEmpty()
            && (v.trickNumber().isFirst() || v.trickNumber().value()==2
                && r.history().get(0).cards().get(0).action().card().equals(OPENING))
            && v.hand().contains(v.trickNumber().isFirst()?OPENING:GUN)) {
          move=new StandardPlay(v.trickNumber().isFirst()?OPENING:GUN,false);
        } else if(trial) {move=POLICY.chooseForContractTrial(v);}
        else {
          var chosen=POLICY.recommend(v);
          move=chosen.action();
        }
        long ns=System.nanoTime()-begin;
        actionTimes.add(ns);elapsed+=ns;
        actualPaths.add(v.self().index()+":"+move.card().toCode());
        r.play(new PublicPlay(v.self(),move));
      }
      var result=r.result().orElseThrow();
      var chip=ChipEvaluation.projection(result,p.friend()==SpecialFriend.NONE,ME);
      var history=r.history(); var f=result.friend().orElse(null);
      int jokerAt=0,mightyAt=0,developed=0,returnAt=0; String returned="-"; boolean recovery=false;
      for(var t:history) {
        int n=t.number().value();
        for(var x:t.cards()) {
          if(x.seat().equals(f)&&x.action().card()==Joker.INSTANCE&&t.winner().equals(f))jokerAt=n;
          if(x.seat().equals(ME)&&x.action().card().equals(Rules.mighty(r.contract().trump())))mightyAt=n;
        }
        var suit=Rules.conditionsFor(r.contract().trump(),t.number(),t.cards().get(0).action()).leadSuit();
        if(jokerAt>0&&n>jokerAt&&returnAt==0&&t.leader().equals(f)) {
          returned=suit.name();returnAt=n;recovery=t.winner().equals(ME);
        }
        if(n>1&&t.leader().equals(ME)&&t.winner().equals(ME)&&suit==Suit.DIAMOND
            && t.cards().get(0).action().card() instanceof StandardCard card
            && card.rank().value()<Rank.KING.value())developed++;
      }
      var opening=history.isEmpty()?"-":history.get(0).cards().get(0).action().card().toCode();
      var second=history.size()<2?"-":history.get(1).leader().index()+":"+history.get(1).cards().get(0).action().card().toCode();
      long[] times=actionTimes.stream().mapToLong(Long::longValue).sorted().toArray();
      System.out.println(String.join("\t","D09",l.cohort(),Long.toString(l.id()),preparation,
          trial?"trial":"live",arm,r.contractHistory().toString(),p.buried().toString(),p.friend().toString(),
          p.lead().map(Card::toCode).orElse("-"),p.next().map(Card::toCode).orElse("-"),
          opening,second,Integer.toString(jokerAt),returned,Boolean.toString(recovery),
          Integer.toString(developed),Integer.toString(mightyAt),Integer.toString(result.teamPoints()),
          Integer.toString(chip.immediate()),Integer.toString(chip.nominal()),Boolean.toString(result.succeeded()),
          Boolean.toString(result.teamPoints()<=result.contract().points()-10),
          Long.toString(elapsed/1000),Long.toString(times.length==0?0:times[times.length/2]/1000),
          Long.toString(times.length==0?0:times[Math.min(times.length-1,times.length*95/100)]/1000),
          Long.toString(p.elapsedNanos()/1_000_000),String.join(",",actualPaths)));
    } finally { flags(false,false); }
  }

  private static Layout layout(String group,long seed,List<Card> deck,List<Card> kitty) {
    var hands=new LinkedHashMap<Seat,List<Card>>();
    for(int i=0;i<5;i++)hands.put(SEATS.get(i),List.copyOf(deck.subList(10*i,10*i+10)));
    return new Layout(group,seed,hands,List.copyOf(kitty));
  }

  private static Layout conditioned(Layout reference,long seed,boolean fixedKitty,boolean fallbackProbe) {
    var own=reference.hands().get(ME); var rest=new ArrayList<>(DeckFactory.create());
    rest.removeAll(own);
    if(fixedKitty)rest.removeAll(reference.kitty());
    var rng=new Random(seed);
    for(int tries=0;tries<100000;tries++) {
      Collections.shuffle(rest,rng);
      var rival=BiddingHand.from(rest.subList(0,10));
      if(!new FirstBidPolicy(rival).genuine(ATTACK.bid())
          && !ContestedSuitAuction.plausiblePressure(rival,OPEN,ATTACK.bid()))continue;
      if(fallbackProbe) {
        int jokerRow=rest.indexOf(Joker.INSTANCE)/10;
        var friend=rest.subList(jokerRow*10,(jokerRow+1)*10);
        if(friend.stream().anyMatch(c->c instanceof StandardCard card&&card.suit()==Suit.DIAMOND)
            || friend.stream().filter(c->c instanceof StandardCard card&&card.suit()==Suit.SPADE).count()<2)
          continue;
      }
      var deck=new ArrayList<>(own);deck.addAll(rest);
      var kitty=fixedKitty?reference.kitty():deck.subList(50,53);
      return layout(fallbackProbe?"conditioned-void-friend":fixedKitty?"independent-rivals":"independent-kitty",seed,deck,kitty);
    }
    throw new IllegalStateException("no independent draw "+seed);
  }

  public static void main(String[] args) throws Exception {
    var base=new ArrayList<>(DeckFactory.create()); Collections.shuffle(base,new Random(ORIGINAL));
    var exact=layout("exact",ORIGINAL,base,base.subList(50,53));
    var previous=System.out;
    try(var out=new java.io.PrintStream(Path.of(args[0]).toFile(), StandardCharsets.UTF_8)) {
      System.setOut(out);
      System.out.println("# own="+exact.hands().get(ME)+" kitty="+exact.kitty()+" rival="+exact.hands().get(RIVAL));
      boolean fallbackProbe=Boolean.getBoolean("mighty.study.d09FallbackProbe");
      boolean controlledOnly=fallbackProbe||Boolean.getBoolean("mighty.study.d09ControlledOnly");
      var auto=controlledOnly?null:prepare(exact,false);
      var autoBoth=controlledOnly?null:prepare(exact,true);
      int n=Integer.parseInt(args[1]);
      for(int i=-1;i<n;i++) {
        var row=i<0?exact:conditioned(exact,(fallbackProbe?7919409727L:7619409727L)+i,true,fallbackProbe);
        var fixed=controlled(row);
        for(boolean trial:new boolean[]{false,true})for(String arm:List.of("A","B","C","D","E")) {
          play(row,"controlled",fixed,arm,trial);
          if(auto!=null&&!arm.equals("E"))play(row,"autonomous-preparation",auto,arm,trial);
        }
        if(i<0&&autoBoth!=null)for(boolean trial:new boolean[]{false,true})play(row,"autonomous-including-preparation",autoBoth,"D",trial);
        System.out.flush();
      }
      for(int i=0;!controlledOnly&&i<Math.min(n,8);i++) {
        var row=conditioned(exact,7819409727L+i,false,false);
        var prepared=prepare(row,false);
        for(boolean trial:new boolean[]{false,true})for(String arm:List.of("A","B","C","D")) {
          play(row,"autonomous-preparation",prepared,arm,trial);
        }
        System.out.flush();
      }
    } finally { System.setOut(previous); }
  }
}
