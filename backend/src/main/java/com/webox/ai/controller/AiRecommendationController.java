package com.webox.ai.controller;

import com.webox.ai.model.AiRecommendationRequest;
import com.webox.ai.service.AiRecommendationService;
import com.webox.config.CurrentUser;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
@RequestMapping("/api/menu/ai")
public class AiRecommendationController {
    private final AiRecommendationService aiRecommendationService;

    public AiRecommendationController(AiRecommendationService aiRecommendationService) {
        this.aiRecommendationService = aiRecommendationService;
    }

    @PostMapping(value = "/recommendations", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter recommendations(HttpServletRequest request,
                                      @RequestBody(required = false) AiRecommendationRequest body) {
        return aiRecommendationService.recommend(CurrentUser.userId(request), body == null ? null : body.query());
    }
}
