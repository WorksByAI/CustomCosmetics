// SPDX-License-Identifier: BSD-3-Clause
package com.customcosmetics.features.gameplay;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class GrottoClustersTest {
    record Marker(int x, int y, int z, int blocks) {}

    @Test void incrementalGroupsMatchFullFloodFillAfterEveryInsertion() {
        var clusters = new GrottoClusters<Marker>(Marker::new);
        var order = new ArrayList<Integer>();
        for (int x = 12; x < 22; x++)
            for (int z = 12; z < 22; z++) order.add(x << 8 | z);
        Collections.shuffle(order, new Random(17));
        var known = new HashMap<Integer,Marker>();
        for (int key : order) {
            int x = key >> 8, z = key & 255;
            var chunk = new Marker(x * 16 + 3, 45 + key % 35, z * 16 + 9, 1 + key % 23);
            boolean isolated = true;
            for (int dx=-1; dx<=1; dx++) for (int dz=-1; dz<=1; dz++)
                if (known.containsKey(key + dx * 256 + dz)) isolated = false;
            assertEquals(isolated, clusters.add(x,z,chunk.x,chunk.y,chunk.z,chunk.blocks));
            known.put(key,chunk);
            var expected = floodFill(known);
            assertEquals(expected.size(), clusters.markers().size());
            assertTrue(clusters.markers().containsAll(expected));
            assertFalse(clusters.add(x,z,0,0,0,99));
        }
        clusters.clear();
        assertTrue(clusters.markers().isEmpty());
        assertTrue(clusters.add(12,12,1,2,3,4));
        assertEquals(List.of(new Marker(1,2,3,4)), List.copyOf(clusters.markers()));
    }

    @Test void discoveryOnlyRebuildsTheAffectedMarker() {
        int[] calls = {0};
        var groups = new GrottoClusters<Marker>((x,y,z,n) -> { calls[0]++; return new Marker(x,y,z,n); });
        for (int x = 12; x <= 51; x += 2) for (int z = 12; z <= 51; z += 2)
            assertTrue(groups.add(x,z,x * 16,50,z * 16,1));
        assertEquals(400, groups.markers().size());
        assertEquals(400, calls[0]);
        assertFalse(groups.add(13,13,208,50,208,2));
        assertEquals(397, groups.markers().size());
        assertEquals(401, calls[0]);
    }

    private static List<Marker> floodFill(Map<Integer,Marker> chunks) {
        var remaining = new HashSet<>(chunks.keySet());
        var markers = new ArrayList<Marker>();
        while (!remaining.isEmpty()) {
            var queue = new ArrayDeque<Integer>();
            queue.add(remaining.iterator().next());
            int x=0,y=0,z=0,blocks=0,count=0;
            while (!queue.isEmpty()) {
                int key = queue.removeFirst();
                if (!remaining.remove(key)) continue;
                var chunk = chunks.get(key);
                x+=chunk.x; y+=chunk.y; z+=chunk.z; blocks+=chunk.blocks; count++;
                for(int dx=-1;dx<=1;dx++) for(int dz=-1;dz<=1;dz++) {
                    int neighbor = key + dx * 256 + dz;
                    if (remaining.contains(neighbor)) queue.add(neighbor);
                }
            }
            markers.add(new Marker(x/count,y/count,z/count,blocks));
        }
        return markers;
    }
}
