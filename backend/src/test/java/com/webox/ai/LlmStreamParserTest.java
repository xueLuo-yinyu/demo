package com.webox.ai;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.webox.ai.service.LlmStreamParser;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class LlmStreamParserTest {
    private final LlmStreamParser parser = new LlmStreamParser(new ObjectMapper());

    @Test
    void extractsDeltaContentFromDataLine() {
        String line = "data: {\"choices\":[{\"delta\":{\"content\":\"Hi\"}}]}";
        assertEquals("Hi", parser.extractContent(line));
    }

    @Test
    void detectsDoneAndIgnoresInvalidOrNonDataLines() {
        assertTrue(parser.isDone("data: [DONE]"));
        assertFalse(parser.isDone("data: {\"choices\":[]}"));
        assertNull(parser.extractContent("data: [DONE]"));
        assertNull(parser.extractContent(": keep-alive"));
        assertNull(parser.extractContent("data: not-json"));
        assertNull(parser.extractContent("data: {\"choices\":[{\"delta\":{}}]}"));
    }
}
