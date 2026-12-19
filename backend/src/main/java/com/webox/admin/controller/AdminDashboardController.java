package com.webox.admin.controller;

import com.webox.admin.model.DashboardDTO;
import com.webox.admin.service.AdminService;
import com.webox.common.api.Result;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/dashboard")
public class AdminDashboardController {
    private final AdminService adminService;

    public AdminDashboardController(AdminService adminService) {
        this.adminService = adminService;
    }

    @GetMapping
    public Result<DashboardDTO> dashboard() {
        return Result.success(adminService.dashboard());
    }
}
