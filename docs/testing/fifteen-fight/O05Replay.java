package mighty.ai.bidding;

import java.util.*;
import mighty.ai.play.PlayFacts;
import mighty.ai.play.PlayDecision;
import mighty.game.observation.View;
import mighty.ai.play.RulePlayPolicy;
import mighty.ai.play.opposition.OppositionSuitSharing;
import mighty.game.*;
import mighty.game.bidding.*;
import mighty.game.deal.DeckFactory;
import mighty.game.friend.*;
import mighty.game.round.*;
import mighty.game.rule.Rules;
import mighty.game.setting.SettingProof;
import mighty.game.trick.PublicPlay;
import mighty.model.*;

/** O05 coordinated replay. Matching uses the same complete deal; all policies receive only View. */
public final class O05Replay extends O04Replay {
  static final String DEADLINE = "mighty.experimental.oppositionDefenseDeadline";
  static final String RESIDUAL = "mighty.experimental.oppositionResidualSuit";
  record Guard(int seat, Suit suit) {}
  record Result(int points, int declarerChips, double oppositionChips, int oppositionPoints,
      String[] actions, int[] turns, List<Long> times, int saves, int cashes, int duplicates,
      int coverEmpty, String moments) {}

  static void flags(int arm) {
    System.setProperty(FLAG, Boolean.toString(arm != 0));
    System.setProperty(DEADLINE, Boolean.toString(arm == 2 || arm == 4));
    System.setProperty(RESIDUAL, Boolean.toString(arm == 3 || arm == 4));
  }

  static Result play(Map<Seat,List<Card>> hands, List<Card> kitty, Route route, int arm, Map<View,PlayDecision> common) {
    flags(arm);
    var auction=award(route.initial());
    var r=RoundState.start(ORDER,(BiddingResult) auction.result().orElseThrow(),hands,kitty,auction.history());
    r.takeKitty(ME);
    if(route.signal())r.reviseContract(ME,C20);
    if(!route.end().equals(route.initial()))r.reviseContract(ME,route.end());
    r.discard(ME,route.mud());r.chooseFriend(ME,new CardFriend(route.friend()));
    String[] acts=new String[50]; int[] turns=new int[50]; int idx=0, step=0, frames=0;
    var times=new ArrayList<Long>();
    var guards=new LinkedHashMap<Guard,Integer>(); var reasons=new ArrayList<String>(); int gaps=0;
    while(r.phase()==GamePhase.PLAY) {
      var v=r.currentView();
      if(SettingProof.canDeclare(v)){r.declareSetting(v.self());break;}
      if(v.self().equals(ME)&&v.trick().isEmpty()&&v.context().history().size()==step
          &&step<route.prefix().size()){
        var move=p(route.prefix().get(step++));
        acts[idx]=v.self().index()+":"+move.toString();turns[idx++]=v.trickNumber().value();
        r.play(new PublicPlay(v.self(),move));continue;
      }
      long mark=System.nanoTime();
      PlayDecision d;
      if(common==null) d=PLAY.recommend(v);
      else {
        var base=common.get(v);
        if(base==null){
          flags(0);base=PLAY.recommend(v);common.put(v,base);
        }
        flags(arm);
        d=arm!=0&&OppositionSuitSharing.applies(v)
            ? OppositionSuitSharing.prefer(v,new PlayFacts(v),base) : base;
      }
      if(v.role()==Role.OPPOSITION){
        times.add(System.nanoTime()-mark);
        if(d.reason().contains("guard=")){
          var suit=Suit.valueOf(d.reason().split("guard=",2)[1].split(" ",2)[0]);
          guards.putIfAbsent(new Guard(v.self().index(),suit),v.trickNumber().value());frames++;
          reasons.add(v.trickNumber().value()+":"+v.self().index()+":"+d.action()+":"+d.reason());
        }
      }
      acts[idx]=v.self().index()+":"+d.action().toString();turns[idx++]=v.trickNumber().value();
      r.play(new PublicPlay(v.self(), d.action()));
    }
    int cashes=0, dup=0;
    for(var entry:guards.entrySet()){
      Guard g=entry.getKey();
      if(r.history().stream().anyMatch(t->t.number().value()>entry.getValue()
          && t.winner().index()==g.seat() && t.points()>0
          && Rules.conditionsFor(route.end().trump(),t.number(),t.cards().get(0).action()).leadSuit()==g.suit()
          && t.cards().stream().anyMatch(z->z.seat().equals(t.winner())
            && z.action().card() instanceof StandardCard c && c.suit()==g.suit()
            && !c.equals(Rules.mighty(route.end().trump())))))cashes++;
      if(guards.keySet().stream().anyMatch(o->o.seat()<g.seat()&&o.suit()==g.suit()))dup++;
    }
    // Observable proxy: a scoring ordinary suit lost to government with no recorded O04/O05
    // preservation of that suit earlier. Not a claim that nobody secretly held coverage.
    for(var t:r.history()){
      if(t.number().value()<7||t.points()==0)continue;
      var s=Rules.conditionsFor(route.end().trump(),t.number(),t.cards().get(0).action()).leadSuit();
      if(t.winner().equals(ME)&&guards.entrySet().stream()
          .noneMatch(e->e.getKey().suit()==s&&e.getValue()<t.number().value()))gaps++;
    }
    var result=r.result().orElseThrow();
    int self; double opp;
    try(var ledger=ChipEvaluation.bind(LEDGER,ME)){
      self=ChipEvaluation.projection(result,false,ME).immediate();
      opp=SEATS.stream().filter(s->!s.equals(ME)&&result.friend().filter(s::equals).isEmpty())
        .mapToInt(s->ChipEvaluation.projection(result,false,s).immediate()).average().orElseThrow();
    }
    return new Result(result.teamPoints(),self,opp,result.oppositionPoints(),acts,turns,times,
        guards.size(),cashes,dup,gaps,String.join(" | ",reasons));
  }

