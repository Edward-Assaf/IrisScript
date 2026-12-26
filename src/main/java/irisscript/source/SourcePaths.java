package irisscript.source;

import java.io.IOException;
import java.nio.file.Path;

public final class SourcePaths {

    private SourcePaths() {
    }

    public static Path canonical(Path path) {
        try {
            return path.toRealPath();
        } catch (IOException exception) {
            return path.toAbsolutePath().normalize();
        }
    }

}