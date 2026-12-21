package mighty.ai.bidding;

import java.nio.file.*;
import java.util.*;
import java.util.regex.Pattern;
import mighty.ai.play.RulePlayPolicy;
import mighty.data.CardParser;
import mighty.game.*;
import mighty.game.bidding.*;
import mighty.game.friend.*;
import mighty.game.round.*;
import mighty.game.rule.*;
import mighty.game.setting.SettingProof;
import mighty.game.trick.PublicPlay;
import mighty.model.*;

/** E01: replay the same D06 holdout rows, with the public phase history of each plan. */
public final class E01External extends D05 {
  static final RulePlayPolicy POLICY=new RulePlayPolicy();
  static final List<Card> AUTO_MUD=CardParser.parseList("H4 HK SJ");
  static final List<Card> LOW_MUD=CardParser.parseList("D8 HK SJ");
  static final List<Bid> SIGNAL=List.of(C20,N20);
  record Arm(String id,List<Bid> beforeDiscard,List<Bid> beforeFriend,
             List<Card> buried,FriendSelection friend,List<String> forced,String planned) {}
  record Outcome(int points,int actual,int nominal,boolean success,long nanos,
                 String history,String first,String second,String trace) {}
  record Saved(Map<Seat,List<Card>> hands,List<Card> kitty, Map<String,List<String>> references) {}
  static final List<Arm> ARMS=List.of(
      new Arm("auto-20NT-first",SIGNAL,List.of(),AUTO_MUD,SpecialFriend.FIRST_TRICK,List.of(),"C4"),
      new Arm("auto-20C-DK",SIGNAL,List.of(C20),AUTO_MUD,new CardFriend(card("DK")),List.of(),"D8"),
      new Arm("20NT-HA-H4",SIGNAL,List.of(),LOW_MUD,new CardFriend(card("HA")),List.of("H4"),""),
      new Arm("20NT-HA-DA-H4",SIGNAL,List.of(),LOW_MUD,new CardFriend(card("HA")),List.of("DA","H4"),""),
      new Arm("20NT-CA",SIGNAL,List.of(),MUD,new CardFriend(card("CA")),List.of("DA","C4"),""),
      new Arm("16NT-CA",List.of(),List.of(),MUD,new CardFriend(card("CA")),List.of("DA","C4"),""),
      new Arm("16NT-HA",List.of(),List.of(),MUD,new CardFriend(card("HA")),List.of("DA","HK"),""),
      new Arm("18C-CA",List.of(C18),List.of(),MUD,new CardFriend(card("CA")),List.of(),""));

  static Outcome replay(Map<Seat,List<Card>> hands,List<Card> kitty,Arm arm,boolean cheap){
    var s=auction();
    var r=RoundState.start(ORDER,(BiddingResult)s.result().orElseThrow(),hands,kitty,s.history());
    try(var ledger=ChipEvaluation.bind(LEDGER,ME);var draw=ChipEvaluation.withDraw(hands,kitty)){
      r.takeKitty(ME);
      for(var b:arm.beforeDiscard())r.reviseContract(ME,b);
      r.discard(ME,arm.buried());
      for(var b:arm.beforeFriend())r.reviseContract(ME,b);
      r.chooseFriend(ME,arm.friend());
      if(!arm.planned().isEmpty())r.planOpeningLeads(ME,card(arm.planned()),Optional.empty(),Optional.empty());
      var history=r.contractHistory().stream().map(b->b.points()+":"+b.trump()).toList().toString();
      int forced=0;long start=System.nanoTime();
      while(r.phase()==GamePhase.PLAY){
        var v=r.currentView();
        if(v.self().equals(ME)&&v.trick().isEmpty()&&v.context().history().size()==forced&&forced<arm.forced().size()){
          r.play(new PublicPlay(ME,p(arm.forced().get(forced++))));
        } else if(!cheap)LIVE.advance(r);
        else if(SettingProof.canDeclare(v))r.declareSetting(v.self());
        else r.play(new PublicPlay(v.self(),POLICY.chooseForContractTrial(v)));
      }
      var pay=ChipEvaluation.projection(r.result().orElseThrow(),arm.friend()==SpecialFriend.NONE,ME);
      var sequence=r.history().stream().map(t->t.number().value()+":"+t.cards().stream()
          .map(p->p.seat().index()+"/"+p.action().card().toCode()
              +(p.action() instanceof mighty.game.action.JokerLead j?":"+j.declaredSuit():"")).toList()+"="+t.winner().index()).toList();
      var end=r.result().orElseThrow();
      return new Outcome(end.teamPoints(),pay.immediate(),pay.nominal(),end.succeeded(),System.nanoTime()-start,
          history,r.history().get(0).cards().get(0).action().card().toCode(),
          r.history().size()<2?"-":r.history().get(1).cards().get(0).action().card().toCode(),
          String.join(";",sequence));
    }
  }

