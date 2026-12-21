package mighty.ai.bidding;
import java.util.*;import mighty.ai.preparation.*;import mighty.ai.evaluation.*;import mighty.game.*;import mighty.game.bidding.*;import mighty.game.deal.*;import mighty.game.round.*;import mighty.game.friend.*;import mighty.game.action.*;import mighty.game.observation.*;import mighty.game.rule.*;import mighty.game.trick.*;import mighty.model.*;import mighty.application.round.*;
public class D04FriendBranch { static final List<Seat> SEATS=java.util.stream.IntStream.range(0,5).mapToObj(Seat::new).toList(); static final ChipEvaluation.Table LEDGER=new ChipEvaluation.Table(SEATS,Map.of(SEATS.get(0),40,SEATS.get(1),40,SEATS.get(2),40,SEATS.get(3),40,SEATS.get(4),40),0); static BidOffer bid(String x){return new BidOffer(new Bid(Integer.parseInt(x.substring(0,2)),Arrays.stream(Trump.values()).filter(t->t.name().startsWith(x.substring(2))).findFirst().orElseThrow()));}
 static StandardCard c(String x){return (StandardCard)mighty.data.CardParser.parseList(x).get(0);}
 static List<Card> bury=mighty.data.CardParser.parseList("D8 H4 SJ");
 static final Seat me=SEATS.get(0), rival=SEATS.get(1);
 static final BidOffer threat=bid("16D"), own=bid("16N");
 static final RoundService service=RoundService.strategic();
 static Action legal(View v,Action want){return want!=null && LegalActions.legalActions(new LegalActionContext(v.hand(),v.contract().trump(),new TrickNumber(v.context().history().size()+1),v.trick())).contains(want)?want:null;}
 static StandardPlay play(String x){return new StandardPlay(c(x),false);}
 static Set<Card> used(View v){
  var s=new HashSet<Card>(v.hand());s.addAll(bury);
  v.context().history().forEach(t->t.cards().forEach(p->s.add(p.action().card())));
  return s;
 }
 static Action alter(View v,String arm){
  if(!v.self().equals(me))return null;
  var h=v.context().history();var trick=v.trick();int n=h.size();
  if(n==0&&trick.isEmpty())return play("DA");
  if(n==1&&trick.isEmpty()&&h.get(0).winner().equals(me)&&h.get(0).cards().get(0).action().card().equals(c("DA")))return play("C4");
  if(!(arm.equals("E")||arm.equals("F"))||n<2||!h.get(1).cards().get(0).action().card().equals(c("C4"))||
     !h.get(1).cards().stream().anyMatch(p->p.seat().equals(h.get(1).winner())&&p.action().card().equals(c("CA"))))return null;
  var f=h.get(1).winner();
  if(!trick.isEmpty() && trick.get(0).seat().equals(f)
      && trick.get(0).action().card() instanceof StandardCard lead && lead.suit()==Suit.CLUB
      && v.hand().contains(c("SA")))return play("SA");
  boolean mightyRecovery=h.stream().anyMatch(t->t.winner().equals(me)&&t.cards().get(0).seat().equals(f)&&
      t.cards().get(0).action().card() instanceof StandardCard cv &&cv.suit()==Suit.CLUB&&
      t.cards().stream().anyMatch(p->p.seat().equals(me)&&p.action().card().equals(c("SA"))));
  if(trick.isEmpty()&&mightyRecovery&&v.hand().contains(Joker.INSTANCE)&&!used(v).contains(c("CK")))return new JokerLead(Suit.CLUB);
  if(trick.isEmpty()&&mightyRecovery){
    var seen=used(v);
    return v.hand().stream().filter(p->p instanceof StandardCard).map(p->(StandardCard)p).filter(p->p.suit()==Suit.CLUB)
     .filter(p->Arrays.stream(Rank.values()).filter(x->x.value()>p.rank().value()).allMatch(x->seen.contains(new StandardCard(Suit.CLUB,x))))
     .max(Comparator.comparingInt(p->p.rank().value())).map(p->(Action)new StandardPlay(p,false)).orElse(null);
  }
  // Let the normal policy follow a heart to the friend's A or decide a discard.
  return null;
 }
 static Action friendBranch(View v){
   var h=v.context().history();
   if(h.size()<2 || !v.trick().isEmpty())return null;
   var entry=h.get(1);
   if(!entry.winner().equals(v.self()) ||
      !(entry.cards().get(0).action().card() instanceof StandardCard lead) || lead.suit()!=Suit.CLUB ||
      !entry.cards().stream().anyMatch(p->p.seat().equals(v.self()) && p.action().card().equals(c("CA"))))return null;
   if(!v.hand().stream().anyMatch(x->x instanceof StandardCard sc && sc.suit()==Suit.CLUB))return null;
   var own=v.hand().stream().filter(StandardCard.class::isInstance).map(StandardCard.class::cast).toList();
   if(h.size()==2){
     // Without seeing the declarer's hand, a side ace is an opportunity, not
     // a guaranteed winner: an unseen special can beat it. Leave the fallback.
     var side=own.stream().filter(x->x.suit()!=Suit.CLUB&&x.rank()==Rank.ACE&&!x.equals(Rules.mighty(Trump.NO_TRUMP))).findFirst();
     if(side.isPresent())return new StandardPlay(side.get(),false);
   }
   if(h.size()==2 || (h.size()==3 && h.get(2).winner().equals(v.self()) && h.get(2).cards().get(0).seat().equals(v.self())))
      return own.stream().filter(x->x.suit()==Suit.CLUB).min(Comparator.comparingInt(x->x.rank().value()))
          .map(x->(Action)new StandardPlay(x,false)).orElse(null);
   return null;
 }
 public static void main(String[] args){
 var seats=SEATS;var order=PlayOrder.from(new TableLayout(GameMode.FIVE_PLAYER,seats),Set.copyOf(seats));
 var deck=new ArrayList<>(DeckFactory.create());Collections.shuffle(deck,new Random(17501482));
 var my=List.copyOf(deck.subList(0,10));var kitty=List.copyOf(deck.subList(50,53));var eval=new PreparationPlanner();
 var b=BiddingState.start(new DealParticipants(DealFormat.FIVE_PLAYER_OPENING,seats),me)
  .submit(new PublicBid(me,bid("15N"))).submit(new PublicBid(rival, threat));
 for(int j=2;j<5;j++)b=b.submit(new PublicBid(seats.get(j),BidPass.INSTANCE));
 b=b.submit(new PublicBid(me,own)).submit(new PublicBid(rival,BidPass.INSTANCE));
 var a=(BiddingResult)b.result().orElseThrow();
 String cohort=args[0];int n=Integer.parseInt(args[1]);
 var rng=new Random(cohort.equals("uniform")?67248201:58230021);
 var unseen=new ArrayList<>(DeckFactory.create());unseen.removeAll(my);unseen.removeAll(kitty);
 PreparationPlan autonomous=null;String aMode="";
 for(int i=0;i<n;i++){
  if(!cohort.equals("exact")){
    int tries=0;do{Collections.shuffle(unseen,rng);if(++tries>50000)throw new IllegalStateException("too many draws");}
    while(cohort.equals("conditioned")&&!new FirstBidPolicy(BiddingHand.from(unseen.subList(0,10))).genuine(threat.bid()));
  }
  var hands=new LinkedHashMap<Seat,List<Card>>();hands.put(me,my);
  for(int k=1;k<5;k++)hands.put(seats.get(k),List.copyOf(cohort.equals("exact")?deck.subList(k*10,k*10+10):unseen.subList((k-1)*10,k*10)));
  for(String arm:List.of("E","F")){
   var r=RoundState.start(order,a,hands,kitty,b.history());
   try(var ledger=ChipEvaluation.bind(LEDGER,me);var draw=ChipEvaluation.withDraw(hands,kitty)){
    r.takeKitty(me); // required fixed final 16NT study
    if(arm.equals("A")){
      if(autonomous==null){
        var v=r.discardView(me);
        autonomous=eval.choose(v,own.bid(),List.of(own.bid()));aMode="live kept";
        if(!autonomous.contract().equals(own.bid())||autonomous.publicReturn().isPresent()){
          aMode="live proposed "+autonomous.contract()+"; exact-contract sampled fallback";
          autonomous=eval.chooseSampledKeeping(v);
        }
        System.out.println("AUTONOMOUS "+aMode+" "+autonomous);
      }
      r.discard(me,autonomous.discarded());r.chooseFriend(me,autonomous.friend());
      if(autonomous.openingLead().isPresent())r.planOpeningLeads(me,autonomous.openingLead().get(),autonomous.secondLead(),autonomous.lateTossMain());
    } else {
      r.discard(me,bury);r.chooseFriend(me,new CardFriend(c(arm.equals("B")?"HA":arm.equals("G")?"CK":"CA")));
      if(arm.equals("B"))r.planOpeningLeads(me,c("H5"),Optional.empty(),Optional.empty());
    }
    var forced=new ArrayList<String>();var legalReject=new ArrayList<String>();
    if(Set.of("D","E","F","G").contains(arm)){
      while(r.phase()==GamePhase.PLAY){
        var v=r.currentView();var want=arm.equals("F")&&!v.self().equals(me)?friendBranch(v):alter(v,arm);var allowed=legal(v,want);
        if(want!=null&&allowed==null)legalReject.add((v.context().history().size()+1)+":"+want);
        if(allowed==null)service.advance(r);
        else{forced.add((v.context().history().size()+1)+":"+v.self().index()+":"+allowed);r.play(new PublicPlay(v.self(),allowed));}
      }
    }else service.playToEnd(r);
    var result=r.result().orElseThrow();var p=ChipEvaluation.projection(result,r.friendSelection().orElseThrow()==SpecialFriend.NONE,me);
    int k=hands.entrySet().stream().filter(e->e.getValue().contains(c("CK"))).mapToInt(e->e.getKey().index()).findFirst().orElse(-1);
    long klen=k<0?0:hands.get(seats.get(k)).stream().filter(x->x instanceof StandardCard sc&&sc.suit()==Suit.CLUB).count();
    var h=r.history();int f=result.friend().map(Seat::index).orElse(-1);
    int ft=-1;for(int l=0;l<h.size();l++)if(h.get(l).winner().index()==f){ft=l;break;}
    var ret=ft>=0&&ft+1<h.size()?h.get(ft+1).cards().get(0).action().toString():"-";
    long fw=h.stream().filter(t->t.winner().index()==f).count();
    long clubs=h.stream().filter(t->t.winner().equals(me)&&t.cards().stream().anyMatch(card->card.seat().equals(me)&&card.action().card() instanceof StandardCard sc&&sc.suit()==Suit.CLUB)).count();
    System.out.printf("D04\t%s\t%d\t%s\t%d\t%d\t%d\t%b\t%d\t%d\t%d\t%d\t%d\t%s\t%s\t%s\t%s\n",cohort,i,arm,p.immediate(),p.nominal(),result.teamPoints(),result.succeeded(),f,fw,k,klen,clubs,ret,forced,legalReject,r.friendSelection());
    if(cohort.equals("exact"))for(var t:h)System.out.println("TR "+arm+" "+t);
   }
  }
 }
 }
}
