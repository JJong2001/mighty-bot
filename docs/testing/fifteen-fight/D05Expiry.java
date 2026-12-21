package mighty.ai.bidding;
import java.util.*;import mighty.ai.evaluation.PreparedRoundEvaluator;import mighty.ai.preparation.*;import mighty.game.*;import mighty.game.bidding.*;import mighty.game.deal.*;import mighty.game.round.*;import mighty.game.friend.*;import mighty.game.action.*;import mighty.game.observation.*;import mighty.game.rule.*;import mighty.game.trick.*;import mighty.model.*;import mighty.application.round.*;
public class D05Expiry extends D04EnvironmentReplay{
 static final List<Card> MUD=mighty.data.CardParser.parseList("D8 H4 SJ");
 static final Set<String> AUTO_FLAGS=new HashSet<>();
 static final Bid N20=new Bid(20,Trump.NO_TRUMP), C20=new Bid(20,Trump.CLUB), C18=new Bid(18,Trump.CLUB), THREAT=new Bid(16,Trump.DIAMOND);
 static final Map<String,String[]> transforms=Map.of(
  "1",new String[0],"2",new String[]{"H5:C9"},"3",new String[]{"H5:C9","HK:C7"},
  "4",new String[]{"CQ:CK"},"5",new String[]{"C4:CK"}, "X",new String[]{"H5:S7"},"Y",new String[]{"H5:C9","HK:S7"});
 static final List<String> cases=List.of("1","2","3","4","5","X","Y");
 static final List<String> arms=List.of("20CAEC");
 static Map<Seat,List<Card>> morph(Map<Seat,List<Card>> base,String cs){
   var m=new LinkedHashMap<Seat,List<Card>>();base.forEach((s,h)->m.put(s,new ArrayList<>(h)));
   for(var swap:transforms.get(cs)){
    var x=swap.split(":");var from=card(x[0]);var to=card(x[1]);
    var holder=SEATS.stream().filter(s->!s.equals(ME)&&m.get(s).contains(to)).findFirst().orElseThrow();
    m.get(ME).set(m.get(ME).indexOf(from),to);m.get(holder).set(m.get(holder).indexOf(to),from);
   }
   m.replaceAll((s,h)->List.copyOf(h));return m;
 }
 static StandardPlay p(String x){return new StandardPlay(card(x),false);}
 static Action lead(View v,String named,String low){
   if(!v.self().equals(ME))return null;var h=v.context().history();var trick=v.trick();
   if(h.size()==0&&trick.isEmpty())return p(named.equals("HA")&&v.hand().contains(card("H5"))?"H5":"DA");
   if(h.size()==1&&trick.isEmpty()&&h.get(0).winner().equals(ME)&&h.get(0).cards().get(0).action().card().equals(card("DA")))return p(named.equals("HA")&&v.hand().contains(card("HK"))?"HK":low);
   // All further responses belong to the unchanged live policies.
   return null;
 }
 static Action tail(View v){
  var h=v.context().history(); var curr=v.trick(); if(!v.self().equals(ME)||h.size()<2) return null;
  var x=h.get(1);var friend=x.winner();
  if(friend.equals(ME)||x.cards().stream().noneMatch(z->z.seat().equals(friend)&&z.action().card().equals(card("CA"))))return null;
  if(!curr.isEmpty()&&curr.get(0).seat().equals(friend)&&curr.get(0).action().card() instanceof StandardCard a &&a.suit()==Suit.CLUB&&v.hand().contains(card("SA")))return p("SA");
  if(!curr.isEmpty())return null;
  boolean mighty=h.stream().anyMatch(t->t.winner().equals(ME)&&t.cards().get(0).seat().equals(friend)&&isClub(t)&&t.cards().stream().anyMatch(z->z.seat().equals(ME)&&z.action().card().equals(card("SA"))));
  if(!mighty)return null;
  var known=new HashSet<Card>(v.hand());known.addAll(MUD);h.forEach(t->t.cards().forEach(z->known.add(z.action().card())));
  if(v.hand().contains(Joker.INSTANCE)&&(!known.contains(card("CK"))||v.hand().stream().allMatch(z->z==Joker.INSTANCE || z instanceof StandardCard sc && sc.suit()==Suit.CLUB)))return new JokerLead(Suit.CLUB);
  return v.hand().stream().filter(z->z instanceof StandardCard).map(z->(StandardCard)z).filter(z->z.suit()==Suit.CLUB)
    .filter(z->Arrays.stream(Rank.values()).filter(y->y.value()>z.rank().value()).allMatch(y->known.contains(new StandardCard(Suit.CLUB,y))))
    .max(Comparator.comparingInt(z->z.rank().value())).map(z->(Action)new StandardPlay(z,false)).orElse(null);
 }
 static String tracker(RoundState r,String code){
   for(var t:r.history())if(t.cards().stream().anyMatch(p->p.action().card().toCode().equals(code)))return ""+t.number().value();return "-";
 }
 static int holder(Map<Seat,List<Card>> hands,String code){return hands.entrySet().stream().filter(x->x.getValue().contains(card(code))).mapToInt(x->x.getKey().index()).findFirst().orElse(-1);}
 static boolean isClub(PublicTrick t){
   if(t.cards().isEmpty())return false;var a=t.cards().get(0).action();
   return a instanceof JokerLead j?j.declaredSuit()==Suit.CLUB:a.card() instanceof StandardCard c&&c.suit()==Suit.CLUB;
 }
 static void play(Map<Seat,List<Card>> hands,List<Card> kitty,int row,String cohort,String cs,String arm, Map<String,PreparationPlan> auto){
    var s=auction();var a=(BiddingResult)s.result().orElseThrow();
    var r=RoundState.start(ORDER,a,hands,kitty,s.history());
    String named=arm.contains("HA")?"HA":arm.equals("16CK")?"CK":"CA";
    if((named.equals("CK")&&hands.get(ME).contains(card("CK")))||(named.equals("HA")&&cs.equals("3")))return;
    try(var ledger=ChipEvaluation.bind(LEDGER,ME);var draw=ChipEvaluation.withDraw(hands,kitty)){
      r.takeKitty(ME);
      if(arm.equals("AUTO")){
        var prep=auto.get(cs);
        if(prep==null){prep=PLANNER.choose(r.discardView(ME),AWARD,r.contractHistory());auto.put(cs,prep);}
        PreparedRoundEvaluator.applyPreparation(r,prep);
      }else{
        if(arm.equals("18C"))r.reviseContract(ME,C18);
        if(arm.endsWith("C")&&!arm.equals("18C"))r.reviseContract(ME,C20);
        if(arm.startsWith("20"))r.reviseContract(ME,N20);
        r.discard(ME,MUD);r.chooseFriend(ME,new CardFriend(card(named)));
        String low=hands.get(ME).contains(card("C4"))?"C4":"C8";
        if(!arm.equals("18C"))while(r.phase()==GamePhase.PLAY){
          var v=r.currentView();var move=lead(v,named,low); if(move==null) move=tail(v);
          if(move!=null&&LegalActions.legalActions(new LegalActionContext(v.hand(),v.contract().trump(),
            new TrickNumber(v.context().history().size()+1),v.trick())).contains(move))r.play(new PublicPlay(v.self(),move));
          else LIVE.advance(r);
        }
      }
      var result=r.phase()==GamePhase.PLAY?LIVE.playToEnd(r):r.result().orElseThrow();
      var score=ChipEvaluation.projection(result,r.friendSelection().orElseThrow()==SpecialFriend.NONE,ME);
      var hist=r.history();int f=result.friend().map(Seat::index).orElse(-1);
      int fw=0, ft=-1, clubs=0, sideLost=0, aAfter=1,kAfter=1,nClubs2=0, mightyClub=0,jokerClub=0, namedEntry=0;var ex=new ArrayList<String>();
      for(int j=0;j<hist.size();j++){
        var t=hist.get(j);var club=isClub(t);
        if(t.winner().index()==f){fw++;if(ft<0)ft=j;}
        if(t.winner().index()==f && t.cards().stream().anyMatch(z->z.seat().index()==f&&z.action().card().toCode().equals(named)))namedEntry=1;
        var win=t.cards().stream().filter(z->z.seat().equals(ME)).findFirst().orElseThrow();
        if(t.winner().equals(ME)&&win.action().card() instanceof StandardCard st&&st.suit()==Suit.CLUB)clubs++;
        if(club&&win.action().card().equals(Rules.mighty(result.contract().trump())))mightyClub++;
        if(club&&win.action().card()==Joker.INSTANCE)jokerClub++;
        if(club&&nClubs2<2){
          nClubs2++;if(t.cards().stream().anyMatch(z->z.action().card().toCode().equals("CA")))aAfter=0;
          if(t.cards().stream().anyMatch(z->z.action().card().toCode().equals("CK")))kAfter=0;
        }
        if(!t.winner().equals(ME)&&t.winner().index()!=f){
          if(!club)sideLost+=t.cards().stream().filter(z->z.action().card().points()>0).count();
          ex.add(t.number().value()+":"+t.cards().get(0).action().card().toCode()+":"+t.winner().index());
        }
        if(cohort.equals("exact"))System.out.printf("TR\t%s\t%s\t%d\t%d\t%s%n",cs,arm,t.number().value(),t.winner().index(),t.cards());
      }
      String ret=ft>=0&&ft+1<hist.size()?hist.get(ft+1).cards().get(0).action().toString():"-";
      int k=holder(hands,"CK"), ac=holder(hands,"CA"),ha=holder(hands,"HA");
      long klen=k<0?0:hands.get(SEATS.get(k)).stream().filter(x->x instanceof StandardCard sc&&sc.suit()==Suit.CLUB).count();
      System.out.printf("D05\t%s\t%d\t%s\t%s\t%s\t%d\t%d\t%d\t%b\t%d\t%d\t%d\t%d\t%d\t%d\t%d\t%d\t%d\t%d\t%d\t%d\t%s\t%s\t%s\t%s\t%s\t%s%n",cohort,row,cs,arm,result.contract().points()+":"+result.contract().trump(),score.immediate(),score.nominal(),result.teamPoints(),result.succeeded(),f,fw,ac,k,klen,ha,clubs,sideLost,nClubs2,aAfter,kAfter,namedEntry,tracker(r,"CA"),tracker(r,"CK"),mightyClub+":"+jokerClub,ret,ex,r.friendSelection());
    }
 }
 public static void main(String[] args){
  String cohort=args[0];int n=Integer.parseInt(args[1]);int skip=args.length>2?Integer.parseInt(args[2]):0;
  var d=new ArrayList<>(DeckFactory.create());Collections.shuffle(d,new Random(17501482));var own=List.copyOf(d.subList(0,10));var kitty=List.copyOf(d.subList(50,53));var unseen=new ArrayList<>(DeckFactory.create());unseen.removeAll(own);unseen.removeAll(kitty);
  var rng=new Random(cohort.equals("uniform")?40160537:40160531);
  Map<String,PreparationPlan> auto=new HashMap<>();
  for(int i=0;i<n+skip;i++){
    var base=new LinkedHashMap<Seat,List<Card>>();base.put(ME,own);
    int tries=0;
    while(true){
      if(++tries>100000)throw new IllegalStateException("sampling");
      if(!cohort.equals("exact"))Collections.shuffle(unseen,rng);
      for(int j=1;j<5;j++)base.put(SEATS.get(j),List.copyOf(cohort.equals("exact")?d.subList(j*10,j*10+10):unseen.subList((j-1)*10,j*10)));
      if(!cohort.equals("cond")||cases.stream().allMatch(cs->new FirstBidPolicy(BiddingHand.from(morph(base,cs).get(RIVAL))).genuine(THREAT)))break;
    }
    if(i<skip)continue;
    for(var cs:List.of("3")){
      var hands=morph(base,cs);
      if(cohort.equals("exact"))System.out.printf("DEAL\t%s\t%s\t%s%n",cs,hands,kitty);
      for(var arm:arms)play(hands,kitty,i,cohort,cs,arm,auto);
    }
  }
 }
}
