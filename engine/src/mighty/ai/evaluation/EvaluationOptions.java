package mighty.ai.evaluation;

import java.util.Map;
import java.util.TreeMap;

/** Fingerprint of the strategy configuration that produced a cached evaluation. */
public final class EvaluationOptions {
  private EvaluationOptions() {}

  public static Map<String, String> snapshot() {
    var properties = System.getProperties();
    var values = new TreeMap<String, String>();
    synchronized (properties) {
      for (var key : properties.stringPropertyNames()) {
        if (key.startsWith("mighty.")) values.put(key, properties.getProperty(key));
      }
    }
    return Map.copyOf(values);
  }
}
