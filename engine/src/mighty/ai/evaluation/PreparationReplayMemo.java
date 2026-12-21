package mighty.ai.evaluation;

import java.util.*;
import java.util.logging.Logger;
import mighty.application.round.RoundService;
import mighty.game.Seat;
import mighty.game.bidding.*;
import mighty.game.friend.SpecialFriend;
import mighty.game.round.*;
import mighty.game.trick.PublicTrick;
import mighty.model.Card;

/** Transaction-local replay memo. Only the bounded legacy contract-trial policy is memoized. */
final class PreparationReplayMemo {
  static final String BYPASS = "mighty.verification.disablePreparationReuse";
  static final String ORIGINAL_BANK = "mighty.verification.originalPreparationBank";
  static final String TRACE_SAMPLES = "mighty.verification.tracePreparationReplay";
  private static final int MAX_ENTRIES = 384;
  private static final int SCREEN_LOAN = 4;
  private static final Logger TRACE = Logger.getLogger("mighty.ai.contract");
  private final Map<Key, Replay> results = new HashMap<>();
  private final List<List<Card>> uniformScreen = new ArrayList<>();
  private final boolean bypass = Boolean.getBoolean(BYPASS);
  private final boolean originalBank = Boolean.getBoolean(ORIGINAL_BANK);
  private final boolean traceSamples = Boolean.getBoolean(TRACE_SAMPLES);
  static final String SHARED_RISK_DEADLINE="mighty.experimental.sharedPreparationDeadline";
  static final String CACHE_RISK="mighty.experimental.cacheCompletedRiskProofs";
  private final Map<ProofKey,PreparedRoundEvaluator.RebidConfirmation> proofs=new HashMap<>();
  private final Map<mighty.ai.preparation.PreparationPlan,Set<mighty.ai.preparation.PreparationPlan>> riskApproved=new HashMap<>();
  private java.util.function.LongSupplier riskClock;
  private long riskDeadline;
  private int proofHits;
  private int riskTimeouts;
  private int hits;

  record ProofKey(List<Card> own,List<Bid> history,List<PublicBid> auction,
      mighty.ai.preparation.PreparationPlan stay,mighty.ai.preparation.PreparationPlan upgrade,
      String seed,ChipEvaluation.Frame ledger,Map<String,String> options) {}

  ProofKey proofKey(List<Card> own,List<Bid> history,List<PublicBid> auction,
      mighty.ai.preparation.PreparationPlan stay,mighty.ai.preparation.PreparationPlan upgrade,String seed) {
    return new ProofKey(List.copyOf(own),List.copyOf(history),List.copyOf(auction),stay,upgrade,seed,
        ChipEvaluation.current(),managedOptions());
  }
  boolean cacheRisk(){return !bypass&&Boolean.getBoolean(CACHE_RISK);}
  void shareRiskDeadline(java.util.function.LongSupplier clock,long deadline){riskClock=clock;riskDeadline=deadline;}
  boolean riskExpired(){return riskClock!=null&&riskClock.getAsLong()>=riskDeadline;}
  boolean sharedRisk(){return riskClock!=null;}
  PreparedRoundEvaluator.RebidConfirmation riskProof(ProofKey p){
    var found=proofs.get(p); if(found!=null)proofHits++; return found;
  }
  void completeRisk(ProofKey p,PreparedRoundEvaluator.RebidConfirmation out,
      mighty.ai.preparation.PreparationPlan stay,mighty.ai.preparation.PreparationPlan plan){
    if(!Double.isFinite(out.lowerBound())){riskTimeouts++;return;}
    if(p!=null&&p.options().equals(managedOptions()))proofs.putIfAbsent(p,out);
    if(out.accepted())riskApproved.computeIfAbsent(plan,ignored->new HashSet<>()).add(stay);
  }
  boolean verifiedRisk(mighty.ai.preparation.PreparationPlan p,mighty.ai.preparation.PreparationPlan stay){
    return riskApproved.getOrDefault(p,Set.of()).contains(stay);
  }
  private int misses;
  private int incomplete;
  private int legacyPairs;
  private int riskPairs;
  private int duplicateArms;
  private long playNanos;
  private long riskNanos;

