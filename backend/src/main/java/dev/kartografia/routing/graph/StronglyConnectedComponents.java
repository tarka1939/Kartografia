package dev.kartografia.routing.graph;

import java.util.Arrays;

/**
 * Strongly connected components of a {@link RoutingGraph}: two nodes share a component exactly when each can reach the other.
 * Tarjan's algorithm with an explicit stack instead of recursion, because a city graph has long chains of nodes and a recursive
 * version would overflow the Java stack.
 */
public final class StronglyConnectedComponents {

    private StronglyConnectedComponents() {
    }

    /** Component id (0..k-1) of every node. */
    public static int[] componentIds(RoutingGraph g) {
        int n = g.nodeCount();
        int[] order = new int[n];     // discovery number, -1 = not visited yet
        int[] low = new int[n];       // smallest discovery number reachable from the node's subtree via the stack
        boolean[] onStack = new boolean[n];
        int[] comp = new int[n];
        Arrays.fill(order, -1);
        Arrays.fill(comp, -1);

        int[] stack = new int[n];     // Tarjan stack: nodes visited but not yet assigned to a component
        int sp = 0;
        int[] callNode = new int[n];  // explicit recursion stack: node being expanded ...
        int[] callArc = new int[n];   // ... and the next outgoing arc to look at
        int cp = 0;
        int counter = 0;
        int components = 0;

        for (int root = 0; root < n; root++) {
            if (order[root] != -1) continue;
            order[root] = low[root] = counter++;
            stack[sp++] = root;
            onStack[root] = true;
            callNode[cp] = root;
            callArc[cp++] = g.outBegin(root);

            while (cp > 0) {
                int v = callNode[cp - 1];
                if (callArc[cp - 1] < g.outEnd(v)) {
                    int w = g.head(callArc[cp - 1]++);
                    if (order[w] == -1) {
                        order[w] = low[w] = counter++;
                        stack[sp++] = w;
                        onStack[w] = true;
                        callNode[cp] = w;
                        callArc[cp++] = g.outBegin(w);
                    } else if (onStack[w]) {
                        low[v] = Math.min(low[v], order[w]);
                    }
                } else {
                    if (low[v] == order[v]) { // v is the root of a component: pop everything above it
                        int w;
                        do {
                            w = stack[--sp];
                            onStack[w] = false;
                            comp[w] = components;
                        } while (w != v);
                        components++;
                    }
                    cp--;
                    if (cp > 0) {
                        int parent = callNode[cp - 1];
                        low[parent] = Math.min(low[parent], low[v]);
                    }
                }
            }
        }
        return comp;
    }

    /** Number of nodes in each component, indexed by component id. */
    public static int[] sizes(int[] componentIds) {
        int max = -1;
        for (int c : componentIds) max = Math.max(max, c);
        int[] sizes = new int[max + 1];
        for (int c : componentIds) sizes[c]++;
        return sizes;
    }

    /** Id of the biggest component (the lowest id wins a tie), or -1 for an empty graph. */
    public static int largestId(int[] componentIds) {
        int[] sizes = sizes(componentIds);
        int best = -1;
        for (int c = 0; c < sizes.length; c++) if (best == -1 || sizes[c] > sizes[best]) best = c;
        return best;
    }
}
