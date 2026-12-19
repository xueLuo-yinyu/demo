package com.webox.ai.service;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

@Component
public class NdjsonLineBuffer {
    private final StringBuilder buffer = new StringBuilder();

    public List<String> feed(String chunk) {
        List<String> lines = new ArrayList<>();
        if (chunk == null || chunk.isEmpty()) {
            return lines;
        }
        buffer.append(chunk);
        int newlineIndex;
        while ((newlineIndex = buffer.indexOf("\n")) >= 0) {
            String line = buffer.substring(0, newlineIndex);
            buffer.delete(0, newlineIndex + 1);
            if (line.endsWith("\r")) {
                line = line.substring(0, line.length() - 1);
            }
            line = line.trim();
            if (!line.isEmpty()) {
                lines.add(line);
            }
        }
        return lines;
    }

    public List<String> flush() {
        List<String> lines = new ArrayList<>();
        String remaining = buffer.toString().trim();
        buffer.setLength(0);
        if (!remaining.isEmpty()) {
            lines.add(remaining);
        }
        return lines;
    }
}
