package id.sadia.jpostman;

import java.io.InputStream;
import java.util.Properties;

/** Commit and build time recorded by the build in {@code jpostman-build.properties}. */
public final class BuildInfo {
    public static final String NAME = "JPostman";
    public static final String REPOSITORY_URL = "https://github.com/roysitumorang/jpostman";
    private static final String UNKNOWN = "unknown";

    private final Properties props;

    private BuildInfo(Properties props) {
        this.props = props;
    }

    /** Reads the properties from the classpath; values are "unknown" when the file is missing. */
    public static BuildInfo load() {
        Properties p = new Properties();
        read(p, "/jpostman-build.properties");
        read(p, "/jpostman-build-time.properties");
        return new BuildInfo(p);
    }

    private static void read(Properties into, String resource) {
        try (InputStream in = BuildInfo.class.getResourceAsStream(resource)) {
            if (in != null) {
                into.load(in);
            }
        } catch (Exception ignored) {
            // keep what was read so far
        }
    }

    static BuildInfo of(Properties props) {
        return new BuildInfo(props);
    }

    private String get(String key) {
        String v = props.getProperty(key, "").trim();
        return v.isEmpty() ? UNKNOWN : v;
    }

    public String version() {
        return get("git.build.version");
    }

    public String commit() {
        return get("git.commit.id");
    }

    public String shortCommit() {
        return get("git.commit.id.abbrev");
    }

    /** True when the build had uncommitted changes. */
    public boolean dirty() {
        return Boolean.parseBoolean(props.getProperty("git.dirty", "false"));
    }

    /** Build time in the local time zone, e.g. "2026-12-07 16:40 WIB"; the raw value if it can't be parsed. */
    public String buildTime() {
        String raw = get("build.time");
        try {
            return java.time.OffsetDateTime.parse(raw)
                    .atZoneSameInstant(java.time.ZoneId.systemDefault())
                    .format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm z"));
        } catch (RuntimeException e) {
            return raw;
        }
    }
}
