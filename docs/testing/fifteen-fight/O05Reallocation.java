package mighty.ai.bidding;

import java.util.*;
import mighty.ai.play.PlayFacts;
import mighty.ai.play.RulePlayPolicy;
import mighty.application.round.RoundService;
import mighty.game.*;
import mighty.game.action.*;
import mighty.game.bidding.*;
import mighty.game.deal.*;
import mighty.game.friend.CardFriend;
import mighty.game.round.*;
import mighty.game.rule.*;
import mighty.game.trick.PublicPlay;
import mighty.model.*;
import mighty.data.CardParser;

public final class O05Reallocation extends D04EnvironmentReplay {
  static final String[][] PREFIX = {
    {"0DA","1D2","2D6","3D10","4D3"}, {"0C4","1C7","2C5","3CA","4CK"},
    {"3D4","4D7","0JK","1D5","2DQ"}, {"0CQ","1C2","2C6","3H10","4H3"},
    {"0CJ","1C3","2H6","3H5","4S7"}, {"0C10","1D9","2H9","3S6","4S8"},
    {"0C9","1S5","2S3","3HJ"}, {"0C8","1S10","2S2","3H2"}
  };
  static final List<Card> SELF = CardParser.parseList("SK S9 HA HQ");
  static final List<Card> ORIGINAL_KITTY = CardParser.parseList("C10 D8 CJ");
  static final List<Card> ORIGINAL_MUD = CardParser.parseList("D8 H4 SJ");
  static final Seat DEFENDER = SEATS.get(4);
  static final Bid N20 = new Bid(20,Trump.NO_TRUMP), C20 = new Bid(20,Trump.CLUB);
  static final RulePlayPolicy POLICY = new RulePlayPolicy();
  static final String FLAG = "mighty.experimental.oppositionSuitSharing";
  record Deal(Map<Seat,List<Card>> hands,List<Card> kitty,List<Card> mud) {}
  record Score(int points,int chips,boolean fixedSecond, String actions) {}
  record Study(int tr,String ownSeven,String heart,String spade) {}
  static final Study SEVEN = new Study(7,"","S9","HQ"),
      EIGHT_HEART = new Study(8,"S9","SK","HQ"),
      EIGHT_SPADE = new Study(8,"HQ","S9","HA");

  static Deal original() {
    String[] hands={"SJ CQ DA JK C9 HK H4 C4 SA C8","DK D5 C7 D2 S10 D9 DJ C3 C2 S5",
        "C5 S3 D6 S4 H9 DQ H6 C6 S2 SQ","D4 CA H8 H10 H5 HJ D10 H2 H7 S6",
        "CK S7 D7 S9 HA S8 H3 SK HQ D3"};
    Map<Seat,List<Card>> deal=new LinkedHashMap<>();
    for(int i=0;i<5;i++) deal.put(SEATS.get(i), CardParser.parseList(hands[i]));
    return new Deal(deal,ORIGINAL_KITTY,ORIGINAL_MUD);
  }

  static int seat(String code) {return code.charAt(0)-'0';}
  static Card c(String code) {return CardParser.parse(code);}
  static Action action(String code) {return code.equals("JK")?new JokerFollow():new StandardPlay((StandardCard)c(code),false);}
  static void play(RoundState round,String code) {
    round.play(new PublicPlay(SEATS.get(seat(code)),action(code.substring(1))));
  }

  static RoundState start(Deal deal) {
    var auction=auction();
    var round=RoundState.start(ORDER,(BiddingResult)auction.result().orElseThrow(),
        deal.hands(),deal.kitty(),auction.history());
    round.takeKitty(ME);
    round.reviseContract(ME,C20);
    round.reviseContract(ME,N20);
    round.discard(ME,deal.mud());
    round.chooseFriend(ME,new CardFriend(card("CA")));
    return round;
  }

  static RoundState prefix(Deal deal,Study study) {
    var round=start(deal);
    for(int i=0;i<study.tr();i++){
      for(var code:PREFIX[i]) play(round,code);
      if(i==6 && study.tr()==8) play(round,"4"+study.ownSeven());
    }
    if(!round.currentSeat().orElseThrow().equals(DEFENDER)) throw new AssertionError("prefix seat");
    return round;
  }

  // Random partitions of unseen labelled cards; seat blocks have fixed sizes. Reject exactly
  // when the full engine rejects any observed public action. The role, own hand and prior cards
  // remain identical. For convenience hidden burial is the kitty in these sampled worlds.
  static Deal candidate(Study study,Random random) {
    var visible=new ArrayList<List<Card>>();
    for(int i=0;i<5;i++) visible.add(new ArrayList<>());
    for(int i=0;i<study.tr();i++) for(var code:PREFIX[i]) visible.get(seat(code)).add(c(code.substring(1)));
    if(study.tr()==8) visible.get(4).add(c(study.ownSeven()));
    for(var card:SELF) if(!visible.get(4).contains(card)) visible.get(4).add(card);
    var unknown=new ArrayList<>(DeckFactory.create());
    for(var hand:visible) unknown.removeAll(hand);
    Collections.shuffle(unknown,random);
    int i=0;
    for(var seat:visible) while(seat.size()<10) seat.add(unknown.get(i++));
    var burial=List.copyOf(unknown.subList(i,unknown.size()));
    var map=new LinkedHashMap<Seat,List<Card>>();
    for(int s=0;s<5;s++)map.put(SEATS.get(s),List.copyOf(visible.get(s)));
    return new Deal(map,burial,burial);
  }

