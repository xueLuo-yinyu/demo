package com.webox.menu;

import com.webox.menu.model.StockSnapshotDTO;
import com.webox.menu.model.StockSnapshotItemDTO;
import com.webox.menu.service.MenuService;
import com.webox.menu.service.StockEventPublisher;
import org.junit.jupiter.api.Test;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class StockEventPublisherTest {
    private final LocalDate today = LocalDate.of(2026, 12, 19);
    private final StockSnapshotDTO snapshot = new StockSnapshotDTO(today,
            List.of(new StockSnapshotItemDTO(1L, 4, false, false)));

    private static class CapturingPublisher extends StockEventPublisher {
        final List<SseEmitter> emitters = new ArrayList<>();
        final List<Object> payloads = new ArrayList<>();
        SseEmitter failingEmitter;

        CapturingPublisher(MenuService menuService) {
            super(menuService, 1800);
        }

        @Override
        protected SseEmitter newEmitter() {
            SseEmitter emitter = new SseEmitter(1800_000L);
            emitters.add(emitter);
            return emitter;
        }

        @Override
        protected void sendEvent(SseEmitter emitter, String eventName, Object data) throws IOException {
            if (emitter == failingEmitter) {
                throw new IOException("broken pipe");
            }
            if ("stock".equals(eventName)) {
                payloads.add(data);
            }
        }

        @Override
        protected void sendHeartbeat(SseEmitter emitter) throws IOException {
            if (emitter == failingEmitter) {
                throw new IOException("broken pipe");
            }
        }
    }

    @Test
    void subscribeSendsInitialSnapshot() {
        MenuService menuService = mock(MenuService.class);
        when(menuService.getStockSnapshot(today)).thenReturn(snapshot);
        CapturingPublisher publisher = new CapturingPublisher(menuService);

        publisher.subscribe(today);

        assertEquals(1, publisher.payloads.size());
        assertSame(snapshot, publisher.payloads.get(0));
        publisher.shutdown();
    }

    @Test
    void publishBroadcastsToAllSubscribers() {
        MenuService menuService = mock(MenuService.class);
        when(menuService.getStockSnapshot(today)).thenReturn(snapshot);
        CapturingPublisher publisher = new CapturingPublisher(menuService);
        publisher.subscribe(today);
        publisher.subscribe(today);
        publisher.payloads.clear();

        publisher.publishSnapshot(today);

        assertEquals(2, publisher.payloads.size());
        publisher.shutdown();
    }

    @Test
    void failedEmitterIsRemovedOnPublish() {
        MenuService menuService = mock(MenuService.class);
        when(menuService.getStockSnapshot(today)).thenReturn(snapshot);
        CapturingPublisher publisher = new CapturingPublisher(menuService);
        publisher.subscribe(today);
        publisher.subscribe(today);
        publisher.payloads.clear();
        publisher.failingEmitter = publisher.emitters.get(1);

        publisher.publishSnapshot(today);
        publisher.payloads.clear();
        publisher.publishSnapshot(today);

        assertEquals(1, publisher.payloads.size());
        publisher.shutdown();
    }
}
