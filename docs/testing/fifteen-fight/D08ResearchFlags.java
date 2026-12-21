package mighty.ai.bidding;

import java.util.List;

/** Research JVM only. Does not change any defaults. Set before obtaining a policy. */
public final class D08ResearchFlags {
  public static final List<String> INTEGRATED = List.of(
      "noTrumpRebidPaths", "noTrumpNamedAcePromotion", "friendEntryPlanning",
      "trialJokerRecovery", "declarerJokerManagement", "friendJokerManagement",
      "oppositionJokerManagement", "oppositionSuitSharing", "jointContractPlanning",
      "preserveOperationalBurials");
  public static final List<String> EXCLUDED = List.of(
      "oppositionDefenseDeadline", "oppositionResidualSuit", "sharedPreparationDeadline",
      "cacheCompletedRiskProofs");

  private D08ResearchFlags() {}

  public static void configure(boolean integrated) {
    for (var key : INTEGRATED) System.setProperty("mighty.experimental."+key, Boolean.toString(integrated));
    for (var key : EXCLUDED) System.setProperty("mighty.experimental."+key, "false");
  }
}
