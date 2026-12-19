package mighty.application.round;

import org.junit.jupiter.api.Test;

class RoundSampleTest {
  @Test
  void eachContractWithFiveAndSixSeats() {
    StrategicRoundIntegrationTest.checkTrumpDeals(2);
  }

  @Test
  void twoCompletedAuctionsWithCarryover() {
    StrategicRoundIntegrationTest.checkAuctionSequence(2);
  }
}
