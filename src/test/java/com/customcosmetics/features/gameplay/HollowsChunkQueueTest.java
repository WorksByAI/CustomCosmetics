package com.customcosmetics.features.gameplay;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class HollowsChunkQueueTest {
    @Test void initialSweepAndRepeatedLoadEventsVisitEachChunkOnceAcrossBothViews() {
        var queue = new HollowsChunkQueue();
        for (int pass = 0; pass < 2; pass++) {
            for (int x = 12; x <= 51; x++)
                for (int z = 12; z <= 51; z++) queue.offer(x, z);
        }
        int visited = 0;
        while (!queue.isEmpty()) {
            int key = queue.next();
            queue.offer(key >> 8, key & 255);
            visited++;
            assertTrue(visited <= 1600);
        }
        assertEquals(1600, visited);
        queue.offer(12, 12);
        queue.offer(11, 12);
        assertTrue(queue.isEmpty());
        queue.clear();
        queue.offer(12, 12);
        int key = queue.next();
        queue.unloadedBeforeScan(key);
        queue.offer(12, 12);
        assertEquals(key, queue.next());
        assertTrue(queue.isEmpty());
    }
}
