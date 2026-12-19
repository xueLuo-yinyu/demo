package com.webox.admin.controller;

import com.webox.admin.model.AdminDishDTO;
import com.webox.admin.model.DishSaveRequest;
import com.webox.admin.model.ShelfUpdateRequest;
import com.webox.admin.service.AdminService;
import com.webox.common.api.Result;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/dishes")
public class AdminDishController {
    private final AdminService adminService;

    public AdminDishController(AdminService adminService) {
        this.adminService = adminService;
    }

    @GetMapping
    public Result<List<AdminDishDTO>> list(@RequestParam(required = false) String keyword,
                                           @RequestParam(required = false) String category) {
        return Result.success(adminService.listDishes(keyword, category));
    }

    @PostMapping
    public Result<AdminDishDTO> create(@RequestBody DishSaveRequest request) {
        return Result.success(adminService.createDish(request));
    }

    @PutMapping("/{id}")
    public Result<AdminDishDTO> update(@PathVariable Long id, @RequestBody DishSaveRequest request) {
        return Result.success(adminService.updateDish(id, request));
    }

    @PatchMapping("/{id}/shelf")
    public Result<AdminDishDTO> setOnShelf(@PathVariable Long id, @RequestBody ShelfUpdateRequest request) {
        return Result.success(adminService.setOnShelf(id, Boolean.TRUE.equals(request.onShelf())));
    }

    @PostMapping("/upload-image")
    public Result<Map<String, String>> uploadImage(@RequestParam("file") MultipartFile file) {
        return Result.success(Map.of("url", adminService.uploadImage(file)));
    }
}
