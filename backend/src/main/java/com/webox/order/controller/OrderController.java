package com.webox.order.controller;

import com.webox.common.api.Result;
import com.webox.config.CurrentUser;
import com.webox.order.model.CheckoutInfoDTO;
import com.webox.order.model.CreateOrderRequest;
import com.webox.order.model.OrderBO;
import com.webox.order.service.OrderService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/orders")
public class OrderController {
    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @GetMapping("/checkout-info")
    public Result<CheckoutInfoDTO> checkoutInfo(
            HttpServletRequest request,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(required = false) String meal) {
        return Result.success(orderService.getCheckoutInfo(CurrentUser.userId(request), date, meal));
    }

    @PostMapping
    public Result<OrderBO> create(HttpServletRequest request, @RequestBody CreateOrderRequest body) {
        return Result.success(orderService.createOrder(CurrentUser.userId(request), body));
    }

    @GetMapping
    public Result<List<OrderBO>> list(HttpServletRequest request) {
        return Result.success(orderService.listOrders(CurrentUser.userId(request)));
    }

    @GetMapping("/{id}")
    public Result<OrderBO> detail(HttpServletRequest request, @PathVariable Long id) {
        return Result.success(orderService.getOrder(CurrentUser.userId(request), id));
    }

    @PostMapping("/{id}/cancel")
    public Result<OrderBO> cancel(HttpServletRequest request, @PathVariable Long id) {
        return Result.success(orderService.cancelOrder(CurrentUser.userId(request), id));
    }
}
