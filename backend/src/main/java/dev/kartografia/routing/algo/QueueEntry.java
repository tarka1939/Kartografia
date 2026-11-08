package dev.kartografia.routing.algo;

import java.util.Comparator;

/**
 * Priority queue element. We never update or remove entries: when a node's distance improves we push a new entry and
 * ignore the stale ones when they come off the queue (lazy deletion, ADR-0003).
 */
record QueueEntry(int node, double key) {

    static final Comparator<QueueEntry> BY_KEY = Comparator.comparingDouble(QueueEntry::key);
}
