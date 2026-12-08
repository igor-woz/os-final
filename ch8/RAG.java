package ch8;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Resource-allocation graph.
 *   request edge     T -> R   (T is waiting for an instance of R)
 *   assignment edge  R -> T   (an instance of R is held by T)
 *   claim edge       T ..> R  (T may request R later; avoidance only)
 * Text format for edges:  "T1 -> R1"  "R1 -> T2"  "T1 .> R2"
 */
public class RAG {

    public enum Type { REQUEST, ASSIGNMENT, CLAIM }

    public static class Edge {
        final String from;
        final String to;
        Type type;

        Edge(String from, String to, Type type) {
            this.from = from;
            this.to = to;
            this.type = type;
        }

        @Override
        public String toString() {
            switch (type) {
                case REQUEST: return from + " -> " + to + "   (request)";
                case ASSIGNMENT: return from + " => " + to + "   (assignment)";
                default: return from + " .> " + to + "   (claim)";
            }
        }
    }

    final Map<String, Integer> resources = new LinkedHashMap<>();   // name -> instances
    final List<String> threads = new ArrayList<>();
    final List<Edge> edges = new ArrayList<>();

    public void addResource(String name, int instances) {
        resources.put(name, instances);
    }

    public void addThread(String name) {
        if (!threads.contains(name)) threads.add(name);
    }

    static boolean isThread(String s) {
        return s.startsWith("T") || s.startsWith("P");
    }

    /** Parses "T1 -> R1", "R1 -> T2" or "T1 .> R2". */
    public void addEdge(String text) {
        String s = text.trim();
        Type type;
        String[] parts;
        if (s.contains(".>")) {
            parts = s.split("\\.>");
            type = Type.CLAIM;
        } else if (s.contains("->")) {
            parts = s.split("->");
            type = null;
        } else if (s.contains("=>")) {
            parts = s.split("=>");
            type = null;
        } else {
            throw new IllegalArgumentException("Use 'T1 -> R1', 'R1 -> T1' or 'T1 .> R1': " + text);
        }
        String from = parts[0].trim().toUpperCase();
        String to = parts[1].trim().toUpperCase();
        if (type == null) type = isThread(from) ? Type.REQUEST : Type.ASSIGNMENT;
        String t = isThread(from) ? from : to;
        String r = isThread(from) ? to : from;
        if (!isThread(t) || isThread(r)) throw new IllegalArgumentException("An edge joins a thread and a resource: " + text);
        if (!resources.containsKey(r)) throw new IllegalArgumentException("Unknown resource " + r);
        addThread(t);
        edges.add(new Edge(from, to, type));
        if (type == Type.ASSIGNMENT && assigned(r) > resources.get(r))
            throw new IllegalArgumentException(r + " has only " + resources.get(r) + " instance(s)");
    }

    int assigned(String r) {
        int c = 0;
        for (Edge e : edges) if (e.type == Type.ASSIGNMENT && e.from.equals(r)) c++;
        return c;
    }

    public void print() {
        StringBuilder sb = new StringBuilder("Resources:");
        for (Map.Entry<String, Integer> e : resources.entrySet()) {
            sb.append("  ").append(e.getKey()).append(" (").append(e.getValue()).append(" instance")
                    .append(e.getValue() == 1 ? "" : "s").append(", ").append(e.getValue() - assigned(e.getKey()))
                    .append(" free)");
        }
        System.out.println(sb);
        for (Edge e : edges) System.out.println("  " + e);
    }

    private Map<String, List<String>> adjacency(boolean includeClaims) {
        Map<String, List<String>> adj = new HashMap<>();
        for (Edge e : edges) {
            if (e.type == Type.CLAIM && !includeClaims) continue;
            adj.computeIfAbsent(e.from, k -> new ArrayList<>()).add(e.to);
        }
        return adj;
    }

    // ---------- cycle search: DFS with WHITE / GRAY / BLACK ----------

    public List<List<String>> findCycles(boolean includeClaims) {
        Map<String, List<String>> adj = adjacency(includeClaims);
        Map<String, Integer> color = new HashMap<>();     // 0 white, 1 gray, 2 black
        List<String> path = new ArrayList<>();
        List<List<String>> cycles = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        List<String> nodes = new ArrayList<>(threads);
        nodes.addAll(resources.keySet());
        for (String u : nodes) {
            if (color.getOrDefault(u, 0) == 0) visit(u, adj, color, path, cycles, seen);
        }
        return cycles;
    }

    private void visit(String u, Map<String, List<String>> adj, Map<String, Integer> color,
                       List<String> path, List<List<String>> cycles, Set<String> seen) {
        color.put(u, 1);
        path.add(u);
        for (String v : adj.getOrDefault(u, List.of())) {
            int c = color.getOrDefault(v, 0);
            if (c == 1) {                                         // back edge closes a cycle
                List<String> cycle = new ArrayList<>(path.subList(path.indexOf(v), path.size()));
                String key = canonical(cycle);
                if (seen.add(key)) {
                    cycle.add(v);
                    cycles.add(cycle);
                }
            } else if (c == 0) {
                visit(v, adj, color, path, cycles, seen);
            }
        }
        path.remove(path.size() - 1);
        color.put(u, 2);
    }

