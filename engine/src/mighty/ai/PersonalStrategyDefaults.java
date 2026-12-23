package mighty.ai;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/** Personal build strategy defaults shared by live play, rollouts, and the bridge. */
public final class PersonalStrategyDefaults {
  private static final String PREFIX = "mighty.experimental.";
  public static final String D15_R = PREFIX + "declarerFriendWinnerYieldRefined";
  public static final String D08_R2 = PREFIX + "declarerMightyJokerRotation";
  public static final String D16 = PREFIX + "declarerNoTrumpSideLoss";
  public static final String D17 = PREFIX + "noTrumpLongMainFullReturn";
  public static final String D18 = PREFIX + "declarerEarlyLossTiming";
  public static final String D18_R = PREFIX + "declarerEarlyLossTimingExtended";
  public static final String D20 = PREFIX + "noTrumpMainFirstMightyCall";
  public static final String D20_R = PREFIX + "noTrumpMainControlMightyCall";
  public static final String F11 = PREFIX + "mightyFriendLateWinnerManagement";
  public static final String D19 = PREFIX + "openingFriendDevelopment";

  public static final String F01 = PREFIX + "trumpJokerFriendWaitForCall";
  public static final String F02 = PREFIX + "noTrumpJokerOpeningWinnerRequired";
  public static final String B08_R2 = PREFIX + "noTrumpRebidPriority";

  public static final String SIDE_ACE_RECOVERY = PREFIX + "sideAceReturnRecovery";
  public static final String COVERED_SINGLETON = PREFIX + "jokerCoveredSingleton";
  public static final String LOW_SIDE_RETURN = PREFIX + "lowSideReturn";
  public static final String SHED_ON_RETURN = PREFIX + "shedOnLowReturn";

  public static final String D13_R = PREFIX + "pairedDeficitHonor";
  public static final String S06_R = PREFIX + "noTrumpFriendRecoveryAlternatives";
  public static final String STAGED_RECOVERY = PREFIX + "stagedFriendRecovery";

  private static final Set<String> ADOPTED = Set.of(D15_R, D08_R2, D16, D17, D18, D18_R, D20_R, F11, D19, F01, F02, B08_R2,
      SIDE_ACE_RECOVERY, COVERED_SINGLETON, LOW_SIDE_RETURN, SHED_ON_RETURN, S06_R, STAGED_RECOVERY,
      PREFIX + "noTrumpOpeningHonorSignal", PREFIX + "noTrumpJokerReturnSignal",
      PREFIX + "friendOrderedFullReturn", PREFIX + "declarerOrderedFullReturn",
      PREFIX + "returnedSuitRecovery", PREFIX + "noTrumpNamedAceAlternatives",
      PREFIX + "preserveDenominationProof", PREFIX + "controlledMainEarlyLoss", D13_R);

  private PersonalStrategyDefaults() {}

  public static boolean enabled(String key) {
    return Boolean.parseBoolean(System.getProperty(key, Boolean.toString(ADOPTED.contains(key))));
  }

  /** Report only known strategy settings; do not expose arbitrary JVM properties. */
  public static Map<String, Boolean> report() {
    var options = new LinkedHashMap<String, Boolean>();
    for (var key : new TreeSet<>(ADOPTED)) options.put(key, enabled(key));
    for (var name : new String[] {
        "contextualAuction", "splitFifteenEntry", "auctionPosterior", "auctionPosteriorHybrid",
        "noTrumpJokerFriendTiming", "noTrumpJokerOrdinaryReturn", "noTrumpMidTossFriend",
        "friendFullAwardReturn", "noTrumpMidToss", "oppositionForecast",
        "oppositionAttackRefresh", "oppositionGuardHandoff"}) {
      options.put(PREFIX + name, Boolean.parseBoolean(System.getProperty(PREFIX + name, "true")));
    }
    options.computeIfPresent(PREFIX + "oppositionAttackRefresh",
        (key, requested) -> requested && options.get(PREFIX + "oppositionForecast"));
    for (var name : new String[] {
        "noTrumpRebidRevised", "noTrumpRebidPaths", "declarerFriendWinnerYield",
        "declarerMightyRotation", "trialJokerRecovery", "declarerJokerManagement",
        "friendJokerManagement", "oppositionJokerManagement", "noTrumpDeficitHonorFriend",
        "noTrumpNamedAcePromotion", "friendEntryPlanning",
        "oppositionSuitSharing", "jointContractPlanning", "preserveOperationalBurials",
        "sharedPreparationDeadline", "cacheCompletedRiskProofs",
        "oppositionDefenseDeadline", "oppositionResidualSuit", "weakNoTrumpRuffAlternative",
        "noTrumpMainFirstMightyCall", "noTrumpOrdinaryRaiseProof", "weakNoTrumpRecoveryAlternatives"}) {
      options.put(PREFIX + name, Boolean.getBoolean(PREFIX + name));
    }
    // The refined branch bypasses the legacy yield branch when both are requested.
    if (options.get(D15_R)) options.put(PREFIX + "declarerFriendWinnerYield", false);
    options.put("mighty.ai.promotionFriend",
        Boolean.parseBoolean(System.getProperty("mighty.ai.promotionFriend", "true")));
    return Map.copyOf(options);
  }
}
