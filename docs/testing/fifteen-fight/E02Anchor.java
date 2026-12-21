package mighty.ai.bidding;

import java.nio.file.*;
import java.util.*;
import java.util.function.Supplier;
import java.util.logging.*;
import java.util.regex.Pattern;
import mighty.data.CardParser;
import mighty.ai.play.RulePlayPolicy;
import mighty.game.*;
import mighty.game.bidding.*;
import mighty.game.deal.DeckFactory;
import mighty.game.friend.*;
import mighty.game.observation.DeclarerInfo;
import mighty.game.round.*;
import mighty.game.setting.SettingProof;
import mighty.game.trick.PublicPlay;
import mighty.model.*;

/** Live E02 preparation from public 16NT, followed by fixed-plan distribution replays. */
public final class E02Anchor extends D05 {
  static final String FLAG="mighty.experimental.jointContractPlanning";
  static final RulePlayPolicy RULE=new RulePlayPolicy();
  static final Logger AUDIT=Logger.getLogger("mighty.ai.contract");
  static final Path DATA=Path.of("docs/testing/fifteen-fight/d06-data");

  record Deal(Map<Seat,List<Card>> hands,List<Card> kitty) {}
  record Plan(List<Bid> beforeDiscard,List<Bid> afterDiscard, List<Card> buried,FriendSelection friend,
      Optional<StandardCard> opening,Optional<StandardCard> second,Optional<Suit> toss,
      Bid finalBid,long nanos) {
    List<Object> key(){return List.of(beforeDiscard,afterDiscard,buried,friend,opening,second,toss,finalBid);}
  }
  record Outcome(int points,boolean succeeded,int chips,int nominal,int first,int second,
      String trace,boolean gameEnds,boolean backrun,long nanos) {}

  static RoundState start(Deal i) {
    var a=auction();
    var r=RoundState.start(ORDER,(BiddingResult)a.result().orElseThrow(),i.hands(),i.kitty(),a.history());
    r.takeKitty(ME);
    if(!r.contractHistory().equals(List.of(AWARD)))
      throw new IllegalStateException("Anchor already committed: "+r.contractHistory());
    return r;
  }

  static Plan prepare(Deal i,boolean on) {
    System.setProperty(FLAG,Boolean.toString(on));
    try(var ledger=ChipEvaluation.bind(LEDGER,ME)){
      var r=start(i);
      long began=System.nanoTime();
      LIVE.advance(r);
      int before=r.contractHistory().size();
      LIVE.advance(r);
      var h=r.contractHistory();
      var info=(DeclarerInfo)r.currentView().privateInfo();
      return new Plan(List.copyOf(h.subList(1,before)),List.copyOf(h.subList(before,h.size())),
          info.discardedCards(),r.friendSelection().orElseThrow(),info.openingLead(),info.secondLead(),
          info.lateTossMain(),r.contract(),System.nanoTime()-began);
    }
  }

  static Outcome replay(Deal i,Plan p,boolean cheap) {
    // Experiment changes preparation only. Do not let it recurse into play estimates.
    System.clearProperty(FLAG);
    try(var ledger=ChipEvaluation.bind(LEDGER,ME);var draw=ChipEvaluation.withDraw(i.hands(),i.kitty())){
      var r=start(i);
      for(var b:p.beforeDiscard())r.reviseContract(ME,b);
      r.discard(ME,p.buried());
      for(var b:p.afterDiscard())r.reviseContract(ME,b);
      r.chooseFriend(ME,p.friend());
      p.opening().ifPresent(o->r.planOpeningLeads(ME,o,p.second(),p.toss()));
      if(!r.contract().equals(p.finalBid()))throw new AssertionError("Replay final contract differs");
      long began=System.nanoTime();
      while(r.phase()==GamePhase.PLAY){
        var v=r.currentView();
        if(!cheap)LIVE.advance(r);
        else if(SettingProof.canDeclare(v))r.declareSetting(v.self());
        else r.play(new PublicPlay(v.self(),RULE.chooseForContractTrial(v)));
      }
      var end=r.result().orElseThrow();
      var pay=ChipEvaluation.projection(end,p.friend()==SpecialFriend.NONE,ME);
      long elapsed=System.nanoTime()-began;
      var tr=r.history().stream().map(t->t.number().value()+":"+t.cards().stream()
          .map(z->z.seat().index()+"/"+z.action().card().toCode()).toList()+"="+t.winner().index()).toList();
      int first=r.history().isEmpty()?-1:r.history().get(0).winner().index();
      int second=r.history().size()<2?-1:r.history().get(1).winner().index();
      return new Outcome(end.teamPoints(),end.succeeded(),pay.immediate(),pay.nominal(),first,second,
          String.join(";",tr),pay.gameEnds().orElse(false),end.teamPoints()<=end.contract().points()-10,elapsed);
    }
  }

