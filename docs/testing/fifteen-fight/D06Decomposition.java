package mighty.ai.bidding;

import java.util.*;
import mighty.data.CardParser;
import mighty.game.*;
import mighty.game.action.*;
import mighty.game.bidding.*;
import mighty.game.deal.*;
import mighty.game.friend.*;
import mighty.game.round.*;
import mighty.game.trick.PublicPlay;
import mighty.model.*;

/** D06 diagnostic A–F only. Hidden deals are shared between arms; policies get normal views. */
public final class D06Decomposition extends O04Replay {
  record Arm(String id, String named, String keep, List<String> prefix) {}
  static final List<Arm> ARMS=List.of(
      new Arm("A","HA","HK",List.of("DA","HK")),
      new Arm("B","HA","HK",List.of("HK")),
      new Arm("C","HA","H4",List.of("DA","H4")),
      new Arm("D","HA","H4",List.of("H4")),
      new Arm("E","CA","HK",List.of("DA","C4")),
      new Arm("F","CA","H4",List.of()));

  static int trickOf(RoundState round,String code){
    for(var t:round.history())
      if(t.cards().stream().anyMatch(p->p.action().card().toCode().equals(code)))return t.number().value();
    return 0;
  }

  static void evaluate(Map<Seat,List<Card>> hands,List<Card> kitty,String cohort,int row,
                       Arm arm,boolean o04) {
    System.setProperty(FLAG,Boolean.toString(o04));
    System.clearProperty("mighty.experimental.friendEntryPlanning");
    var a=auction();
    var round=RoundState.start(ORDER,(BiddingResult)a.result().orElseThrow(),hands,kitty,a.history());
    try(var ledger=ChipEvaluation.bind(LEDGER,ME); var draw=ChipEvaluation.withDraw(hands,kitty)){
      round.takeKitty(ME); round.reviseContract(ME,C20); round.reviseContract(ME,N20);
      var mud=CardParser.parseList(arm.keep().equals("HK")?"D8 H4 SJ":"D8 HK SJ");
      round.discard(ME,mud);
      round.chooseFriend(ME,new CardFriend(card(arm.named())));
      int printed=0;
      long begin=System.nanoTime();
      while(round.phase()==GamePhase.PLAY){
        var v=round.currentView();
        if(v.self().equals(ME)&&v.trick().isEmpty()&&round.history().size()==printed
            &&printed<arm.prefix().size()){
          round.play(new PublicPlay(ME,p(arm.prefix().get(printed++))));
        }else LIVE.advance(round);
      }
      long nanos=System.nanoTime()-begin;
      var result=round.result().orElseThrow();
      var pay=ChipEvaluation.projection(result,false,ME);
      var friend=SEATS.get(holder(hands,arm.named()));
      int calls=0,callWin=0,firstWin=0,extraWins=0,returnClub=0,recovery=0,recoverAny=0;
      int clubsWon=0,sideLost=0,mightyOffClub=0,jokerOffClub=0;
      int aInFirstTwo=0,kInFirstTwo=0,clubsSeen=0;
      var trace=new ArrayList<String>();
      var history=round.history();
      for(int i=0;i<history.size();i++){
        var t=history.get(i);
        var lead=t.cards().get(0);
        boolean leadSuitOfNamed=lead.action().card() instanceof StandardCard sc
            &&sc.suit()==card(arm.named()).suit()&&!(lead.action().card().equals(card("SA")));
        boolean winnerFriend=t.winner().equals(friend);
        if(winnerFriend){if(firstWin==0)firstWin=i+1;else extraWins++;}
        if(calls==0&&lead.seat().equals(ME)&&leadSuitOfNamed){
          calls=i+1;
          if(winnerFriend&&t.cards().stream().anyMatch(z->z.seat().equals(friend)
              &&z.action().card().toCode().equals(arm.named())))callWin=1;
        }
        boolean club=isClub(t);
        if(firstWin!=0&&i==firstWin){
          if(lead.seat().equals(friend)&&club)returnClub=1;
          if(returnClub==1&&t.winner().equals(ME))recovery=1;
        }
        if(firstWin!=0&&i>=firstWin&&t.winner().equals(ME))recoverAny=1;
        if(club&&t.winner().equals(ME))clubsWon++;
        if(!club&&!t.winner().equals(ME)&&!winnerFriend)
          sideLost+=t.cards().stream().mapToInt(z->z.action().card().points()).sum();
        if(club&&clubsSeen<2){
          clubsSeen++;
          if(t.cards().stream().anyMatch(z->z.action().card().equals(card("CA"))))aInFirstTwo=1;
          if(t.cards().stream().anyMatch(z->z.action().card().equals(card("CK"))))kInFirstTwo=1;
        }
        if(!club){
          if(t.cards().stream().anyMatch(z->z.seat().equals(ME)&&z.action().card().equals(card("SA"))))mightyOffClub=1;
          if(t.cards().stream().anyMatch(z->z.seat().equals(ME)&&z.action().card()==Joker.INSTANCE))jokerOffClub=1;
        }
        trace.add(t.number().value()+":"+t.cards().stream().map(c->c.seat().index()+"/"+
            c.action().card().toCode()+(c.action() instanceof JokerLead j?":"+j.declaredSuit():"")).toList()+"="+t.winner().index());
      }
      int shortfall=20-result.teamPoints();
      String first=history.get(0).cards().get(0).action().card().toCode();
      System.out.println(String.join("\t",cohort,""+row,arm.id(),""+o04,arm.named(),arm.keep(),
          ""+printed,first,""+calls,""+callWin,""+firstWin,""+extraWins,""+returnClub,""+recovery,
          ""+recoverAny,""+clubsWon,""+sideLost,""+mightyOffClub,""+jokerOffClub,
          ""+aInFirstTwo,""+kInFirstTwo,""+result.succeeded(),""+result.teamPoints(),
          ""+pay.immediate(),""+pay.nominal(),""+(shortfall>=10),""+nanos,
          ""+friend.index(),""+round.settingCollectedCards(),String.join(";",trace),hands.toString(),kitty.toString()));
    }
  }

