package com.webox.admin.controller;

import com.webox.admin.model.StatusUpdateRequest;
import com.webox.admin.service.AdminService;
import com.webox.common.api.Result;
import com.webox.order.model.OrderBO;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/admin/orders")
public class AdminOrderController {
    private final AdminService adminService;

    public AdminOrderController(AdminService adminService) {
        this.adminService = adminService;
    }

    @GetMapping
    public Result<List<OrderBO>> list(@RequestParam(required = false) String status,
                                      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return Result.success(adminService.listOrders(status, date));
    }

    @PatchMapping("/{id}/status")
    public Result<OrderBO> updateStatus(@PathVariable Long id, @RequestBody StatusUpdateRequest request) {
        return Result.success(adminService.updateOrderStatus(id, request.status()));
    }
}
