package mighty.ai.preparation; import mighty.game.round.ChipEvaluation;
public class B0903Before {public static void main(String[] args){var p=new PreparationPlanner();var b=B0903Probe.H17;try(var l=ChipEvaluation.bind(B0903Probe.TABLE,B0903Probe.ME)){System.out.println("BEFORE: "+p.beforeKittyContract(B0903Probe.HAND,b,b,B0903Probe.ME,B0903Probe.auction(b)));}}}
