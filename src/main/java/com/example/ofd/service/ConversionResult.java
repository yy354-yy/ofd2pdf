package com.example.ofd.service;

public class ConversionResult {

    private final String filename;
    private final byte[] bytes;

    public ConversionResult(String filename, byte[] bytes) {
        this.filename = filename;
        this.bytes = bytes;
    }

    public String getFilename() {
        return filename;
    }

    public byte[] getBytes() {
        return bytes;
    }
}
