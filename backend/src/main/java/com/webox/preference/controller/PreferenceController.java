package com.webox.preference.controller;

import com.webox.common.api.Result;
import com.webox.config.CurrentUser;
import com.webox.preference.model.PreferenceDTO;
import com.webox.preference.model.PreferenceRequest;
import com.webox.preference.service.PreferenceService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/preferences")
public class PreferenceController {
    private final PreferenceService preferenceService;

    public PreferenceController(PreferenceService preferenceService) {
        this.preferenceService = preferenceService;
    }

    @GetMapping
    public Result<PreferenceDTO> get(HttpServletRequest request) {
        return Result.success(preferenceService.get(CurrentUser.userId(request)));
    }

    @PutMapping
    public Result<PreferenceDTO> save(HttpServletRequest request, @RequestBody PreferenceRequest body) {
        return Result.success(preferenceService.save(CurrentUser.userId(request), body));
    }
}