    private static String canonical(List<String> cycle) {
        int start = 0;
        for (int i = 1; i < cycle.size(); i++) if (cycle.get(i).compareTo(cycle.get(start)) < 0) start = i;
        StringBuilder sb = new StringBuilder();
        for (int k = 0; k < cycle.size(); k++) sb.append(cycle.get((start + k) % cycle.size())).append(">");
        return sb.toString();
    }

    private boolean allSingleInstance(List<String> cycle) {
        for (String node : cycle) if (resources.containsKey(node) && resources.get(node) > 1) return false;
        return true;
    }

    /** Prints cycles and the verdict; for multi-instance cycles runs the detection algorithm. */
    public void verdict() {
        List<List<String>> cycles = findCycles(false);
        if (cycles.isEmpty()) {
            System.out.println("No cycle -> NO DEADLOCK.");
            return;
        }
        boolean single = true;
        for (List<String> c : cycles) {
            System.out.println("Cycle: " + String.join(" -> ", c));
            single &= allSingleInstance(c);
        }
        if (single) {
            System.out.println("Cycle and every resource on it has one instance -> DEADLOCK.");
            return;
        }
        System.out.println("A cycle goes through a resource with several instances -> only POSSIBLE deadlock.");
        System.out.println("Deciding with the detection algorithm on the same graph:");
        Detection d = toDetection();
        d.printTable();
        d.detect(true);
    }

    /** Turns the graph into Allocation / Request / Available matrices. */
    public Detection toDetection() {
        List<String> rs = new ArrayList<>(resources.keySet());
        int n = threads.size(), m = rs.size();
        int[][] alloc = new int[n][m];
        int[][] req = new int[n][m];
        int[] avail = new int[m];
        for (int j = 0; j < m; j++) avail[j] = resources.get(rs.get(j));
        for (Edge e : edges) {
            if (e.type == Type.ASSIGNMENT) {
                int j = rs.indexOf(e.from);
                alloc[threads.indexOf(e.to)][j]++;
                avail[j]--;
            } else if (e.type == Type.REQUEST) {
                req[threads.indexOf(e.from)][rs.indexOf(e.to)]++;
            }
        }
        return new Detection(rs.toArray(new String[0]), threads.toArray(new String[0]), avail, alloc, req);
    }

    // ---------- wait-for graph ----------

    /** Ti -> Tj when Ti requests a resource that Tj holds (single-instance resources). */
    public void waitForGraph() {
        Map<String, List<String>> wf = new LinkedHashMap<>();
        for (Edge req : edges) {
            if (req.type != Type.REQUEST) continue;
            for (Edge as : edges) {
                if (as.type == Type.ASSIGNMENT && as.from.equals(req.to)) {
                    wf.computeIfAbsent(req.from, k -> new ArrayList<>()).add(as.to);
                    System.out.println("  " + req.from + " -> " + as.to + "   (" + req.from + " wants " + req.to
                            + ", held by " + as.to + ")");
                }
            }
        }
        RAG g = new RAG();
        for (String t : threads) g.addThread(t);
        // reuse the DFS: treat thread-to-thread edges as plain edges
        for (Map.Entry<String, List<String>> e : wf.entrySet())
            for (String to : e.getValue()) g.edges.add(new Edge(e.getKey(), to, Type.REQUEST));
        List<List<String>> cycles = g.findCycles(false);
        if (cycles.isEmpty()) System.out.println("Wait-for graph has no cycle -> no deadlock.");
        for (List<String> c : cycles) System.out.println("Wait-for cycle: " + String.join(" -> ", c) + "  -> DEADLOCK");
    }

    // ---------- avoidance with claim edges (single instance) ----------

    public boolean requestWithAvoidance(String t, String r) {
        t = t.toUpperCase();
        r = r.toUpperCase();
        Edge claim = null;
        for (Edge e : edges) if (e.type == Type.CLAIM && e.from.equals(t) && e.to.equals(r)) claim = e;
        if (claim == null) {
            System.out.println("ERROR: " + t + " has no claim edge to " + r + " (must be declared in advance)");
            return false;
        }
        if (assigned(r) >= resources.get(r)) {
            System.out.println(r + " is not free -> " + t + " waits (claim becomes a request edge)");
            claim.type = Type.REQUEST;
            return false;
        }
        edges.remove(claim);
        Edge as = new Edge(r, t, Type.ASSIGNMENT);
        edges.add(as);
        List<List<String>> cycles = findCycles(true);
        if (!cycles.isEmpty()) {
            System.out.println("Granting would create the cycle " + String.join(" -> ", cycles.get(0))
                    + " (claim edges count)");
            edges.remove(as);
            edges.add(claim);
            System.out.println("=> DENIED: unsafe. " + t + " must wait even though " + r + " is free.");
            return false;
        }
        System.out.println("=> GRANTED: no cycle, still safe. " + r + " => " + t);
        return true;
    }

    public void release(String t, String r) {
        t = t.toUpperCase();
        r = r.toUpperCase();
        for (Edge e : edges) {
            if (e.type == Type.ASSIGNMENT && e.from.equals(r) && e.to.equals(t)) {
                edges.remove(e);
                edges.add(new Edge(t, r, Type.CLAIM));      // assignment reverts to a claim edge
                System.out.println(t + " released " + r + " (edge back to claim " + t + " .> " + r + ")");
                return;
            }
        }
        System.out.println(t + " does not hold " + r);
    }
}