  static Map<Integer,Saved> source(Path path) throws java.io.IOException {
    var rows=new TreeMap<Integer,Saved>();
    var p=Pattern.compile("Seat\\[index=(\\d+)\\]=\\[([^]]+)\\]");
    for(var line:Files.readAllLines(path)){
      var c=line.split("\\t",-1);if(!c[0].equals("fresh"))continue;
      int row=Integer.parseInt(c[1]);
      if(c.length!=32)throw new IllegalArgumentException("cols="+c.length);
      var hands=new LinkedHashMap<Seat,List<Card>>();
      var m=p.matcher(c[30]);
      while(m.find())hands.put(SEATS.get(Integer.parseInt(m.group(1))), CardParser.parseList(m.group(2).replace(","," ")));
      if(hands.size()!=5)throw new IllegalArgumentException("row "+row);
      var kitty=CardParser.parseList(c[31].replaceAll("[\\[\\],]"," "));
      var prev=rows.get(row);
      if(prev==null) {prev=new Saved(hands,kitty,new HashMap<>());rows.put(row,prev);}
      else if(!prev.hands().equals(hands)||!prev.kitty().equals(kitty))throw new IllegalStateException("unpaired row "+row);
      if(prev.references().put(c[2],List.of(c[21],c[22],c[23],c[24],c[7],c[26],c[29]))!=null)throw new IllegalStateException("duplicate");
    }
    if(rows.size()!=128||rows.values().stream().anyMatch(x->x.references().size()!=6))throw new IllegalStateException("source incomplete");
    return rows;
  }

  public static void main(String[] args) {
    System.clearProperty("mighty.experimental.friendEntryPlanning");
    System.clearProperty("mighty.experimental.oppositionSuitSharing");
    System.clearProperty("mighty.experimental.trialJokerRecovery");
    Map<Integer,Saved> source;
    try { source=source(Path.of(args[0])); } catch(java.io.IOException e){throw new java.io.UncheckedIOException(e);}
    int offset=Integer.parseInt(args[1]), limit=Integer.parseInt(args[2]);
    boolean cheap=args.length>3&&Boolean.parseBoolean(args[3]);
    boolean reuse=args.length>4&&Boolean.parseBoolean(args[4]);
    System.out.println("board\tarm\tcheap\tcontract_path\tfriend\tburied\tfirst\tsecond\tpoints\tmade\tactual\tnominal\tnanos\tD06_match\ttrace");
    for(int board=offset;board<offset+limit;board++){
      var i=Objects.requireNonNull(source.get(board));
      for(var arm:ARMS){
        String reference=switch(arm.id()){case "20NT-HA-H4"->"D";case "20NT-HA-DA-H4"->"C";case "20NT-CA"->"E";default->"";};
        String match="-";
        List<String> archived=i.references().get(reference);
        Outcome o;
        if(reuse&&!cheap&&archived!=null&&board%16!=0){
          var matchSecond=Pattern.compile("(?:^|;)2:\\[\\d+/([^,\\] :]+)").matcher(archived.get(6));
          o=new Outcome(Integer.parseInt(archived.get(1)),Integer.parseInt(archived.get(2)),
             Integer.parseInt(archived.get(3)),Boolean.parseBoolean(archived.get(0)),
             Long.parseLong(archived.get(5)),"[16:NO_TRUMP, 20:CLUB, 20:NO_TRUMP]",archived.get(4),
             matchSecond.find()?matchSecond.group(1):"-",archived.get(6));
          match="archive";
        } else {
          o=replay(i.hands(),i.kitty(),arm,cheap);
          if(archived!=null&&!cheap){
            List<String> got=List.of(""+o.success(),""+o.points(),""+o.actual(),""+o.nominal());
            match=""+got.equals(archived.subList(0,4));
            if(!match.equals("true")) throw new IllegalStateException("archived route diverged: "+board+" "+arm.id());
          }
        }
        System.out.println(String.join("\t",""+board,arm.id(),""+cheap,o.history(),arm.friend().toString(),
            arm.buried().toString(),o.first(),o.second(),""+o.points(),""+o.success(),""+o.actual(),
            ""+o.nominal(),""+o.nanos(),match,o.trace()));
      }
    }
  }
}