  record Replay(RoundResult result, List<PublicTrick> history, ChipEvaluation.Projection chips) {
    static Replay of(RoundState round) {
      var end = round.result().orElseThrow();
      var solo = round.friendSelection().orElseThrow() == SpecialFriend.NONE;
      return new Replay(end,List.copyOf(round.history()),ChipEvaluation.projection(end,solo,new Seat(0)));
    }
  }

  private record Key(List<Card> seen, List<Bid> history, List<PublicBid> auction,
                     List<Card> pool, PreparedRoundEvaluator.ResolvedPreparation plan,
                     ChipEvaluation.Frame ledger, RoundService policy, Map<String,String> options) {}

  private static Map<String,String> managedOptions() {
    var props=System.getProperties();
    var result=new TreeMap<String,String>();
    synchronized (props) {
      for (var k:props.stringPropertyNames()) if (k.startsWith("mighty."))
        result.put(k,props.getProperty(k));
    }
    return Map.copyOf(result);
  }

  /** Call only under the ledger/draw scope in which the actual replay would run. */
  Replay trial(List<Card> seen,List<Bid> history,List<PublicBid> auction,List<Card> pool,
      PreparedRoundEvaluator.ResolvedPreparation plan,RoundService policy,java.util.function.Supplier<Replay> compute) {
    var key=new Key(List.copyOf(seen),List.copyOf(history),List.copyOf(auction),List.copyOf(pool),
        plan,ChipEvaluation.current(),policy,managedOptions());
    var value=bypass?null:results.get(key);
    if(value!=null) hits++;
    else {
      misses++;
      long start=System.nanoTime();
      value=compute.get();
      playNanos+=System.nanoTime()-start;
      if(value==null){incomplete++;return null;}
      if(!bypass && results.size()<MAX_ENTRIES && key.options().equals(managedOptions())) results.put(key,value);
    }
    if(traceSamples) {
      var r=value;
      TRACE.fine(() -> "E03 sample pool=" + key.pool + " plan=" + key.plan
          + " draw=" + (key.ledger==null?0:key.ledger.draw()) + " result=" + r.result + " chips=" + r.chips);
    }
    return value;
  }

  void legacyPair(List<Card> pool,boolean uniform) {
    legacyPairs++;
    if (uniform && uniformScreen.size() < SCREEN_LOAN && !uniformScreen.contains(pool))
      uniformScreen.add(List.copyOf(pool));
  }

  List<List<Card>> loan(int count) {
    // Borrow the whole prefix or not at all. Never combine a stratified or
    // auction-conditioned prefix with an independent confirmation bank.
    return !originalBank && uniformScreen.size() >= count
        ? List.copyOf(uniformScreen.subList(0,count)) : List.of();
  }

  void riskPair(){riskPairs++;}
  void riskTime(long nanos){riskNanos+=nanos;}
  void deduplicated(){duplicateArms++;}
  void report(long legacyNanos,boolean attempted){
    TRACE.fine(() -> "E03 memo replayHits="+hits+" executed="+misses+" incomplete="+incomplete
        +" legacyPairs="+legacyPairs+" riskPairs="+riskPairs+" uniformLoanReady="+uniformScreen.size()
        +" dedup="+duplicateArms+" legacyNs="+legacyNanos+" riskNs="+riskNanos+" trialPlayNs="+playNanos
        +" attempted="+attempted+" bypass="+bypass+" originalBank="+originalBank
        +" e04RiskProofHits="+proofHits+" e04RiskTimeouts="+riskTimeouts+" e04Shared="+sharedRisk());
  }
}