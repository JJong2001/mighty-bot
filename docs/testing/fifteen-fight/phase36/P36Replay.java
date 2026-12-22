package mighty.ai.preparation;
import static mighty.ai.preparation.S06Replay.*;
import java.util.*;
import mighty.data.CardParser;
import mighty.game.friend.*;
import mighty.model.*;
public class P36Replay {
  public static void main(String[] args) {
    if (args.length > 2) { side(Integer.parseInt(args[0]), args[1]); return; }
    var orig = exact();
    for(int i=-1;i<Integer.parseInt(args[0]);i++){
      var deal=i<0?orig:fresh(orig.hands().get(ME),orig.kitty(),360000L+i);
      for(var friend:List.of(new CardFriend(card("DK")),SpecialFriend.FIRST_TRICK)){
        var plan=new PreparationPlan(N16,CardParser.parseList("H5 H6 CQ"),friend,
            "FRIEND_RECOVERY",Optional.of(card("D3"))).withExactFriend();
        for(boolean on:List.of(false,true)){
          System.setProperty("mighty.experimental.returnedSuitRecovery",String.valueOf(on));
          S06RReplay.replay(deal,true,i,args[1],on,plan);
        }
      }
    }
  }
  static void side(int count, String mode) {
    for (int i=0;i<count;i++){
      var deal=fresh(CardParser.parseList("D2 DK C4 H2 HA C3 SA S9 D5 JK"),
          CardParser.parseList("D10 CQ SK"),361000L+i);
      for(boolean side:List.of(false,true)){
        var plan=new PreparationPlan(N16,CardParser.parseList("C3 CQ H2"),new CardFriend(card("DA")),
            side?"NAMED_ACE_SIDE":"CALL_TOP",Optional.of(card(side?"HA":"D2")),
            side?Optional.of(card("D2")):Optional.empty()).withExactFriend();
        S06RReplay.replay(deal,true,i,mode,side,plan);
      }
    }
  }
}
