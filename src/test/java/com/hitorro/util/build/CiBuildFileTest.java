package com.hitorro.util.build;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/** The CI build file must not write outside the checkout (e.g. under $HOME). */
class CiBuildFileTest {

    private static String buildFile() throws Exception {
        return Files.readString(Path.of("cloudstack.build.yaml"));
    }

    @Test
    void buildFileDoesNotReferenceHome() throws Exception {
        assertFalse(buildFile().contains("HOME"),
                "cloudstack.build.yaml must not touch $HOME (shared Jenkins Maven settings)");
    }

    @Test
    void mavenUsesRepositoryLocalSettingsAndCache() throws Exception {
        String b = buildFile();
        assertTrue(b.contains("-s .mvn/ci-settings.xml"), "mvn must pass -s .mvn/ci-settings.xml");
        assertTrue(b.contains("-Dmaven.repo.local=\"$PWD/.mvn-repo\""), "mvn must use a checkout-local repo");
        assertTrue(Files.exists(Path.of(".mvn/ci-settings.xml")), ".mvn/ci-settings.xml must be committed");
    }
}
