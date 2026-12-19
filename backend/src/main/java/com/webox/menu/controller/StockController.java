package com.webox.menu.controller;

import com.webox.menu.service.StockEventPublisher;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.time.Clock;
import java.time.LocalDate;

@RestController
@RequestMapping("/api/menu/stock")
public class StockController {
    private final StockEventPublisher stockEventPublisher;
    private final Clock clock;

    public StockController(StockEventPublisher stockEventPublisher, Clock clock) {
        this.stockEventPublisher = stockEventPublisher;
        this.clock = clock;
    }

    @GetMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream(@RequestParam(required = false)
                             @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        LocalDate target = date == null ? LocalDate.now(clock) : date;
        return stockEventPublisher.subscribe(target);
    }
}
