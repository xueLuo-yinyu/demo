package com.webox.ai.repo;

import com.webox.ai.model.LlmMessage;

import java.util.List;
import java.util.function.Consumer;

public interface LlmRepo {
    void streamChat(List<LlmMessage> messages, Consumer<String> onDelta);
}
