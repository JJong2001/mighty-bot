package mighty.ai.bidding;

import java.util.*;
import java.time.Duration;
import mighty.ai.preparation.*;
import mighty.ai.play.RulePlayPolicy;
import mighty.application.round.RoundService;
import mighty.game.*;
import mighty.game.bidding.*;
import mighty.game.deal.*;
import mighty.game.friend.SpecialFriend;
import mighty.game.observation.BiddingView;
import mighty.game.round.*;
import mighty.model.*;
import static mighty.ai.bidding.B08R2Pilot.*;

/** Independent, paired auction replay. No hidden hands or kitty passed to a bidder. */
public final class B08R2Independent {
  static final String[] ARMS = {"A","B","C"};
  static final RuleBiddingPolicy LIVE = new RuleBiddingPolicy(Duration.ofSeconds(10));
  static final RoundService QUICK = new RoundService(new RuleDiscardPolicy(),new RuleFriendPolicy(),
      new RulePlayPolicy()::chooseForContractTrial);
  static final RoundService FULL = RoundService.strategic();
  static final Trump[] SUITS = {Trump.SPADE,Trump.DIAMOND,Trump.HEART,Trump.CLUB};
  static final BidOffer OPEN = bid(15,Trump.NO_TRUMP);
  record Key(List<Card> own, List<PublicBid> history, String arm) {}
  record Choice(BiddingAction action, long nanos, String end) {}
  static final Map<Key,Choice> CACHE = new HashMap<>();
  record RoundKey(List<PublicBid> auction, String preparation, boolean full) {}
  record Finished(RoundState round,String before) {}
  static final Map<RoundKey,Finished> FINISHED_ROUNDS = new HashMap<>();
  static void configure(String arm) {
    System.setProperty(NoTrumpRebidRevised.PROPERTY,Boolean.toString(arm.equals("B")));
    System.setProperty(NoTrumpRebidRevised.PRIORITY,Boolean.toString(arm.equals("C")));
  }
  static Choice live(BiddingView view,String arm) {
    Key key = new Key(List.copyOf(view.hand()),List.copyOf(view.bidding().history()),arm);
    return CACHE.computeIfAbsent(key,k->{
      configure(arm);
      var d=new AuctionDiagnostics();
      long start=System.nanoTime();
      try(var ledger=ChipEvaluation.bind(table,view.self())){
        var action=LIVE.choose(view,d);
        long elapsed=System.nanoTime()-start;
        if(d.worker!=null) d.worker.join(2500);
        if(d.worker!=null && d.worker.isAlive()) throw new IllegalStateException("Worker survived option scope");
        return new Choice(action,elapsed,String.valueOf(d.stop));
      }catch(InterruptedException ex){Thread.currentThread().interrupt();throw new IllegalStateException(ex);}
      finally{if(d.worker==null || !d.worker.isAlive())configure("A");}
    });
  }
  static String code(BiddingAction a) {
    return a instanceof BidOffer x?code(x.bid()):"PASS";
  }
  static String code(Bid b){return b.points()+":"+b.trump();}
  static BiddingState empty(){
    return BiddingState.start(new DealParticipants(DealFormat.FIVE_PLAYER_OPENING,seats),me);
  }
  static String cards(Collection<? extends Card> cards){
    return String.join(",",cards.stream().map(Card::toCode).toList());
  }
  static BidOffer augment(BiddingView v,boolean initial) {
    var legal=LegalBiddingActions.bidAndPassActions(v.bidding());
    return Arrays.stream(SUITS).filter(s->ceiling(v.hand(),s)>=(initial?16:17))
        .map(s->bid(initial?16:17,s)).filter(legal::contains)
        .max(Comparator.comparingInt(x->CandidateResources.from(BiddingHand.from(v.hand()),x.bid().trump()).length()))
        .orElse(null);
  }
  static void play(long seed,int i,String bucket,Map<Seat,List<Card>> hands,List<Card> kitty,
      boolean aggressiveFirst,boolean aggressiveFollow,String arm,Trump fixed,
      boolean liveRivals,boolean fullPlay,boolean singleSeat) {
    var state=empty().submit(new PublicBid(me,OPEN),hands.get(me),40);
    if(fixed!=null){
      state=state.submit(new PublicBid(rival,bid(16,fixed)),hands.get(rival),40);
      for(int k=2;k<5;k++)state=state.submit(new PublicBid(seats.get(k),BidPass.INSTANCE),hands.get(seats.get(k)),40);
    }
    boolean attacked=fixed!=null; boolean competed=false; String first="-",stop="-";long nanos=0;
    var light=AuctionContinuation.lightPolicy(null,AuctionContinuation::pairedEntryRoll);
    while(!state.isFinished()){
      var who=state.currentSeat().orElseThrow();
      var v=new BiddingView(who,hands.get(who),40,state);
      var top=(BidOffer)state.highestBid().orElseThrow().action();
      BiddingAction move=BidPass.INSTANCE;
      if(who.equals(me)){
        var result=first.equals("-") && fixed!=null && (arm.equals("P")||arm.equals("N"))
            ?new Choice(arm.equals("P")?BidPass.INSTANCE:bid(16,Trump.NO_TRUMP),0,"FORCED")
            :live(v,first.equals("-")?arm:arm.equals("B")?"B":"A");
        move=result.action();
        if(first.equals("-")){
          first=code(move); stop=result.end(); nanos=result.nanos();
        }
      }else if(!singleSeat || who.equals(rival)){
        move=liveRivals?live(v,"A").action():light.apply(v);
        boolean init=top.equals(OPEN);
        if(move==BidPass.INSTANCE && ((init && aggressiveFirst)
            || (top.equals(bid(16,Trump.NO_TRUMP)) && state.highestBid().orElseThrow().seat().equals(me) && aggressiveFollow))){
          var extension=augment(v,init);
          if(extension!=null)move=extension;
        }
        if(move instanceof BidOffer x && x.bid().trump()!=Trump.NO_TRUMP){
          if(init && x.bid().points()==16)attacked=true;
          if(x.bid().points()>=17 && first.indexOf(':')>0)competed=true;
        }
      }
      state=state.submit(new PublicBid(who,move),hands.get(who),40);
    }
    var award=(BiddingResult)state.result().orElseThrow();
    var rk=new RoundKey(List.copyOf(state.history()),arm.equals("B")?"B":"A",fullPlay);
    var previous=FINISHED_ROUNDS.get(rk);
    RoundState round;
    String before;
    if(previous!=null){
      round=previous.round();before=previous.before();
    }else{
    round=RoundState.start(order,award,hands,kitty,state.history());
    try(var ledger=ChipEvaluation.bind(table,award.declarer())){
      configure(award.declarer().equals(me)?rk.preparation():"A");
      // This step is BEFORE_KITTY. Do not bind the actual hidden draw to the policy.
      FULL.advance(round);
      before=code(round.contract());
      for(int steps=0;round.phase()!=GamePhase.FINISHED;steps++){
        if(steps>=60)throw new IllegalStateException("Unfinished round");
        var actor=round.currentSeat().orElseThrow();
        configure(actor.equals(me)?rk.preparation():"A");
        (!fullPlay && round.phase()==GamePhase.PLAY?QUICK:FULL).advance(round);
      }
    }finally{configure("A");}
    FINISHED_ROUNDS.put(rk,new Finished(round,before));
    }
    var end=round.result().orElseThrow();
    int chips;
    try(var ledger=ChipEvaluation.bind(table,me);var draw=ChipEvaluation.withDraw(hands,kitty)){
      chips=ChipEvaluation.projection(end,round.friendSelection().orElseThrow()==SpecialFriend.NONE,me).immediate();
    }
    var role=end.declarer().equals(me)?"D":end.friend().filter(me::equals).isPresent()?"F":"O";
    var buried=new ArrayList<>(hands.get(award.declarer()));buried.addAll(kitty);
    var tricks=new StringJoiner(";");
    for(var trick:round.history()){
      var t=new StringJoiner(",");
      for(var p:trick.cards()){
        t.add(p.seat().index()+":"+p.action());
        if(p.seat().equals(award.declarer()))buried.remove(p.action().card());
      }
      tricks.add(t.toString());
    }
    String auction=String.join(",",state.history().stream().map(x->x.seat().index()+":"+code(x.action())).toList());
    System.out.println(String.join("\t","BOARD",""+seed,""+i,bucket,
      fixed!=null?"A":singleSeat?"B_SINGLE":"B_ALL",(aggressiveFirst?"1":"0")+(aggressiveFollow?"1":"0"),arm,
      ""+attacked,first,""+competed,role,code(award.contract()),before,code(end.contract()),
      ""+end.succeeded(),""+(end.teamPoints()<=end.contract().points()-10),""+chips,
      ""+(nanos/1_000_000.0),stop,cards(hands.get(me)),cards(kitty),auction,cards(buried),
      round.friendSelection().orElseThrow().toString(),tricks.toString()));
    System.out.flush();
  }
  static void cases(String path)throws Exception{
    for(String row:java.nio.file.Files.readAllLines(java.nio.file.Path.of(path))){
      var f=row.split("\t"); long seed=Long.parseLong(f[1]);
      var deck=new ArrayList<>(DeckFactory.create());Collections.shuffle(deck,new Random(seed));
      var hands=new HashMap<Seat,List<Card>>();
      for(int k=0;k<5;k++)hands.put(seats.get(k),List.copyOf(deck.subList(10*k,10*k+10)));
      var kitty=List.copyOf(deck.subList(50,53));
      var trump=Arrays.stream(SUITS).filter(t->t.name().startsWith(f[7].substring(2))).findFirst().orElseThrow();
      FINISHED_ROUNDS.clear();
      for(String arm:ARMS)play(seed,0,f[0],hands,kitty,false,false,arm,trump,true,true,false);
    }
  }
  static void auditPilot(String path,String rawPath)throws Exception{
    var layout=new HashMap<String,String[]>();
    for(String row:java.nio.file.Files.readAllLines(java.nio.file.Path.of(path))){
      var f=row.split("\t");layout.put(f[0],f);
    }
    var seen=new HashSet<String>();
    for(String row:java.nio.file.Files.readAllLines(java.nio.file.Path.of(rawPath))){
      var f=row.split("\t");
      if(!seen.add(f[0]+"/"+f[2])||Boolean.parseBoolean(f[3]))continue;
      var family=layout.get(f[0]); long seed=Long.parseLong(family[1]); int i=Integer.parseInt(f[1]);
      var deck=new ArrayList<>(DeckFactory.create());Collections.shuffle(deck,new Random(seed));
      var rest=new ArrayList<>(deck.subList(10,53));Collections.shuffle(rest,new Random(seed*100003+i));
      var opening=empty().submit(new PublicBid(me,OPEN),deck.subList(0,10),40);
      var v=new BiddingView(rival,List.copyOf(rest.subList(0,10)),40,opening);
      var actual=live(v,"A");
      System.out.printf("AUDIT\t%s\t%d\t%s\t%s\t%s\t%.2f%n",f[0],i,f[2],family[7],
          code(actual.action()),actual.nanos()/1_000_000.0);
      System.out.flush();
    }
  }
  static void beforeKitty(String path)throws Exception{
    for(String row:java.nio.file.Files.readAllLines(java.nio.file.Path.of(path))){
      var f=row.split("\t");if(!Set.of("A","C","J","P").contains(f[0]))continue;
      long seed=Long.parseLong(f[1]);
      var deck=new ArrayList<>(DeckFactory.create());Collections.shuffle(deck,new Random(seed));
      var hands=new HashMap<Seat,List<Card>>();
      for(int k=0;k<5;k++)hands.put(seats.get(k),List.copyOf(deck.subList(10*k,10*k+10)));
      var kitty=List.copyOf(deck.subList(50,53));
      var trump=Arrays.stream(SUITS).filter(t->t.name().startsWith(f[7].substring(2))).findFirst().orElseThrow();
      var st=empty().submit(new PublicBid(me,OPEN)).submit(new PublicBid(rival,bid(16,trump)));
      for(int k=2;k<5;k++)st=st.submit(new PublicBid(seats.get(k),BidPass.INSTANCE));
      st=st.submit(new PublicBid(me,bid(16,Trump.NO_TRUMP))).submit(new PublicBid(rival,BidPass.INSTANCE));
      var award=(BiddingResult)st.result().orElseThrow();
      for(String arm:List.of("A","B","C")){
        var round=RoundState.start(order,award,hands,kitty,st.history());
        configure(arm);
        try(var ledger=ChipEvaluation.bind(table,me)){ FULL.advance(round); }
        finally{configure("A");}
        System.out.println("PREKITTY\t"+f[0]+"\t"+arm+"\t"+code(round.contract()));
        System.out.flush();
      }
    }
  }
  static void exactBoard(long seed,int i){
    var deck=new ArrayList<>(DeckFactory.create());Collections.shuffle(deck,new Random(seed));
    var own=List.copyOf(deck.subList(0,10));
    var rest=new ArrayList<>(deck.subList(10,53));Collections.shuffle(rest,new Random(seed*21803+i));
    var hands=new HashMap<Seat,List<Card>>();hands.put(me,own);
    for(int k=1;k<5;k++)hands.put(seats.get(k),List.copyOf(rest.subList(10*k-10,10*k)));
    var kitty=List.copyOf(rest.subList(40,43));
    // Isolate auction-model drift from a change confined to gameplay.
    for(boolean liveRivals:List.of(false,true))for(String arm:ARMS)
      play(seed,i,liveRivals?"LIVE_RIVALS":"MATCHED_LIGHT_RIVALS",hands,kitty,false,false,arm,
        null,liveRivals,true,false);
  }
  static void friendSensitivity(long seed,int i,Trump rivalSuit,String leadCode){
    var deck=new ArrayList<>(DeckFactory.create());Collections.shuffle(deck,new Random(seed));
    var own=List.copyOf(deck.subList(0,10));
    var rest=new ArrayList<>(deck.subList(10,53));Collections.shuffle(rest,new Random(seed*21803+i));
    var hands=new HashMap<Seat,List<Card>>();hands.put(me,own);
    for(int k=1;k<5;k++)hands.put(seats.get(k),List.copyOf(rest.subList(10*k-10,10*k)));
    var kitty=List.copyOf(rest.subList(40,43));
    var st=empty().submit(new PublicBid(me,OPEN)).submit(new PublicBid(rival,bid(16,rivalSuit)));
    for(int k=2;k<5;k++)st=st.submit(new PublicBid(seats.get(k),BidPass.INSTANCE));
    st=st.submit(new PublicBid(me,bid(16,Trump.NO_TRUMP))).submit(new PublicBid(rival,BidPass.INSTANCE));
    var award=(BiddingResult)st.result().orElseThrow();
    var prepare=RoundState.start(order,award,hands,kitty,st.history());
    try(var ledger=ChipEvaluation.bind(table,me)){FULL.advance(prepare);FULL.advance(prepare);}
    var prepared=prepare.friendView(me);
    var names=new ArrayList<mighty.game.friend.FriendSelection>();
    names.add(SpecialFriend.NONE);names.add(SpecialFriend.FIRST_TRICK);
    for(var c:mighty.data.CardParser.parseList("CA HA DK HK")){
      if(!prepared.hand().contains(c)&&!prepared.discardedCards().contains(c))names.add(new mighty.game.friend.CardFriend(c));
    }
    for(var selection:names){
      var r=RoundState.start(order,award,hands,kitty,st.history());
      if(!award.contract().equals(prepared.contract()))throw new IllegalStateException("expected fixed 16NT preparation");
      r.takeKitty(me);r.discard(me,prepared.discardedCards());r.chooseFriend(me,selection);
      var lead=prepared.hand().stream().filter(c->c.toCode().equals(leadCode)).findFirst().orElseThrow();
      r.planOpeningLead(me,(StandardCard)lead);
      try(var ledger=ChipEvaluation.bind(table,me)){
       while(r.phase()!=GamePhase.FINISHED)FULL.advance(r);
       var end=r.result().orElseThrow();
       try(var draw=ChipEvaluation.withDraw(hands,kitty)){
        System.out.println("FRIEND_SENSITIVITY\t"+seed+"\t"+selection+"\t"+end.teamPoints()+"\t"+
            end.succeeded()+"\t"+ChipEvaluation.projection(end,selection==SpecialFriend.NONE,me).immediate()+"\t"+cards(prepared.discardedCards()));
       }
      }
    }
  }
  public static void main(String[] args)throws Exception{
    if(args[0].equals("friend")){friendSensitivity(Long.parseLong(args[1]),Integer.parseInt(args[2]),Trump.valueOf(args[3]),args[4]);return;}
    if(args[0].equals("exact")){exactBoard(Long.parseLong(args[1]),Integer.parseInt(args[2]));return;}
    if(args[0].equals("before")){beforeKitty(args[1]);return;}
    if(args[0].equals("audit")){auditPilot(args[1],args[2]);return;}
    if(args[0].equals("cases")){ cases(args[1]); return; }
    int per=Integer.parseInt(args[0]), allocations=Integer.parseInt(args[1]);
    boolean liveRivals=Arrays.asList(args).contains("live");
    boolean fullPlay=Arrays.asList(args).contains("full");
    boolean single=Arrays.asList(args).contains("single");
    boolean fixedOnly=Arrays.asList(args).contains("fixed");
    boolean naturalOnly=Arrays.asList(args).contains("natural");
    var counts=new HashMap<String,Integer>();
    long firstSeed=naturalOnly?98410000:98170000;
    for(long seed=firstSeed;seed<firstSeed+100000 && counts.values().stream().mapToInt(x->x).sum()<per*(naturalOnly?1:4);seed++){
      var deck=new ArrayList<>(DeckFactory.create());Collections.shuffle(deck,new Random(seed));
      var own=List.copyOf(deck.subList(0,10));
      var profiles=Arrays.stream(SUITS).map(s->NoTrumpRebidRevised.assess(BiddingHand.from(own),s)).toList();
      long n=profiles.stream().filter(NoTrumpRebidRevised.Assessment::eligible).count();
      var bucket=n==0?"PASS_GUARD":n<4?"BOUNDARY":profiles.stream().anyMatch(NoTrumpRebidRevised.Assessment::preemption)?"PREEMPT":"ENTRY";
      if(counts.getOrDefault(bucket,0)>=per)continue;
      if(naturalOnly && EarlyAuctionPlan.assess(BiddingHand.from(own)).likelihood(null,OPEN.bid())==0)continue;
      var natural=live(new BiddingView(me,own,40,empty()),"A");
      if(naturalOnly && !natural.action().equals(OPEN))continue;
      counts.merge(bucket,1,Integer::sum);
      System.out.println("HAND\t"+seed+"\t"+bucket+"\t"+cards(own)+"\t"+code(natural.action())+"\t"+natural.end());
      System.out.flush();
      for(int i=0;i<allocations;i++){
        var rest=new ArrayList<>(deck.subList(10,53));Collections.shuffle(rest,new Random(seed*21803+i));
        var hands=new HashMap<Seat,List<Card>>();hands.put(me,own);
        for(int k=1;k<5;k++)hands.put(seats.get(k),List.copyOf(rest.subList(10*k-10,10*k)));
        var kitty=List.copyOf(rest.subList(40,43));
        FINISHED_ROUNDS.clear();
        var opening=empty().submit(new PublicBid(me,OPEN),own,40);
        var v=new BiddingView(rival,hands.get(rival),40,opening);
        var naturalAttack=AuctionContinuation.lightPolicy(null,AuctionContinuation::pairedEntryRoll).apply(v);
        var candidate=naturalAttack instanceof BidOffer x&&x.bid().points()==16&&x.bid().trump()!=Trump.NO_TRUMP
            ?x:augment(v,true);
        for(int k=0;k<3;k++){
          var arm=ARMS[(int)((seed+i+k)%3)];
          if(!fixedOnly)for(boolean first:List.of(false,true))for(boolean follow:List.of(false,true))
            play(seed,i,bucket,hands,kitty,first,follow,arm,null,liveRivals,fullPlay,single);
          if(!single && candidate!=null)
            for(boolean follow:List.of(false,true))
              play(seed,i,bucket,hands,kitty,false,follow,arm,candidate.bid().trump(),liveRivals,fullPlay,false);
        }
        if(!single && candidate!=null && Arrays.asList(args).contains("forced"))
          for(String arm:List.of("P","N"))for(boolean follow:List.of(false,true))
            play(seed,i,bucket,hands,kitty,false,follow,arm,candidate.bid().trump(),liveRivals,fullPlay,false);
      }
    }
    System.out.println("COMPLETE\t"+counts);
  }
}
