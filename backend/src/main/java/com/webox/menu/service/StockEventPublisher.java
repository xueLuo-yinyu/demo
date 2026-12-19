package com.webox.menu.service;

import com.webox.common.constant.StockRules;
import com.webox.menu.model.DailyMenuRowDO;
import com.webox.menu.model.StockSnapshotDTO;
import com.webox.menu.model.StockSnapshotItemDTO;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArraySet;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

@Service
public class StockEventPublisher {
    private static final Logger log = LoggerFactory.getLogger(StockEventPublisher.class);
    private static final long HEARTBEAT_INTERVAL_SECONDS = 15;

    private final MenuService menuService;
    private final long timeoutMillis;
    private final Map<LocalDate, Set<SseEmitter>> emittersByDate = new ConcurrentHashMap<>();
    private final ScheduledExecutorService heartbeatScheduler = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "stock-sse-heartbeat");
        t.setDaemon(true);
        return t;
    });

    public StockEventPublisher(MenuService menuService,
                               @Value("${webox.stock-stream-timeout-seconds:1800}") long timeoutSeconds) {
        this.menuService = menuService;
        this.timeoutMillis = timeoutSeconds * 1000L;
        heartbeatScheduler.scheduleAtFixedRate(this::sendHeartbeats,
                HEARTBEAT_INTERVAL_SECONDS, HEARTBEAT_INTERVAL_SECONDS, TimeUnit.SECONDS);
    }

    public SseEmitter subscribe(LocalDate date) {
        SseEmitter emitter = newEmitter();
        emittersByDate.computeIfAbsent(date, d -> new CopyOnWriteArraySet<>()).add(emitter);
        Runnable cleanup = () -> removeEmitter(date, emitter);
        emitter.onCompletion(cleanup);
        emitter.onTimeout(cleanup);
        emitter.onError(e -> cleanup.run());
        try {
            sendEvent(emitter, "stock", menuService.getStockSnapshot(date));
        } catch (Exception e) {
            cleanup.run();
            log.debug("Failed to send initial stock snapshot for {}", date, e);
            try {
                emitter.completeWithError(e);
            } catch (Exception ignored) {
                // connection already closed
            }
        }
        return emitter;
    }

    public void publishSnapshot(LocalDate date) {
        Set<SseEmitter> emitters = emittersByDate.get(date);
        if (emitters == null || emitters.isEmpty()) {
            return;
        }
        StockSnapshotDTO snapshot;
        try {
            snapshot = menuService.getStockSnapshot(date);
        } catch (RuntimeException e) {
            log.warn("Failed to build stock snapshot for {}: {}", date, e.getMessage());
            return;
        }
        for (SseEmitter emitter : emitters) {
            try {
                sendEvent(emitter, "stock", snapshot);
            } catch (Exception e) {
                removeEmitter(date, emitter);
                try {
                    emitter.completeWithError(e);
                } catch (Exception ignored) {
                    // connection already closed
                }
            }
        }
    }

    protected SseEmitter newEmitter() {
        return new SseEmitter(timeoutMillis);
    }

    protected void sendEvent(SseEmitter emitter, String eventName, Object data) throws IOException {
        emitter.send(SseEmitter.event().name(eventName).data(data));
    }

    protected void sendHeartbeat(SseEmitter emitter) throws IOException {
        emitter.send(SseEmitter.event().comment("ping"));
    }

    private void sendHeartbeats() {
        for (Map.Entry<LocalDate, Set<SseEmitter>> entry : emittersByDate.entrySet()) {
            for (SseEmitter emitter : entry.getValue()) {
                try {
                    sendHeartbeat(emitter);
                } catch (Exception e) {
                    removeEmitter(entry.getKey(), emitter);
                    try {
                        emitter.completeWithError(e);
                    } catch (Exception ignored) {
                        // connection already closed
                    }
                }
            }
        }
    }

    private void removeEmitter(LocalDate date, SseEmitter emitter) {
        Set<SseEmitter> emitters = emittersByDate.get(date);
        if (emitters != null) {
            emitters.remove(emitter);
            if (emitters.isEmpty()) {
                emittersByDate.remove(date, emitters);
            }
        }
    }

    @PreDestroy
    public void shutdown() {
        heartbeatScheduler.shutdownNow();
        emittersByDate.clear();
    }
}
