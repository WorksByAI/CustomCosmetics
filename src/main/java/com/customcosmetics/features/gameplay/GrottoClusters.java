// SPDX-License-Identifier: BSD-3-Clause
package com.customcosmetics.features.gameplay;

import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.util.Collection;
import java.util.LinkedHashMap;

/** Incremental eight-neighbour components within the Crystal Hollows chunk grid. */
final class GrottoClusters<T> {
    interface Marker<T> { T create(int x, int y, int z, int blocks); }
    private final Marker<T> factory;
    private final Int2ObjectOpenHashMap<Node> chunks = new Int2ObjectOpenHashMap<>();
    private final LinkedHashMap<Node,T> markers = new LinkedHashMap<>();

    GrottoClusters(Marker<T> factory) { this.factory = factory; }
    Collection<T> markers() { return markers.values(); }
    void clear() { chunks.clear(); markers.clear(); }

    /** A new isolated component gets announced. Duplicates, extensions and bridges do not. */
    boolean add(int chunkX, int chunkZ, int x, int y, int z, int blocks) {
        int key = chunkX << 8 | chunkZ;
        if (chunks.containsKey(key)) return false;
        Node root = new Node(x, y, z, blocks);
        chunks.put(key, root);
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
            if (dx == 0 && dz == 0) continue;
            Node other = chunks.get(key + (dx << 8) + dz);
            if (other == null) continue;
            other = other.root();
            if (other == root) continue;
            if (other.count > root.count) {
                Node swap = root; root = other; other = swap;
            }
            other.parent = root;
            root.count += other.count;
            root.x += other.x; root.y += other.y; root.z += other.z;
            root.blocks += other.blocks;
            markers.remove(other);
        }
        // Preserve the original unweighted average of per-chunk centres.
        markers.put(root, factory.create(root.x / root.count, root.y / root.count, root.z / root.count, root.blocks));
        return root.count == 1;
    }

    private static final class Node {
        Node parent = this;
        int x, y, z, blocks, count = 1;
        Node(int x, int y, int z, int blocks) { this.x = x; this.y = y; this.z = z; this.blocks = blocks; }
        Node root() {
            Node n = this;
            while (n != n.parent) { n.parent = n.parent.parent; n = n.parent; }
            return n;
        }
    }
}