  static Map<Integer,Deal> source(String file,int expected) {
    try{
      var rows=new TreeMap<Integer,Deal>();
      var p=Pattern.compile("Seat\\[index=(\\d+)\\]=\\[([^]]+)\\]");
      for(var line:Files.readAllLines(DATA.resolve(file))){
        var c=line.split("\\t",-1);if(c[0].equals("cohort"))continue;
        int row=Integer.parseInt(c[1]);
        if(c.length!=32)throw new IllegalArgumentException("cols="+c.length);
        var hands=new LinkedHashMap<Seat,List<Card>>();
        var m=p.matcher(c[30]);
        while(m.find())hands.put(SEATS.get(Integer.parseInt(m.group(1))),CardParser.parseList(m.group(2).replace(","," ")));
        if(hands.size()!=5)throw new IllegalArgumentException("row "+row);
        var kitty=CardParser.parseList(c[31].replaceAll("[\\[\\],]"," "));
        var prev=rows.putIfAbsent(row,new Deal(hands,kitty));
        if(prev!=null&&(!prev.hands().equals(hands)||!prev.kitty().equals(kitty)))
          throw new IllegalStateException("unpaired row "+row);
      }
      if(rows.size()!=expected)throw new IllegalStateException("source incomplete: "+file);
      return rows;
    }catch(java.io.IOException e){throw new java.io.UncheckedIOException(e);}
  }

  private static String key(Deal i){
    return SEATS.stream().map(s->i.hands().get(s).stream().map(Card::toCode).sorted().toList()).toList().toString();
  }

  static Map<Integer,Deal> independent(Deal anchor,int count,Set<String> used){
    var unseen=new ArrayList<>(DeckFactory.create());
    unseen.removeAll(anchor.hands().get(ME));unseen.removeAll(anchor.kitty());
    var rng=new Random(80855997010L);
    Map<Integer,Deal> result=new TreeMap<>();
    while(result.size()<count){
      Collections.shuffle(unseen,rng);
      var hands=new LinkedHashMap<Seat,List<Card>>();
      hands.put(ME,anchor.hands().get(ME));
      for(int j=1;j<5;j++)hands.put(SEATS.get(j),List.copyOf(unseen.subList((j-1)*10,j*10)));
      if(!new FirstBidPolicy(BiddingHand.from(hands.get(RIVAL))).genuine(THREAT))continue;
      var deal=new Deal(hands,anchor.kitty());
      if(!used.add(key(deal)))continue;
      result.put(result.size(),deal);
    }
    return result;
  }

  static void emit(String group,int row,boolean on,Plan p,Outcome o,Deal d) {
    System.out.println(String.join("\t",group,""+row,""+on,p.finalBid().toString(),
        p.beforeDiscard().toString(),p.afterDiscard().toString(),p.buried().toString(),p.friend().toString(),
        p.opening().map(Card::toCode).orElse("-"),p.second().map(Card::toCode).orElse("-"),p.toss().toString(),
        ""+p.nanos(),""+o.nanos(),""+o.points(),""+o.succeeded(),""+o.chips(),""+o.nominal(),
        ""+o.first(),""+o.second(),""+o.backrun(),""+o.gameEnds(),o.trace(),d.hands().toString(),d.kitty().toString()));
  }

  static void enableTrace(){
    AUDIT.setLevel(Level.FINE); AUDIT.setUseParentHandlers(false);
    var h=new ConsoleHandler();h.setLevel(Level.FINE);AUDIT.addHandler(h);
  }

  public static void main(String[] args) {
    String group=args[0];int offset=Integer.parseInt(args[1]),n=Integer.parseInt(args[2]);
    boolean cheap=args.length>3&&Boolean.parseBoolean(args[3]);
    boolean prepOnly=args.length>4&&Boolean.parseBoolean(args[4]);
    if(Boolean.getBoolean("mighty.study.e02.trace"))enableTrace();
    var existing=source("cond-off.tsv",32);
    var e01=source("fresh-off.tsv",128);
    var anchor=e01.get(0);
    String mode=args.length>5?args[5]:"both";
    Plan off=null,on=null;
    if(mode.equals("off"))off=prepare(anchor,false);
    else if(mode.equals("on"))on=prepare(anchor,true);
    else if(Boolean.getBoolean("mighty.study.e02.onFirst")){
      on=prepare(anchor,true);off=prepare(anchor,false);
    }else{off=prepare(anchor,false);on=prepare(anchor,true);}
    if(off!=null)System.err.println("E02PREP\tfalse\t"+off);
    if(on!=null)System.err.println("E02PREP\ttrue\t"+on);
    if(prepOnly)return;
    Map<Integer,Deal> deals=switch(group){
      case "cond32"->existing;
      case "e01-128"->e01;
      case "fresh"->{
        var used=new HashSet<String>();existing.values().forEach(d->used.add(key(d)));e01.values().forEach(d->used.add(key(d)));
        yield independent(anchor,offset+n,used);
      }
      default->throw new IllegalArgumentException(group);
    };
    System.out.println("cohort\tboard\ton\tfinal_bid\tbefore_discard\tafter_discard\tburied\tfriend\topening\tplanned_second"
        +"\ttoss\tprep_ns\tplay_ns\tpoints\tmade\tactual\tnominal\tfirst_winner\tsecond_winner\tbackrun\tgameEnds\ttrace\thands\tkitty");
    for(int j=offset;j<offset+n;j++){
      var d=Objects.requireNonNull(deals.get(j));
      Outcome a=off==null?null:replay(d,off,cheap);
      if(off!=null)emit(group,j,false,off,a,d);
      if(on!=null){
        Outcome b=off!=null&&off.key().equals(on.key())?a:replay(d,on,cheap);
        emit(group,j,true,on,b,d);
      }
    }
  }
}
