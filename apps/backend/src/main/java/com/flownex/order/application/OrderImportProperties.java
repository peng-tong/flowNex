package com.flownex.order.application;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.nio.file.Path;

@ConfigurationProperties(prefix = "flownex.order-import")
public class OrderImportProperties {

    private Path directory = Path.of("./imports");
    private long maxBytes = 10 * 1024 * 1024L;
    private int maxRows = 10_000;

    public Path getDirectory() {
        return directory.toAbsolutePath().normalize();
    }

    public void setDirectory(Path directory) {
        this.directory = directory;
    }

    public long getMaxBytes() {
        return maxBytes;
    }

    public void setMaxBytes(long maxBytes) {
        this.maxBytes = maxBytes;
    }

    public int getMaxRows() {
        return maxRows;
    }

    public void setMaxRows(int maxRows) {
        this.maxRows = maxRows;
    }
}
