package mighty.ai.bidding;

import java.util.concurrent.*;
import java.util.function.Supplier;
import mighty.game.round.ChipEvaluation;

/** 입찰 한 건의 독립 대국만 병렬 실행한다. 결과 소비와 채택은 입찰 스레드에서 한다. */
final class AuctionTrials implements AutoCloseable {
  private final long deadline;
  private final ChipEvaluation.Frame frame = ChipEvaluation.current();
  private final AuctionDiagnostics trace = AuctionDiagnostics.active();
  private final ExecutorService workers = Executors.newFixedThreadPool(
      Math.min(4, Runtime.getRuntime().availableProcessors()), work -> {
        var worker = new Thread(work, "mighty-contest-trial");
        worker.setDaemon(true);
        return worker;
      });

  AuctionTrials(long deadline) {
    this.deadline = deadline;
  }

  <T> Future<T> submit(Supplier<T> trial) {
    return workers.submit(() -> {
      if (deadline - System.nanoTime() <= 0) throw new CancellationException();
      AuctionDiagnostics.enter(trace);
      try (var scoring = ChipEvaluation.bind(frame)) {
        return trial.get();
      } finally {
        AuctionDiagnostics.exit();
      }
    });
  }

  <T> T await(Future<T> trial) throws TimeoutException {
    try {
      return trial.get(Math.max(0, deadline - System.nanoTime()), TimeUnit.NANOSECONDS);
    } catch (InterruptedException ex) {
      Thread.currentThread().interrupt();
      throw new CancellationException();
    } catch (ExecutionException ex) {
      if (ex.getCause() instanceof CancellationException && deadline - System.nanoTime() <= 0)
        throw new TimeoutException();
      if (ex.getCause() instanceof RuntimeException cause) throw cause;
      if (ex.getCause() instanceof Error error) throw error;
      throw new IllegalStateException(ex.getCause());
    }
  }

  @Override
  public void close() {
    workers.shutdownNow();
  }
}
