package pro.mir0n.dataKeep.keep;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class KeepSqlStoreTest {

    private static final String RESOURCE = "META-INF/keep/postgres.xml";

    @TempDir
    Path tmp;

    private URL root(String name, String key, String sql) throws IOException {
        Path file = tmp.resolve(name).resolve(RESOURCE);
        Files.createDirectories(file.getParent());
        Files.writeString(file, "<sql><statement key=\"" + key + "\"> " + sql + " </statement></sql>");
        return tmp.resolve(name).toUri().toURL();
    }

    private static Map<String, String> load(URL... roots) throws IOException {
        try (URLClassLoader loader = new URLClassLoader(roots, null)) {
            return KeepSqlStore.load(loader, RESOURCE);
        }
    }

    @Test
    @DisplayName("the statements of every file of the group are one map")
    void severalFiles_areOneMap() throws IOException {
        assertThat(load(root("a", "org", "SQL A"), root("b", "item", "SQL B")))
                .containsOnly(Map.entry("org", "SQL A"), Map.entry("item", "SQL B"));
    }

    @Test
    @DisplayName("a key in two files fails the load, the key and both files named")
    void sameKeyTwice_fails() throws IOException {
        URL a = root("a", "org", "SQL A");
        URL b = root("b", "org", "SQL B");
        assertThatThrownBy(() -> load(a, b)).hasRootCauseInstanceOf(IllegalStateException.class)
                .hasStackTraceContaining("'org'").hasStackTraceContaining("/a/").hasStackTraceContaining("/b/");
    }

    @Test
    @DisplayName("one file reached twice is read once")
    void sameFileTwice_isFine() throws IOException {
        URL a = root("a", "org", "SQL A");
        assertThat(load(a, a)).containsOnlyKeys("org");
    }

    @Test
    @DisplayName("the keep is not created when a key is there twice")
    void keepWithSameKeyTwice_isNotCreated() {
        KeepDataSourceParams ds = new KeepDataSourceParams("jdbc:postgresql://localhost:1/none", "u", "p", null, null);
        assertThatThrownBy(() -> new KeepApplier(ds, new KeepSqlStore("twice"), Map.of(), LoggerFactory.getLogger("test")))
                .hasStackTraceContaining("keep SQL key 'org'");
    }

    @Test
    @DisplayName("no file of the group gives no statements")
    void noFile_isEmpty() throws IOException {
        assertThat(load()).isEmpty();
    }
}