  static Score finish(Deal deal,Study study,String forced,boolean o04,boolean fixNext) {
    try (var ledger=ChipEvaluation.bind(LEDGER,ME);
        var draw=ChipEvaluation.withDraw(deal.hands(),deal.kitty())) {
      return finishBound(deal,study,forced,o04,fixNext);
    }
  }

  private static Score finishBound(Deal deal,Study study,String forced,boolean o04,boolean fixNext) {
    System.setProperty(FLAG,Boolean.toString(o04));
    var round=prefix(deal,study);
    play(round,"4"+forced);
    boolean fixed=false;
    if(fixNext&&study.tr()==7){
      try {
        for(var code:PREFIX[7]) play(round,code);
        play(round,forced.equals("S9")?"4SK":"4HA");
        fixed=true;
      } catch(IllegalArgumentException ex){
        // A forced two-step comparison is defined only where both continuations are legal.
        return null;
      }
    }
    var result=LIVE.playToEnd(round);
    int points=result.teamPoints();
    int chips=ChipEvaluation.projection(result,false,DEFENDER).immediate();
    var history=round.history();
    var sequence = new ArrayList<String>();
    for(int i=study.tr()-1;i<history.size();i++){
      var trick=history.get(i);
      sequence.add(trick.number().value()+":"+trick.cards().stream()
          .map(a->a.seat().index()+a.action().card().toCode()).toList()+"="+trick.winner().index());
    }
    return new Score(points,chips,fixed,String.join(";",sequence));
  }

  static void compare(Study study,Deal deal,int j, int tries,boolean forceTwo) {
    Score hearts=finish(deal,study,study.heart(),false,forceTwo);
    Score spades=finish(deal,study,study.spade(),false,forceTwo);
    if(hearts==null||spades==null) return;
    var view=prefix(deal,study).currentView();
    System.clearProperty(FLAG); var old=POLICY.choose(view).card().toCode();
    System.setProperty(FLAG,"true"); var on=POLICY.choose(view).card().toCode();
    System.clearProperty(FLAG);
    var declarer=new ArrayList<Card>(deal.hands().get(ME));
    declarer.addAll(deal.kitty()); declarer.removeAll(deal.mud());
    for(int i=0;i<study.tr();i++) for(var code:PREFIX[i]) if(seat(code)==0)declarer.remove(c(code.substring(1)));
    Collections.sort(declarer,Comparator.comparing(Card::toCode));
    boolean credible=new FirstBidPolicy(BiddingHand.from(deal.hands().get(RIVAL))).genuine(new Bid(16,Trump.DIAMOND));
    System.out.printf(Locale.ROOT,"paired\t%d\t%s\t%b\t%d\t%d\t%b\t%s\t%s\t%s\t%s\t%d\t%d\t%d\t%d\t%s\t%s\t%s\t%s%n",
      study.tr(),study.ownSeven(),forceTwo,j,tries,credible,declarer,deal.mud(),
      old,on,hearts.points(),hearts.chips(),spades.points(),spades.chips(),
      hearts.actions(),spades.actions(),deal.hands(),deal.kitty());
  }

  static void run(Study study,int n) {
    compare(study,original(),-1,0,false);
    if(study.tr()==7)compare(study,original(),-1,0,true);
    var rng=new Random(8041137L+study.tr()+(study.ownSeven().equals("HQ")?17:0));
    int accepted=0;
    for(int tries=1;accepted<n&&tries<2_000_000;tries++){
      var deal=candidate(study,rng);
      try {prefix(deal,study);}
      catch(IllegalArgumentException ex) {continue;}
      // A study pairs arms on exactly the same deal. The optional fixed two-action line
      // is separate, and excluded when the extra common prefix is no longer legal.
      compare(study,deal,accepted,tries,false);
      if(study==EIGHT_SPADE) compare(SEVEN,deal,accepted,tries,true);
      accepted++;
    }
    if(accepted!=n) throw new IllegalStateException("Only "+accepted+" prefix-legal samplings");
  }

  public static void main(String[] args){
    int n=Integer.parseInt(args[0]);
    System.out.println("type\tstarting_trick\tprevious_discard\tshared_trick8_prefix\tboard\tattempt\trival_bid_supported\tdecl_remaining\tburied\tO04_OFF\tO04_ON\theart_decl_pts\theart_def_chips\tspade_decl_pts\tspade_def_chips\theart_line\tspade_line\tdealt_hands\tkitty");
    for(var study:List.of(SEVEN,EIGHT_HEART,EIGHT_SPADE))run(study,n);
  }
}
