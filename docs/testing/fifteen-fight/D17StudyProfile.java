package mighty.ai.bidding;
import java.util.*;
/** Shared research-only strategy matrix. No production default is changed. */
public final class D17StudyProfile {
  public static final List<String> LABELS=List.of("BASE","D15R","D08R2","D16","D17","COMBO","COMBO_B08R");
  public static void set(int arm){
    if(arm<0||arm>=LABELS.size()) throw new IllegalArgumentException("profile "+arm);
    String[] keys={
      System.getProperty("mighty.study.d15r","mighty.experimental.declarerFriendWinnerYield"),
      "mighty.experimental.declarerMightyJokerRotation",
      System.getProperty("mighty.study.d16","mighty.experimental.studyD16Unset"),
      System.getProperty("mighty.study.d17","mighty.experimental.studyD17Unset")};
    for(int i=0;i<keys.length;i++)System.setProperty(keys[i],Boolean.toString(arm==i+1||arm>=5));
    System.setProperty("mighty.experimental.noTrumpRebidRevised",Boolean.toString(arm==6));
  }
  public static int arm(String label){return LABELS.indexOf(label);}
}
