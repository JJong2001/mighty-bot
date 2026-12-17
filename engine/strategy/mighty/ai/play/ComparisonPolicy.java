package mighty.ai.play;

import java.io.IOException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * 이전 엔진의 AI만 격리해 읽는다. 관측과 게임 규칙은 양쪽에 같은 버전을 쓴다.
 */
final class ComparisonPolicy extends URLClassLoader {

  private static final String RULES = RulePlayPolicy.class.getName();
  private final boolean archived;

  ComparisonPolicy(String jar) throws IOException {
    super(urls(jar), PlayPolicy.class.getClassLoader());
    archived = !jar.isBlank();
  }

  private static URL[] urls(String jar) throws IOException {
    if (jar.isBlank()) {
      return new URL[0];
    }
    var path = Path.of(jar);
    if (!Files.isRegularFile(path)) {
      throw new IOException("기준 엔진 JAR을 찾을 수 없습니다: " + path);
    }
    return new URL[]{path.toUri().toURL()};
  }

  @Override
  protected synchronized Class<?> loadClass(String name, boolean resolve)
      throws ClassNotFoundException {
    if (!name.startsWith("mighty.ai.") || name.equals(PlayPolicy.class.getName())) {
      return super.loadClass(name, resolve);
    }
    var loaded = findLoadedClass(name);
    if (loaded == null) {
      loaded = findClass(name);
    }
    if (resolve) {
      resolveClass(loaded);
    }
    return loaded;
  }

  PlayPolicy create() throws ReflectiveOperationException {
    if (!archived) {
      return new BaselinePlayPolicy();
    }
    return loadClass(RULES).asSubclass(PlayPolicy.class).getConstructor().newInstance();
  }

  PlayPolicy trial() throws ReflectiveOperationException {
    if (!archived) {
      throw new IllegalArgumentException("비교할 기준 JAR이 필요합니다.");
    }
    var policy = create();
    var method = policy.getClass()
        .getMethod("chooseForContractTrial", mighty.game.observation.View.class);
    return view -> {
      try {
        return (mighty.game.action.Action) method.invoke(policy, view);
      } catch (ReflectiveOperationException failure) {
        throw new IllegalStateException(failure);
      }
    };
  }
}
