package com.amalitech.training.odorides.settlement;

import java.nio.file.Path;

public final class FileTaskException extends Exception {
    FileTaskException(Path file, Throwable cause) {
        super("Could not process " + file, cause);
    }
}
