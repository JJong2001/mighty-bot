package mighty.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.importer.ClassFileImporter;
import mighty.game.rule.Rules;
import org.junit.jupiter.api.Test;

class EngineBoundaryTest {
  @Test
  void rulesAndCardsAreIndependentOfBotStrategy() throws Exception {
    var engine = new ClassFileImporter().importUrl(
        Rules.class.getProtectionDomain().getCodeSource().getLocation());
    noClasses().that().resideInAnyPackage("mighty.game.rule..", "mighty.model..")
        .should().dependOnClassesThat().resideInAPackage("mighty.ai..")
        .check(engine);
  }
}
