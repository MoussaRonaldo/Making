package com.studyhub.util;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** Locations of the database and backups. Override the root with -Dstudyhub.home=/some/dir. */
public final class AppPaths {
    private AppPaths() {}

    public static Path home() {
        String override = System.getProperty("studyhub.home");
        Path p = override != null && !override.isBlank()
                ? Path.of(override)
                : Path.of(System.getProperty("user.home"), ".studyhub");
        return ensure(p);
    }

    public static Path database() { return home().resolve("studyhub.db"); }

    public static Path backups() { return ensure(home().resolve("backups")); }

    private static Path ensure(Path p) {
        try {
            Files.createDirectories(p);
            return p;
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot create data directory " + p, e);
        }
    }
}
