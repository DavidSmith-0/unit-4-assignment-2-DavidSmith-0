import java.io.*;
import java.nio.file.*;
import java.util.*;

/**
 * CaveExplorer
 * - Reads a 2D cave layout from a file.
 * - Iterative DFS with a stack to handle branching and dead ends.
 * - getPath() returns only the correct path (no dead ends) as a string of moves.
 * - main() runs 4 test caves, prints start layout, final layout (path only), and path string.
 *
 * Cave legend:
 *   R = rock/wall
 *   . = open
 *   S = start (exactly one)
 *   M = mirror pool (goal, at least 0 or 1)
 *
 * File format:
 *   First line: rows cols
 *   Then rows lines of cave chars
 */
public class CaveExplorer {

    // Grid and bookkeeping
    private final char[][] grid;
    private final int rows, cols;
    private int sRow = -1, sCol = -1;
    private int mRow = -1, mCol = -1;

    // After solve():
    private boolean solved = false;
    private Map<Point, Point> parent = new HashMap<>(); // child -> parent
    private Point goal = null;

    // Move order (change to vary path preference)
    private static final int[] DR = {-1, 0, 1, 0};  // N, E, S, W
    private static final int[] DC = { 0, 1, 0,-1};
    private static final char[] DIR = {'N','E','S','W'};

    // ----- Public API -----

    /** Build a CaveExplorer from a file on disk. */
    public static CaveExplorer fromFile(String filename) throws IOException {
        List<String> lines = Files.readAllLines(Paths.get(filename));
        if (lines.isEmpty()) throw new IOException("Empty cave file: " + filename);

        String[] rc = lines.get(0).trim().split("\\s+");
        int r = Integer.parseInt(rc[0]);
        int c = Integer.parseInt(rc[1]);
        if (lines.size() < r + 1) throw new IOException("Not enough lines for grid in: " + filename);

        char[][] g = new char[r][c];
        for (int i = 0; i < r; i++) {
            String line = lines.get(i + 1);
            if (line.length() != c) throw new IOException("Line " + (i+2) + " width != cols");
            g[i] = line.toCharArray();
        }
        return new CaveExplorer(g);
    }

    /** Solve this cave using an explicit stack (iterative DFS). */
    public boolean solve() {
        solved = false;
        parent.clear();
        goal = null;

        if (sRow < 0) return false; // no start
        boolean[][] visited = new boolean[rows][cols];

        Deque<Point> stack = new ArrayDeque<>();
        Point start = new Point(sRow, sCol);
        stack.push(start);
        visited[sRow][sCol] = true;
        parent.put(start, null);

        while (!stack.isEmpty()) {
            Point cur = stack.pop();
            if (isMirror(cur.r, cur.c)) {
                solved = true;
                goal = cur;
                break;
            }
            // Explore neighbors in NESW order
            for (int k = 0; k < 4; k++) {
                int nr = cur.r + DR[k], nc = cur.c + DC[k];
                if (inBounds(nr, nc) && !visited[nr][nc] && isPassable(nr, nc)) {
                    Point nxt = new Point(nr, nc);
                    visited[nr][nc] = true;
                    parent.put(nxt, cur); // record tree edge
                    stack.push(nxt);
                }
            }
        }
        return solved;
    }

    /**
     * Return ONLY the path from S to M, no dead ends.
     * If solved, returns a compact string like "E,E,E,S,S,W" (or "" if S==M).
     * If not solved or no path, returns "".
     */
    public String getPath() {
        if (!solved || goal == null) return "";
        // Reconstruct node sequence S -> M
        List<Point> seq = new ArrayList<>();
        for (Point p = goal; p != null; p = parent.get(p)) seq.add(p);
        Collections.reverse(seq);

        // Convert node sequence to direction sequence
        List<String> moves = new ArrayList<>();
        for (int i = 1; i < seq.size(); i++) {
            Point a = seq.get(i-1), b = seq.get(i);
            moves.add(dirBetween(a, b));
        }
        return String.join(",", moves);
    }

    /** Print the starting layout exactly as read. */
    public void printStartLayout() {
        printGrid(grid);
    }

    /** Print the final layout with ONLY the successful path marked with 'o'. */
    public void printFinalLayoutWithPath() {
        char[][] copy = deepCopy(grid);
        if (solved && goal != null) {
            // reconstruct and overlay 'o'
            List<Point> seq = new ArrayList<>();
            for (Point p = goal; p != null; p = parent.get(p)) seq.add(p);
            for (Point p : seq) {
                if (!isStart(p.r,p.c) && !isMirror(p.r,p.c)) {
                    copy[p.r][p.c] = 'o';
                }
            }
        }
        printGrid(copy);
    }

    // ----- Constructors / helpers -----

    public CaveExplorer(char[][] g) {
        this.rows = g.length;
        this.cols = g[0].length;
        this.grid = new char[rows][cols];
        for (int i = 0; i < rows; i++) {
            if (g[i].length != cols) throw new IllegalArgumentException("Jagged grid");
            for (int j = 0; j < cols; j++) {
                char ch = g[i][j];
                grid[i][j] = ch;
                if (ch == 'S') { sRow = i; sCol = j; }
                if (ch == 'M') { mRow = i; mCol = j; }
            }
        }
    }

    private boolean inBounds(int r, int c) { return r>=0 && r<rows && c>=0 && c<cols; }
    private boolean isRock(int r, int c)   { return grid[r][c] == 'R'; }
    private boolean isStart(int r, int c)  { return grid[r][c] == 'S'; }
    private boolean isMirror(int r, int c) { return grid[r][c] == 'M'; }
    private boolean isPassable(int r, int c) { return !isRock(r,c); }

    private String dirBetween(Point a, Point b) {
        if (b.r == a.r - 1 && b.c == a.c) return "N";
        if (b.r == a.r + 1 && b.c == a.c) return "S";
        if (b.r == a.r && b.c == a.c + 1) return "E";
        if (b.r == a.r && b.c == a.c - 1) return "W";
        return "?";
    }

    private static char[][] deepCopy(char[][] src) {
        char[][] out = new char[src.length][];
        for (int i = 0; i < src.length; i++) out[i] = Arrays.copyOf(src[i], src[i].length);
        return out;
    }

    private void printGrid(char[][] g) {
        for (int i = 0; i < g.length; i++) {
            for (int j = 0; j < g[i].length; j++) System.out.print(g[i][j]);
            System.out.println();
        }
    }

    private static final class Point {
        final int r, c;
        Point(int r, int c) { this.r = r; this.c = c; }
        @Override public boolean equals(Object o) {
            if (!(o instanceof Point)) return false;
            Point p = (Point)o; return r==p.r && c==p.c;
        }
        @Override public int hashCode() { return Objects.hash(r,c); }
        @Override public String toString(){ return "("+r+","+c+")"; }
    }

    // ----- main: required tests -----
    public static void main(String[] args) throws Exception {
        String[] files = {"cave1.txt", "cave2.txt", "cave3.txt", "cave4.txt"};
        System.out.println("CaveExplorer — Unit 4 Assignment 2\n");

        for (String f : files) {
            System.out.println("==== " + f + " ====");
            CaveExplorer ce = CaveExplorer.fromFile(f);

            System.out.println("-- Start Layout --");
            ce.printStartLayout();

            boolean ok = ce.solve();
            System.out.println("\nSolved? " + ok);

            System.out.println("-- Final Layout (path only) --");
            ce.printFinalLayoutWithPath();

            System.out.println("Path: " + ce.getPath()); // empty if none
            System.out.println();
        }
    }
}
