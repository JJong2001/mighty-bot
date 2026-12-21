package mighty.ai.bidding;

import java.util.*;
import java.util.stream.*;
import mighty.data.CardParser;
import mighty.game.*;
import mighty.game.deal.DeckFactory;
import mighty.game.friend.CardFriend;
import mighty.game.round.*;
import mighty.game.trick.*;
import mighty.model.*;

/** E04A: paired 16NT burial-only price, identical public entry plan/opponents. */
public final class E04ABurial extends D05 {
  static final long SEED=175014820404L;
  static final Card CA=card("CA"), HK=card("HK"), HA=card("HA");
  static final List<String> BURY=List.of("H4 HK SJ","D8 H4 SJ");
  static String key(E02Anchor.Deal d){
    return SEATS.stream().map(s->d.hands().get(s).stream().map(Card::toCode).sorted().toList()).toList().toString();
  }
  static SortedMap<Integer,E02Anchor.Deal> fresh(E02Anchor.Deal anchor,int n,Set<String> used) {
    var unseen=new ArrayList<>(DeckFactory.create());
    unseen.removeAll(anchor.hands().get(ME)); unseen.removeAll(anchor.kitty());
    var rng=new Random(SEED);
    var rows=new TreeMap<Integer,E02Anchor.Deal>();
    int examined=0;
    while(rows.size()<n){
      examined++; Collections.shuffle(unseen,rng);
      var hands=new LinkedHashMap<Seat,List<Card>>();
      hands.put(ME,anchor.hands().get(ME));
      for(int i=1;i<5;i++)hands.put(SEATS.get(i),List.copyOf(unseen.subList(10*(i-1),10*i)));
      if(!new FirstBidPolicy(BiddingHand.from(hands.get(RIVAL))).genuine(THREAT))continue;
      var d=new E02Anchor.Deal(hands,anchor.kitty());
      if(used.add(key(d))) rows.put(rows.size(),d);
    }
    System.err.printf("fresh seed=%d sampled=%d accepted=%d source=16D-genuine%n",SEED,examined,n);
    return rows;
  }
  static String codes(PublicPlay p) {
    return p.seat().index()+"/"+p.action().card().toCode()
        +(p.action() instanceof mighty.game.action.JokerLead j?":"+j.declaredSuit():"");
  }
  static void replay(String bank,int row,E02Anchor.Deal d,int arm) {
    var r=E02Anchor.start(d);
    var mud=CardParser.parseList(BURY.get(arm));
    r.discard(ME,mud);r.chooseFriend(ME,new CardFriend(CA));
    // Mirror E01's fixed legal probes. The second lead is conditional on preserving first lead.
    int forced=0;long begin=System.nanoTime();
    try(var bound=ChipEvaluation.bind(LEDGER,ME);var draw=ChipEvaluation.withDraw(d.hands(),d.kitty())){
      while(r.phase()==GamePhase.PLAY){
        var v=r.currentView();
        if(v.self().equals(ME)&&v.trick().isEmpty()&&v.context().history().size()==forced&&forced<2)
          r.play(new PublicPlay(ME,p(forced++==0?"DA":"C4")));
        else LIVE.advance(r);
      }
      var end=r.result().orElseThrow();
      var pay=ChipEvaluation.projection(end,false,ME);
      var history=r.history();
      var friend=end.friend().orElseThrow();
      int named=history.stream().filter(t->t.cards().stream().anyMatch(x->x.action().card().equals(CA)))
          .mapToInt(t->t.number().value()).findFirst().orElse(-1);
      var entry=named<0 ? null:history.get(named-1);
      int enter=entry!=null&&entry.winner().equals(friend)?named:-1;
      var recover=enter<0?null:history.stream().filter(t->t.number().value()>enter&&t.winner().equals(ME))
          .findFirst().orElse(null);
      var recCard=recover==null?"-":recover.cards().stream().filter(x->x.seat().equals(ME))
          .findFirst().orElseThrow().action().card().toCode();
      var hk=history.stream().filter(t->t.cards().stream().anyMatch(x->x.seat().equals(ME)&&x.action().card().equals(HK)))
          .findFirst().orElse(null);
      var trace=history.stream().map(t->t.number().value()+":"+t.cards().stream().map(E04ABurial::codes).toList()
          +"="+t.winner().index()).collect(Collectors.joining(";"));
      var values=List.of(bank,row,arm==0?"bury-HK":"keep-HK",mud,end.teamPoints(),end.succeeded(),pay.immediate(),
          pay.nominal(),end.teamPoints()<=end.contract().points()-10,forced,friend.index(),named,enter,
          enter<0?"-":entry.cards().get(0).action().card().toCode(),
          recover==null?-1:recover.number().value(),recCard,
          recover!=null&&recover.cards().get(0).seat().equals(friend),
          history.stream().filter(t->t.winner().equals(friend)).count(),
          hk==null?-1:hk.number().value(),hk!=null&&hk.winner().equals(ME),
          holder(d.hands(),"HA"),history.stream().filter(t->t.cards().stream().anyMatch(x->x.action().card().equals(HA)))
              .mapToInt(t->t.number().value()).findFirst().orElse(-1),System.nanoTime()-begin,
          trace,d.hands(),d.kitty());
      System.out.println(values.stream().map(Object::toString).collect(Collectors.joining("\t")));
    }
  }
  public static void main(String[] args){
    var old=E02Anchor.source("cond-off.tsv",32);
    var fixed=E02Anchor.source("fresh-off.tsv",128);
    var anchor=fixed.get(0);
    var used=new HashSet<String>(); old.values().forEach(d->used.add(key(d))); fixed.values().forEach(d->used.add(key(d)));
    E02Anchor.independent(anchor,64,used); // Exclude E02's prior independent redraw too.
    String which=args.length==0?"both":args[0]; int n=args.length<2?64:Integer.parseInt(args[1]);
    System.out.println("bank\tboard\tarm\tburied\tpoints\tmade\tactual\tnominal\tbackrun\tforced\tfriend"
        +"\tnamed_ca_trick\tentry_win_trick\tentry_lead\trecover_trick\trecover_card\tdirect_friend_return"
        +"\tfriend_tricks\thk_trick\thk_won\tha_owner\tha_trick\tnanos\ttrace\thands\tkitty");
    if(!which.equals("fresh"))fixed.forEach((id,d)->{replay("fixed128",id,d,0);replay("fixed128",id,d,1);});
    if(!which.equals("fixed"))fresh(anchor,n,used).forEach((id,d)->{replay("fresh"+n,id,d,0);replay("fresh"+n,id,d,1);});
  }
}