  static boolean study(Map<Seat,List<Card>> hands,List<Card> kitty,Route route,String name,int row,
                       String stratum,boolean contactsOnly) {
    var bb=new ArrayList<Result>();
    Map<View,PlayDecision> common=Boolean.getBoolean("o05.replaySharedBaseline")?new HashMap<>():null;
    for(int arm=0;arm<2;arm++) bb.add(play(hands,kitty,route,arm,common));
    Result b=bb.get(0);
    if(contactsOnly){
      int f=first(b,bb.get(1));
      if(f<0||b.turns()[f]<6||b.turns()[f]>9)return false;
    }
    for(int arm=2;arm<5;arm++) bb.add(play(hands,kitty,route,arm,common));
    for(int arm=0;arm<5;arm++) {
      Result x=bb.get(arm);int f=first(b,x);int g=first(bb.get(1),x);
      var times=x.times().stream().map(Object::toString).toList();
      System.out.printf(Locale.ROOT,"O05\t%s\t%d\t%s\t%d\t%d\t%d\t%d\t%.6f\t%d\t%d\t%d\t%d\t%d\t%d\t%s\t%s\t%s%n",
          name,row,stratum,route.end().points(),arm,x.points(),x.declarerChips(),x.oppositionChips(),
          f<0?0:b.turns()[f],g<0?0:bb.get(1).turns()[g],x.saves(),x.cashes(),x.duplicates(),x.coverEmpty(),
          g<0?"-":bb.get(1).actions()[g]+" -> "+x.actions()[g],String.join(",",times),x.moments());
    }
    return true;
  }

  static int first(Result a,Result b){
    for(int i=0;i<50;i++)if(!Objects.equals(a.actions()[i],b.actions()[i]))return i;
    return -1;
  }

  record Layout(Map<Seat,List<Card>> hands,List<Card> kitty,Route route,String stratum) {}