  public static void main(String[] args){
    String cohort=args[0]; int n=Integer.parseInt(args[1]); int skip=args.length>2?Integer.parseInt(args[2]):0;
    boolean o04=args.length>3&&Boolean.parseBoolean(args[3]);
    var d=new ArrayList<>(DeckFactory.create());Collections.shuffle(d,new Random(17501482));
    var own=List.copyOf(d.subList(0,10));var kitty=List.copyOf(d.subList(50,53));
    var unseen=new ArrayList<>(DeckFactory.create());unseen.removeAll(own);unseen.removeAll(kitty);
    var rng=new Random(cohort.equals("cond")?40160531L:5827086647L);
    Set<String> past=new HashSet<>();
    if(!cohort.equals("cond")){
      var old=new Random(40160531L);
      var oldDeck=new ArrayList<>(unseen);
      for(int i=0;i<32;i++)past.add(key(draw(own,oldDeck,old)));
    }
    System.out.println("cohort\tboard\tarm\tO04\tnamed\tkept\tforced_count\tactual_first\tcall_trick\tcall_won"+
      "\tfriend_first\textra_friend_wins\tfirst_return_club\timmediate_recovery\tany_recovery"+
      "\tdeclarer_club_tricks\tside_points_lost\tmighty_off_club\tjoker_off_club\tCA_first_two\tCK_first_two"+
      "\tmade\tteam_pts\tactual_chips\tnominal_chips\tbackrun\tnanos\tfriend\tsetting_cards"+
      "\ttrace\thands\tkitty");
    for(int i=0;i<n+skip;i++){
      Map<Seat,List<Card>> base;
      do {base=draw(own,unseen,rng);} while(!cohort.equals("cond")&&!past.add(key(base)));
      if(i<skip)continue;
      var hands=morph(base,"2");
      for(var arm:ARMS)evaluate(hands,kitty,cohort,i,arm,o04);
    }
    System.clearProperty(FLAG);
  }

  private static Map<Seat,List<Card>> draw(List<Card> own,List<Card> unseen,Random rng){
    var base=new LinkedHashMap<Seat,List<Card>>();base.put(ME,own);
    do {
      Collections.shuffle(unseen,rng);
      for(int j=1;j<5;j++)base.put(SEATS.get(j),List.copyOf(unseen.subList((j-1)*10,j*10)));
    } while(!cases.stream().allMatch(cs->new FirstBidPolicy(BiddingHand.from(morph(base,cs).get(RIVAL))).genuine(THREAT)));
    return base;
  }

  private static String key(Map<Seat,List<Card>> hands){
    var sorted=new ArrayList<String>();
    for(var s:SEATS)sorted.add(hands.get(s).stream().map(Card::toCode).sorted().toList().toString());
    return sorted.toString();
  }
}
