package com.ruskserver.moveearth_addtional.flight;

import java.util.Arrays;

/** DFS subtree intervals and bridges of an undirected hull graph. No recursion on long beams. */
final class FlightSupportTree {
    final int[] order, start, end, parent;
    final boolean[] bridge;

    FlightSupportTree(int[][] links) {
        int n = links.length;
        order = new int[n];
        start = new int[n];
        end = new int[n];
        parent = new int[n];
        bridge = new boolean[n];
        int[] next = new int[n], low = new int[n];
        Arrays.fill(start, -1);
        Arrays.fill(parent, -1);
        int count = 0;
        for (int root = 0; root < n; root++) {
            if (start[root] >= 0) continue;
            int node = root;
            order[count] = node;
            start[node] = low[node] = count++;
            while (node >= 0) {
                if (next[node] < links[node].length) {
                    int other = links[node][next[node]++];
                    if (other == parent[node]) continue;
                    if (start[other] >= 0) {
                        low[node] = Math.min(low[node], start[other]);
                    } else {
                        parent[other] = node;
                        node = other;
                        order[count] = node;
                        start[node] = low[node] = count++;
                    }
                } else {
                    end[node] = count;
                    int ancestor = parent[node];
                    if (ancestor >= 0) {
                        bridge[node] = low[node] > start[ancestor];
                        low[ancestor] = Math.min(low[ancestor], low[node]);
                    }
                    node = ancestor;
                }
            }
        }
    }
}
