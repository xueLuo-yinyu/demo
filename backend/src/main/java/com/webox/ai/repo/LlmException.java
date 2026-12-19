package com.webox.ai.repo;

public class LlmException extends RuntimeException {
    private final String code;

    public LlmException(String code, String message) {
        super(message);
        this.code = code;
    }

    public String getCode() {
        return code;
    }
}
