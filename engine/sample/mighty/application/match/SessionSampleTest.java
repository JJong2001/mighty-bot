package mighty.application.match;

import org.junit.jupiter.api.Test;

class SessionSampleTest {
  @Test
  void twoJournaledSessions(@org.junit.jupiter.api.io.TempDir java.nio.file.Path temporary)
      throws Exception {
    MatchSessionTest.checkUiSessions(temporary, 2);
  }
}