  static Layout independent(int row,long seed){
    var rng=new Random(seed+row*13481L);
    var deck=DeckFactory.create();
    var suit=Suit.values()[row%4]; int length=5+(row/4)%3;
    Rank top=List.of(Rank.ACE,Rank.KING,Rank.QUEEN,Rank.JACK).get((row/12)%4);
    if(suit==Suit.SPADE&&top==Rank.ACE)top=Rank.KING; // Mighty is not an ordinary top.
    String type=List.of("MIGHTY","JOKER","NAMED").get((row/48+row)%3);
    Card friend=type.equals("MIGHTY")?Rules.mighty(Trump.NO_TRUMP):type.equals("JOKER")?Joker.INSTANCE:null;
    var held=new ArrayList<Card>();held.add(new StandardCard(suit,top));
    var low=new ArrayList<>(deck.stream().filter(c->c instanceof StandardCard a&&a.suit()==suit
        &&a.rank().value()<((StandardCard)held.get(0)).rank().value()).toList());
    Collections.shuffle(low,rng);held.addAll(low.subList(0,length-1));
    var sides=new ArrayList<>(deck.stream().filter(c->!(c instanceof StandardCard a)||a.suit()!=suit
        ||c.equals(Rules.mighty(Trump.NO_TRUMP))).filter(c->!held.contains(c)).toList());
    var special=Rules.mighty(Trump.NO_TRUMP);
    for(var candidate:List.<Card>of(special,Joker.INSTANCE)) if(!candidate.equals(friend)
        && held.size()<9 && (row%5!=0 || !held.contains(special))) held.add(candidate);
    Collections.shuffle(sides,rng);
    // Deliberately vary the number of side covers and water cards.
    if(row%4!=0)for(var c:sides) if(held.size()<10&&c instanceof StandardCard a
        && a.rank()==Rank.ACE&&!held.contains(c)&&!c.equals(friend))held.add(c);
    for(var c:sides) if(held.size()<10&&!held.contains(c)&&!c.equals(friend))held.add(c);
    if(friend==null){
      var ranked=new ArrayList<>(deck.stream().filter(c->c instanceof StandardCard a
          && a.rank()==Rank.ACE&&!c.equals(special)&&!held.contains(c)).toList());
      if(ranked.isEmpty())ranked.addAll(deck.stream().filter(c->c instanceof StandardCard a
          &&a.rank()==Rank.KING&&!held.contains(c)).toList());
      Collections.shuffle(ranked,rng);friend=ranked.get(0);
    }
    var rest=new ArrayList<>(deck);rest.removeAll(held);rest.remove(friend);Collections.shuffle(rest,rng);
    var mud=List.copyOf(rest.subList(0,3));rest.subList(0,3).clear();
    rest.add(friend);Collections.shuffle(rest,rng);
    var own13=new ArrayList<>(held);own13.addAll(mud);Collections.shuffle(own13,rng);
    var hands=new LinkedHashMap<Seat,List<Card>>();hands.put(ME,List.copyOf(own13.subList(0,10)));
    for(int i=1;i<5;i++)hands.put(SEATS.get(i),List.copyOf(rest.subList((i-1)*10,i*10)));
    var kitty=List.copyOf(own13.subList(10,13));var finals=new Bid(20,Trump.NO_TRUMP);
    var pre=new Bid(20,Trump.valueOf(suit.name()));
    return new Layout(hands,kitty,new Route(pre,finals,mud,friend,List.of(),false),
        length+"-"+held.get(0)+"-"+type);
  }

  public static void main(String[] args){
    var mode=args[0];int n=Integer.parseInt(args[1]);int skip=args.length>2?Integer.parseInt(args[2]):0;
    if(mode.equals("fresh")||mode.equals("contacts")){
      int found=0, row=skip;long seed=mode.equals("fresh")?62339451L:83165571L;
      for(;row<skip+(mode.equals("fresh")?n:n*8)&&found<n;row++){
        var l=independent(row,seed);
        if(study(l.hands(),l.kitty(),l.route(),mode,row,l.stratum(),mode.equals("contacts")))found++;
      }
      System.out.println("DENOMINATOR "+mode+" accepted="+found+" examined="+(row-skip));return;
    }
    var d=new ArrayList<>(DeckFactory.create());Collections.shuffle(d,new Random(17501482));
    var own=List.copyOf(d.subList(0,10));var kitty=List.copyOf(d.subList(50,53));
    var unseen=new ArrayList<>(DeckFactory.create());unseen.removeAll(own);unseen.removeAll(kitty);
    var base=new LinkedHashMap<Seat,List<Card>>();base.put(ME,own);
    var rng=new Random(40160531);
    for(int row=0;row<n+skip;row++){
      do {
        Collections.shuffle(unseen,rng);
        for(int seat=1;seat<5;seat++)base.put(SEATS.get(seat),List.copyOf(unseen.subList((seat-1)*10,seat*10)));
      }while(!cases.stream().allMatch(cs->new FirstBidPolicy(BiddingHand.from(morph(base,cs).get(RIVAL))).genuine(THREAT)));
      if(row<skip)continue;
      for(var cs:List.of("1","2","3","4","5")){
        var hands=morph(base,cs);
        var low=hands.get(ME).contains(card("C4"))?"C4":"C8";
        for(var end:List.of(AWARD,N20)){
          study(hands,kitty,new Route(AWARD,end,MUD,card("CA"),List.of("DA",low),end.equals(N20)),
              "D05",row,cs+"-CA",false);
        }
        if(cs.equals("2")){
          var mud=List.<Card>of(card("D8"),card("HK"),card("SJ"));
          study(hands,kitty,new Route(AWARD,N20,mud,card("HA"),List.of("H4"),true),
              "D05",row,cs+"-HA-4",false);
        }
      }
    }
  }
}
