package com.webox.common;

import com.webox.common.api.Result;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ResultTest {

    @Test
    void successResultHasExpectedShape() {
        Result<String> result = Result.success("ok");
        assertTrue(result.isSuccess());
        assertEquals("10000", result.getCode());
        assertEquals("success", result.getMsg());
        assertEquals("ok", result.getData());
    }

    @Test
    void failedResultHasExpectedShape() {
        Result<Void> result = Result.failed("ERR", "something failed");
        assertFalse(result.isSuccess());
        assertEquals("ERR", result.getCode());
        assertEquals("something failed", result.getMsg());
    }
}
