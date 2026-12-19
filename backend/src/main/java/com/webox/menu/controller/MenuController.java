package com.webox.menu.controller;

import com.webox.common.api.Result;
import com.webox.config.CurrentUser;
import com.webox.menu.model.DishDetailDTO;
import com.webox.menu.model.MenuResponse;
import com.webox.menu.service.MenuService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/menu")
public class MenuController {
    private final MenuService menuService;

    public MenuController(MenuService menuService) {
        this.menuService = menuService;
    }

    @GetMapping
    public Result<MenuResponse> getDailyMenu(
            HttpServletRequest request,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(required = false) List<String> categories,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false, defaultValue = "false") boolean recommended) {
        return Result.success(menuService.getDailyMenu(date, categories, keyword, recommended, CurrentUser.userId(request)));
    }

    @GetMapping("/dishes/{id}")
    public Result<DishDetailDTO> getDishDetail(@PathVariable Long id) {
        return Result.success(menuService.getDishDetail(id));
    }
}
