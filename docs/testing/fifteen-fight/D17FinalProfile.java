package mighty.ai.bidding;
import java.util.List;
/** Final independent 2x2: current operation vs proposed E and B08-R off vs on. */
public final class D17FinalProfile {
  public static final List<String> LABELS=List.of("BASE","BASE_B08R","E","E_B08R");
  public static int arm(String token){return LABELS.indexOf(token);}
  public static void set(int arm){
    if(arm<0||arm>=4) throw new IllegalArgumentException("profile " + arm);
    boolean proposal=arm>=2;
    for(var key:List.of("declarerFriendWinnerYieldRefined","declarerMightyJokerRotation",
        "declarerNoTrumpSideLoss","noTrumpLongMainFullReturn"))
      System.setProperty("mighty.experimental."+key,Boolean.toString(proposal));
    for(var key:System.getProperty("mighty.study.finalExtra","").split(","))
      if(!key.isBlank())System.setProperty("mighty.experimental."+key,Boolean.toString(proposal));
    System.setProperty("mighty.experimental.noTrumpRebidRevised",Boolean.toString((arm&1)!=0));
  }
}
