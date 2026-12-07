package id.sadia.jpostman;

import org.junit.jupiter.api.Test;

import java.util.Properties;
import java.util.TimeZone;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BuildInfoTest {
    @Test
    void readsCommitAndFormatsBuildTimeLocally() {
        TimeZone saved = TimeZone.getDefault();
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("Asia/Jakarta"));
            Properties p = new Properties();
            p.setProperty("git.commit.id", "abc123def456");
            p.setProperty("git.commit.id.abbrev", "abc123d");
            p.setProperty("build.time", "2026-12-07T09:40:44Z");
            p.setProperty("git.dirty", "true");
            BuildInfo info = BuildInfo.of(p);
            assertEquals("abc123def456", info.commit());
            assertEquals("abc123d", info.shortCommit());
            assertTrue(info.dirty());
            assertEquals("2026-12-07 16:40 WIB", info.buildTime());
        } finally {
            TimeZone.setDefault(saved);
        }
    }

    @Test
    void fallsBackToUnknownWithoutBuildProperties() {
        BuildInfo info = BuildInfo.of(new Properties());
        assertEquals("unknown", info.commit());
        assertEquals("unknown", info.buildTime());
        assertFalse(info.dirty());
    }

    @Test
    void generatedFileIsOnTheClasspath() {
        // mvn generates it before tests run; a build from a tree without .git leaves it out.
        BuildInfo info = BuildInfo.load();
        assertFalse(info.buildTime().equals("unknown"));
        assertFalse(info.buildTime().contains("$"), "build time was not filtered: " + info.buildTime());
        // Must be the real build time, not a fixed reproducible-build timestamp such as 1980-01-01.
        assertTrue(info.buildTime().compareTo("2026") >= 0, info.buildTime());
    }
}
