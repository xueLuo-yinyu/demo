package com.webox.admin.controller;

import com.webox.admin.model.AdminDailyMenuDTO;
import com.webox.admin.model.SetDailyMenuRequest;
import com.webox.admin.service.AdminService;
import com.webox.common.api.Result;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/admin/daily-menu")
public class AdminMenuController {
    private final AdminService adminService;

    public AdminMenuController(AdminService adminService) {
        this.adminService = adminService;
    }

    @GetMapping
    public Result<AdminDailyMenuDTO> get(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return Result.success(adminService.getDailyMenu(date));
    }

    @PutMapping
    public Result<AdminDailyMenuDTO> set(@RequestBody SetDailyMenuRequest request) {
        return Result.success(adminService.setDailyMenu(request));
    }
}
