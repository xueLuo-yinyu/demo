package com.webox.ai;

import com.webox.ai.service.NdjsonLineBuffer;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class NdjsonLineBufferTest {
    @Test
    void buffersSplitLinesUntilNewline() {
        NdjsonLineBuffer buffer = new NdjsonLineBuffer();
        assertTrue(buffer.feed("{\"dishId\":1,").isEmpty());
        List<String> lines = buffer.feed("\"reason\":\"Good\"}\n{\"dishId\":2");
        assertEquals(List.of("{\"dishId\":1,\"reason\":\"Good\"}"), lines);
        assertTrue(buffer.feed(",\"reason\":\"Nice\"}").isEmpty());
        assertEquals(List.of("{\"dishId\":2,\"reason\":\"Nice\"}"), buffer.flush());
        assertTrue(buffer.flush().isEmpty());
    }

    @Test
    void trimsCarriageReturnsAndSkipsBlankLines() {
        NdjsonLineBuffer buffer = new NdjsonLineBuffer();
        List<String> lines = buffer.feed("  \r\n{\"dishId\":3,\"reason\":\"Ok\"}\r\n");
        assertEquals(List.of("{\"dishId\":3,\"reason\":\"Ok\"}"), lines);
    }
}
