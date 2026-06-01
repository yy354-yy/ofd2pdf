package com.example.ofd.service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.logging.Logger;

public class ConversionResult {

    private static final Logger log = Logger.getLogger(ConversionResult.class.getName());

    private final String filename;
    private final Path file;
    private final Path taskDir;

    public ConversionResult(String filename, Path file, Path taskDir) {
        this.filename = filename;
        this.file = file;
        this.taskDir = taskDir;
    }

    public String getFilename() {
        return filename;
    }

    public Path getFile() {
        return file;
    }

    public long getContentLength() throws IOException {
        return Files.size(file);
    }

    public void cleanup() {
        if (taskDir == null || !Files.exists(taskDir)) {
            return;
        }
        try {
            Files.walk(taskDir)
                    .sorted(Comparator.reverseOrder())
                    .forEach(path -> {
                        try {
                            Files.deleteIfExists(path);
                        } catch (IOException e) {
                            log.warning("Failed to delete: " + path + " - " + e.getMessage());
                        }
                    });
        } catch (IOException e) {
            log.warning("Failed to cleanup task dir: " + taskDir + " - " + e.getMessage());
        }
    }
}
