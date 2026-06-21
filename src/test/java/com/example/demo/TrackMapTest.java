package com.example.demo;

import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TrackMapTest {

    @Test
    void requestNextBatchInvokesHandler() {
        TrackMap map = new TrackMap();
        AtomicInteger calls = new AtomicInteger();
        map.setNextBatchHandler(calls::incrementAndGet);

        map.requestNextBatch();
        map.requestNextBatch();

        assertEquals(2, calls.get());
    }

    @Test
    void requestNextBatchWithNoHandlerDoesNotThrow() {
        new TrackMap().requestNextBatch();
    }
}
