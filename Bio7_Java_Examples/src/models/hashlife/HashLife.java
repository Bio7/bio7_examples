 package models.hashlife;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import org.eclipse.swt.SWT;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Event;
import org.eclipse.swt.widgets.Listener;

import ij.IJ;
import ij.ImagePlus;
import ij.gui.ImageCanvas;
import ij.process.ByteProcessor;
import ij.process.LUT;

/*
 * HashLife (Bill Gosper, 1984): the Game of Life on an unbounded plane, shown as an infinite
 * canvas in SWTImageJ: the image is the view, only the visible part is drawn, at any zoom.
 *
 * ------------------------------------------------------------------ for beginners
 *
 * The Game of Life (John Conway, 1970): a grid of cells, each alive or dead. In each generation
 * every cell counts its 8 neighbours:
 *   - a dead cell with exactly 3 living neighbours is born,
 *   - a living cell with 2 or 3 living neighbours survives, all others die.
 * From these two rules come gliders (shapes which move), guns (which make gliders), and patterns
 * which grow forever (see Patterns.java).
 *
 * The simple way: an array of cells, every cell checked in every generation. That needs a fixed
 * size and becomes slow for large patterns. HashLife has no fixed size and no array. How to read
 * this file, from top to bottom:
 *
 *   1. Node (the quadtree): the plane is cut into squares. A square of 4 x 4 cells is made of
 *      4 squares of 2 x 2 cells (north west, north east, south west, south east), each of those
 *      of 4 single cells, and so on upwards: 8 x 8, 16 x 16 ... The "level" says the size: a
 *      square of level k is 2^k x 2^k cells (level 0: one cell).
 *
 *   2. join (no copies): before a new square is made, a table (the HashMap nodes) is asked if an
 *      equal square exists already; then that one is used. An empty square of a billion cells
 *      is stored once, a thousand equal gliders are one glider. That is the "Hash" in HashLife.
 *
 *   3. future (memory of results): the most important method. It computes what a square looks
 *      like later and stores the answer in the square (Node.future). When the same square appears
 *      again (anywhere, at any time), the answer is already there. For repeating patterns (guns,
 *      gliders, empty space) almost everything is found in this memory: billions of generations
 *      become possible.
 *
 *   4. step and load (the universe): root is the largest square, the whole universe. step makes
 *      it larger when the pattern grows to its border, then asks future for the next generations.
 *
 *   5. View (the picture): a second thread runs the simulation; the squares which are visible are
 *      drawn into the pixels of an ImageJ image. A square smaller than a pixel is not looked into:
 *      its number of living cells (population) gives the brightness of the pixel.
 *
 * Tips: change PATTERN below, look at Patterns.java (the shapes, written as text), press + to see
 * how fast the memory makes the simulation (the step time in the status line hardly changes).
 *
 * ------------------------------------------------------------------ in short
 *
 * The idea:
 *   1. The universe is a quadtree: a node of level k is a square of 2^k x 2^k
 *      cells made of 4 nodes of level k-1 (NW, NE, SW, SE); level 0 is one cell.
 *   2. Equal squares are the same node (hash consing): a glider stream or an
 *      empty region of any size exists only once in memory.
 *   3. Each node remembers its future: the center half of the square after 2^j
 *      generations (computed recursively from 9 overlapping sub squares and then
 *      cached). Repeated structures are computed only once: the time per jump
 *      grows with the complexity of the pattern, not with its size or age.
 *
 * The view draws the quadtree directly into the pixels of the image: squares outside the view
 * are skipped, a square smaller than a pixel becomes one pixel (brighter: more living cells). The
 * plane is 2^60 cells wide. The image fills the whole canvas (the tab in Bio7) and takes its size
 * when the canvas is resized. On this image the mouse and the keys move and zoom the view (not
 * the image, as ImageJ would); other images are not affected.
 *
 *   Mouse: drag to move, wheel to zoom (at the mouse)
 *   Keys:  Space    run / pause            N         one step (paused)
 *          + / -    faster / slower: 1, 2, 4, 8 ... generations per frame
 *          F        fit the whole pattern  R         restart (random patterns: new)
 *          P / O    next / previous pattern (see Patterns: giant gliders, guns, fleets, soups ...)
 *          C        follow the pattern (a flying giant glider stays in the middle) on / off
 *          Arrows   move                   1         1 cell = 1 pixel
 *
 * The start: PATTERN (a name of Patterns.ALL) or an .rle file of LifeWiki (RLE_FILE,
 * https://conwaylife.com/wiki). Close the image to stop.
 */
public class HashLife {

	static final String PATTERN = "Random soup"; // the start: one of the names in Patterns.ALL (P / O: the next / previous)
	static final String RLE_FILE = null; // or the path of an .rle file, e.g. "/Users/me/Downloads/breeder1.rle"
	static final int FRAME_MS = 30; // at most one frame per 30 ms
	static final int MAX_NODES = 4_000_000; // the cache is rebuilt above this number of nodes (memory)

	// ---------------------------------------------------------------- the quadtree

	/**
	 * A square of 2^level x 2^level cells: 4 children (or one cell), shared by all equal squares.
	 *
	 * <pre>
	 *   +----+----+
	 *   | nw | ne |    each child is a square of half the size (level - 1)
	 *   +----+----+
	 *   | sw | se |
	 *   +----+----+
	 * </pre>
	 *
	 * The fields are final (never changed): this is why a square can be shared by many places.
	 */
	public static final class Node {
		final Node nw, ne, sw, se;
		final int level;
		final long population; // the number of living cells in the square
		final int hash; // for the HashMap nodes: computed from the 4 children
		Node[] future; // future[j]: the center half after 2^j generations (cached)

		Node(Node nw, Node ne, Node sw, Node se) {
			this.nw = nw;
			this.ne = ne;
			this.sw = sw;
			this.se = se;
			this.level = nw.level + 1;
			this.population = nw.population + ne.population + sw.population + se.population;
			this.hash = ((System.identityHashCode(nw) * 31 + System.identityHashCode(ne)) * 31 + System.identityHashCode(sw)) * 31
					+ System.identityHashCode(se);
		}

		Node(boolean alive) { // a cell
			nw = ne = sw = se = null;
			level = 0;
			population = alive ? 1 : 0;
			hash = alive ? 1 : 0;
		}

		@Override
		public int hashCode() {
			return hash;
		}

		@Override
		public boolean equals(Object o) {
			/* The children are unique: equal squares have the same children (identity); cells are unique */
			if (level == 0) {
				return this == o;
			}
			return o instanceof Node n && n.level == level && n.nw == nw && n.ne == ne && n.sw == sw && n.se == se;
		}
	}

	static final Node DEAD = new Node(false), ALIVE = new Node(true);

	Map<Node, Node> nodes = new HashMap<>(); // all nodes: each square only once
	List<Node> empty = new ArrayList<>(List.of(DEAD)); // the empty square of each level

	/**
	 * The unique node of 4 children: if an equal square exists already, that one is returned (and
	 * the new one forgotten). So "equal" squares are always the same object.
	 */
	Node join(Node nw, Node ne, Node sw, Node se) {
		Node n = new Node(nw, ne, sw, se);
		Node existing = nodes.putIfAbsent(n, n);
		return existing != null ? existing : n;
	}

	/** The empty square of a level (built once: each is 4 empty squares of the level below). */
	Node empty(int level) {
		while (empty.size() <= level) {
			Node e = empty.get(empty.size() - 1);
			empty.add(join(e, e, e, e));
		}
		return empty.get(level);
	}

	/** The node in the middle of an empty node twice as large (the same center). */
	Node expand(Node m) {
		Node e = empty(m.level - 1);
		return join(join(e, e, e, m.nw), join(e, e, m.ne, e), join(e, m.sw, e, e), join(m.se, e, e, e));
	}

	/** The center half of a node (level - 1). */
	Node center(Node m) {
		return join(m.nw.se, m.ne.sw, m.sw.ne, m.se.nw);
	}

	/**
	 * The center half of node m (level k) after 2^j generations (j <= k - 2): from 9
	 * overlapping squares of level k - 1, each advanced, then the 4 squares of their
	 * results advanced again (or, for a smaller j, only their centers combined).
	 *
	 * For beginners: why only the center half? A cell only feels its neighbours, so a change
	 * travels at most 1 cell per generation. From a square of 16 x 16 cells, the middle 8 x 8
	 * cells are known for 4 generations, without knowing anything outside of the square.
	 *
	 * <pre>
	 *   +--+--+--+--+      The square m is cut into 9 overlapping squares of half
	 *   |c1 c2  c3  |      the size (c1 ... c9, each 2 x 2 of the 16 small squares).
	 *   +  +--+--+  +      Each of them gives its own center half later (recursion:
	 *   |c4 c5  c6  |      future calls future for the smaller squares). Put together,
	 *   +  +--+--+  +      these 9 results form the center half of m, later.
	 *   |c7 c8  c9  |
	 *   +--+--+--+--+
	 * </pre>
	 *
	 * The answer is stored in m.future[j]: the next time anybody asks the same square for the same
	 * number of generations, it is returned at once.
	 */
	Node future(Node m, int j) {
		if (m.population == 0) {
			return empty(m.level - 1); // nothing is born in empty space
		}
		j = Math.min(j, m.level - 2); // a square of level k can look at most 2^(k-2) generations ahead
		if (m.future == null) {
			m.future = new Node[m.level - 1];
		}
		Node cached = m.future[j];
		if (cached != null) {
			return cached; // computed before: the memory of HashLife
		}
		Node result;
		if (m.level == 2) {
			result = life4x4(m);
		} else {
			Node c1 = future(join(m.nw.nw, m.nw.ne, m.nw.sw, m.nw.se), j);
			Node c2 = future(join(m.nw.ne, m.ne.nw, m.nw.se, m.ne.sw), j);
			Node c3 = future(join(m.ne.nw, m.ne.ne, m.ne.sw, m.ne.se), j);
			Node c4 = future(join(m.nw.sw, m.nw.se, m.sw.nw, m.sw.ne), j);
			Node c5 = future(join(m.nw.se, m.ne.sw, m.sw.ne, m.se.nw), j);
			Node c6 = future(join(m.ne.sw, m.ne.se, m.se.nw, m.se.ne), j);
			Node c7 = future(join(m.sw.nw, m.sw.ne, m.sw.sw, m.sw.se), j);
			Node c8 = future(join(m.sw.ne, m.se.nw, m.sw.se, m.se.sw), j);
			Node c9 = future(join(m.se.nw, m.se.ne, m.se.sw, m.se.se), j);
			if (j < m.level - 2) {
				/* 2^j generations are done: the centers of the 9 results make the center half */
				result = join(join(c1.se, c2.sw, c4.ne, c5.nw), join(c2.se, c3.sw, c5.ne, c6.nw), join(c4.se, c5.sw, c7.ne, c8.nw),
						join(c5.se, c6.sw, c8.ne, c9.nw));
			} else {
				/* Two times 2^(k-3) generations */
				result = join(future(join(c1, c2, c4, c5), j), future(join(c2, c3, c5, c6), j), future(join(c4, c5, c7, c8), j),
						future(join(c5, c6, c8, c9), j));
			}
		}
		m.future[j] = result;
		return result;
	}

	/**
	 * The base case: the center 2 x 2 cells of a 4 x 4 square after one generation. Only here the
	 * rules of the Game of Life are applied (count the 8 neighbours: 3 = born, 2 = stays).
	 */
	Node life4x4(Node m) {
		Node[] row = { m.nw.nw, m.nw.ne, m.ne.nw, m.ne.ne, m.nw.sw, m.nw.se, m.ne.sw, m.ne.se, m.sw.nw, m.sw.ne, m.se.nw, m.se.ne,
				m.sw.sw, m.sw.se, m.se.sw, m.se.se };
		Node[] next = new Node[4];
		int i = 0;
		for (int y = 1; y <= 2; y++) {
			for (int x = 1; x <= 2; x++) {
				int n = 0;
				for (int dy = -1; dy <= 1; dy++) {
					for (int dx = -1; dx <= 1; dx++) {
						if (dx != 0 || dy != 0) {
							n += (int) row[(y + dy) * 4 + x + dx].population;
						}
					}
				}
				boolean alive = row[y * 4 + x].population == 1;
				next[i++] = (n == 3 || (alive && n == 2)) ? ALIVE : DEAD;
			}
		}
		return join(next[0], next[1], next[2], next[3]);
	}

	// ---------------------------------------------------------------- the universe

	volatile Node root; // its center is the cell (0, 0); read by the canvas while the simulation runs
	volatile long generation;

	/**
	 * Advances the universe by 2^j generations (j = 0: one generation, j = 10: 1024 at once).
	 * future only gives the center half of a square: so the universe is first made larger
	 * (expand: the old square in the middle of an empty one twice the size).
	 */
	public void step(int j) {
		Node r = root;
		/* Enough empty space around the pattern: it can grow by 2^j cells to each side */
		while (r.level < j + 3 || center(center(r)).population != r.population) {
			r = expand(r);
		}
		r = future(r, j);
		root = r;
		generation += 1L << j;
		if (nodes.size() > MAX_NODES) {
			rebuild();
		}
	}

	/** Forgets all nodes and futures except the current universe (frees memory). */
	void rebuild() {
		nodes = new HashMap<>();
		empty = new ArrayList<>(List.of(DEAD));
		root = copy(root, new IdentityHashMap<>());
	}

	private Node copy(Node m, Map<Node, Node> done) {
		if (m.level == 0) {
			return m;
		}
		Node c = done.get(m);
		if (c == null) {
			c = join(copy(m.nw, done), copy(m.ne, done), copy(m.sw, done), copy(m.se, done));
			done.put(m, c);
		}
		return c;
	}

	/**
	 * The simulation of PATTERN (or RLE_FILE) as an infinite canvas in SWTImageJ: Bio7 creates the
	 * class with this constructor when it is compiled and run. The simulation runs in its own
	 * thread (closing the image stops it).
	 */
	public HashLife() {
		String name = PATTERN;
		if (RLE_FILE != null) {
			try {
				load(Patterns.rle(Files.readString(Path.of(RLE_FILE))));
			} catch (java.io.IOException e) {
				throw new java.io.UncheckedIOException("The RLE file can't be read: " + RLE_FILE, e);
			}
			name = Path.of(RLE_FILE).getFileName().toString();
		} else {
			load(Patterns.get(PATTERN, new Random()));
		}
		new View(this, name);
	}

	/** A universe with the living cells of an RLE pattern (no view). */
	public HashLife(String rle) {
		load(Patterns.rle(rle));
	}

	/** A universe with these cells (no view). */
	public HashLife(Patterns.Cells cells) {
		load(cells);
	}

	/** Starts again with these living cells (generation 0, their middle at the cell 0, 0). */
	void load(Patterns.Cells cells) {
		nodes = new HashMap<>();
		empty = new ArrayList<>(List.of(DEAD));
		generation = 0;
		if (cells.size == 0) {
			root = empty(3);
			return;
		}
		/* The bounding box of the cells */
		long minX = Long.MAX_VALUE, minY = Long.MAX_VALUE, maxX = Long.MIN_VALUE, maxY = Long.MIN_VALUE;
		for (int i = 0; i < cells.size; i++) {
			minX = Math.min(minX, cells.x[i]);
			minY = Math.min(minY, cells.y[i]);
			maxX = Math.max(maxX, cells.x[i]);
			maxY = Math.max(maxY, cells.y[i]);
		}
		/* The smallest square of 2^level cells which holds them, with a border */
		int level = 3;
		while ((1L << level) < Math.max(maxX - minX, maxY - minY) + 3) {
			level++;
		}
		long half = 1L << (level - 1);
		long left = (minX + maxX) / 2 - half, top = (minY + maxY) / 2 - half;
		int[] index = new int[cells.size];
		for (int i = 0; i < index.length; i++) {
			index[i] = i;
		}
		root = build(cells, index, 0, index.length, left, top, level);
	}

	/*
	 * The node of the square of 2^level cells with the top left cell (x, y): the cells
	 * index[from .. to) are inside it. They are sorted into the 4 quarters, each quarter is built
	 * the same way (recursion) until a square is one cell.
	 */
	private Node build(Patterns.Cells cells, int[] index, int from, int to, long x, long y, int level) {
		if (from == to) {
			return empty(level); // no living cell in this square
		}
		if (level == 0) {
			return ALIVE;
		}
		long h = 1L << (level - 1);
		/* Sort the cells: north (y < y + h) before south, then west before east in each half */
		int south = partition(index, from, to, i -> cells.y[i] < y + h);
		int northEast = partition(index, from, south, i -> cells.x[i] < x + h);
		int southEast = partition(index, south, to, i -> cells.x[i] < x + h);
		return join(build(cells, index, from, northEast, x, y, level - 1), build(cells, index, northEast, south, x + h, y, level - 1),
				build(cells, index, south, southEast, x, y + h, level - 1), build(cells, index, southEast, to, x + h, y + h, level - 1));
	}

	/* Moves the entries of index[from .. to) for which first is true to the front; returns where the others start */
	private static int partition(int[] index, int from, int to, java.util.function.IntPredicate first) {
		int k = from;
		for (int i = from; i < to; i++) {
			if (first.test(index[i])) {
				int t = index[i];
				index[i] = index[k];
				index[k++] = t;
			}
		}
		return k;
	}

	public long population() {
		return root.population;
	}

	/** The bounding box of the living cells {minX, minY, maxX, maxY} (to a precision of 2^minLevel cells). */
	long[] bounds(int minLevel) {
		long[] box = { Long.MAX_VALUE, Long.MAX_VALUE, Long.MIN_VALUE, Long.MIN_VALUE };
		Node r = root;
		long half = 1L << (r.level - 1);
		bounds(r, -half, -half, minLevel, box);
		return box;
	}

	private void bounds(Node m, long x, long y, int minLevel, long[] box) {
		if (m.population == 0) {
			return;
		}
		long size = 1L << m.level;
		if (m.level <= minLevel) {
			box[0] = Math.min(box[0], x);
			box[1] = Math.min(box[1], y);
			box[2] = Math.max(box[2], x + size - 1);
			box[3] = Math.max(box[3], y + size - 1);
			return;
		}
		long h = size / 2;
		bounds(m.nw, x, y, minLevel, box);
		bounds(m.ne, x + h, y, minLevel, box);
		bounds(m.sw, x, y + h, minLevel, box);
		bounds(m.se, x + h, y + h, minLevel, box);
	}

	// ---------------------------------------------------------------- the infinite canvas

	/**
	 * The view: an 8-bit image in SWTImageJ, as large as its canvas, which shows a part of the
	 * universe (zoom: 2^zoom pixels per cell, negative: 2^-zoom cells per pixel; centerX,
	 * centerY: the cell in the middle). A thread runs the simulation and draws the visible part
	 * into the pixels; filters of the SWT display take the mouse and the keys of this image.
	 *
	 * For beginners, two threads work together:
	 *   - the UI thread of SWT: only it may touch windows and widgets (else SWT throws "Invalid
	 *     thread access"); other threads ask it with display.syncExec / asyncExec. The mouse and
	 *     key events arrive here (event, key): they only change the view (center, zoom, speed).
	 *   - the simulation thread (simulate): step, then render the visible squares into the pixels,
	 *     then imp.updateAndDraw() shows them. It ends when the image is closed.
	 * Values used by both threads are volatile or read in synchronized blocks.
	 */
	static final class View {
		final HashLife life;
		final Display display = Display.getDefault();
		final ImagePlus imp;
		final LUT lut;
		final Listener filter = this::event, resize = e -> canvasResized();
		ImageCanvas canvas;
		byte[] pixels;
		int width = 1200, height = 800; // the image (changed by the simulation thread, with the view)
		volatile int canvasWidth, canvasHeight; // the size of the canvas (the image follows)

		/* The view (changed by the mouse and keys on the UI thread, read by the simulation thread) */
		private double centerX, centerY;
		private int zoom; // -50 ... 5
		volatile int speed; // 2^speed generations per frame
		volatile boolean running = true, stepOnce, changed = true, follow;
		final List<String> names = Patterns.names();
		volatile String pattern; // the pattern shown
		volatile String loadPattern; // the pattern to load next (P, O, R)
		double stepMs;
		double dragX, dragY;
		boolean dragging;

		View(HashLife life, String pattern) {
			this.life = life;
			this.pattern = pattern;
			byte[] r = new byte[256], g = new byte[256], b = new byte[256];
			r[0] = 16;
			g[0] = 18;
			b[0] = 26; // empty
			for (int i = 1; i < 256; i++) { // more living cells in a pixel: brighter
				double t = i / 255.0;
				r[i] = (byte) (40 + 150 * t);
				g[i] = (byte) (90 + 165 * t);
				b[i] = (byte) (60 + 120 * t);
			}
			lut = new LUT(r, g, b);
			pixels = new byte[width * height];
			ByteProcessor ip = new ByteProcessor(width, height, pixels);
			ip.setLut(lut);
			imp = new ImagePlus("HashLife (drag: move, wheel: zoom, Space: run/pause, +/-: speed, F: fit, P/O: next/previous pattern, C: follow, R: restart)", ip);
			fit();
			render();
			imp.show();
			display.syncExec(() -> {
				canvas = imp.getCanvas();
				canvas.setFitToParent(true); // the canvas fills its parent (the tab)
				imp.getWindow().resizeControl();
				canvas.parent.addListener(SWT.Resize, resize);
				canvasResized();
				for (int type : new int[] { SWT.MouseDown, SWT.MouseUp, SWT.MouseMove, SWT.MouseWheel,
						SWT.MouseDoubleClick, SWT.KeyDown }) {
					display.addFilter(type, filter);
				}
			});
			Thread simulation = new Thread(this::simulate, "HashLife");
			simulation.setDaemon(true);
			simulation.start();
		}

		/* The simulation: one step of 2^speed generations per frame, then the view drawn into the image */
		void simulate() {
			long lastStatus = 0;
			while (imp.getWindow() != null) {
				long t0 = System.nanoTime();
				boolean step = running || stepOnce;
				String load = loadPattern;
				if (load != null) {
					loadPattern = null;
					pattern = load;
					IJ.showStatus("HashLife: building " + load + " ...");
					life.load(Patterns.get(load, new Random()));
					fit();
				} else if (step) {
					stepOnce = false;
					life.step(speed);
					stepMs = (System.nanoTime() - t0) / 1e6;
					if (follow) {
						center(); // the middle of the pattern in the middle of the view
					}
				}
				int cw = canvasWidth, ch = canvasHeight;
				if (cw > 0 && ch > 0 && (cw != width || ch != height)) {
					resizeImage(cw, ch);
				}
				if (step || changed) {
					changed = false;
					render();
					imp.updateAndDraw();
				}
				if (System.currentTimeMillis() - lastStatus > 150) {
					lastStatus = System.currentTimeMillis();
					IJ.showStatus(status());
				}
				long ms = (System.nanoTime() - t0) / 1_000_000;
				try {
					Thread.sleep(Math.max(1, FRAME_MS - ms));
				} catch (InterruptedException e) {
					break;
				}
			}
			display.asyncExec(() -> {
				if (!canvas.parent.isDisposed()) {
					canvas.parent.removeListener(SWT.Resize, resize);
				}
				for (int type : new int[] { SWT.MouseDown, SWT.MouseUp, SWT.MouseMove, SWT.MouseWheel,
						SWT.MouseDoubleClick, SWT.KeyDown }) {
					display.removeFilter(type, filter);
				}
			});
		}

		/* The size of the canvas (UI thread) */
		void canvasResized() {
			if (canvas == null || canvas.isDisposed()) {
				return;
			}
			org.eclipse.swt.graphics.Rectangle area = canvas.parent.getClientArea();
			canvasWidth = area.width;
			canvasHeight = area.height;
		}

		/* A new image of the size of the canvas: the cell in the middle and the zoom stay */
		void resizeImage(int w, int h) {
			byte[] newPixels = new byte[w * h];
			ByteProcessor ip = new ByteProcessor(w, h, newPixels);
			ip.setLut(lut);
			synchronized (this) {
				pixels = newPixels;
				width = w;
				height = h;
			}
			render();
			display.syncExec(() -> {
				if (canvas.isDisposed()) {
					return;
				}
				imp.setProcessor(ip);
				canvas.setFitToParent(true);
				imp.getWindow().resizeControl();
			});
		}

		String status() {
			int z;
			synchronized (this) {
				z = zoom;
			}
			return String.format("HashLife: " + pattern + (follow ? " (followed)" : "") + " | generation %,d | %,d cells | %s per frame%s | %s | step %.1f ms | %,d nodes", life.generation,
					life.root.population, speed == 0 ? "1 generation" : String.format("2^%d generations", speed), running ? "" : " (paused)",
					z == 0 ? "1 cell = 1 pixel" : z > 0 ? String.format("1 cell = %d x %d pixels", 1 << z, 1 << z)
							: String.format("1 pixel = 2^%d x 2^%d cells", -z, -z), stepMs, life.nodes.size());
		}

		/* The mouse and the keys of the image (UI thread): handled here, not by ImageJ */
		void event(Event e) {
			if (canvas == null || e.widget != canvas || canvas.isDisposed()) {
				return;
			}
			/* The pixel of the image (it fills the canvas) */
			org.eclipse.swt.graphics.Rectangle area = canvas.parent.getClientArea();
			double x, y;
			synchronized (this) {
				x = area.width > 0 ? e.x * (double) width / area.width : e.x;
				y = area.height > 0 ? e.y * (double) height / area.height : e.y;
			}
			switch (e.type) {
				case SWT.MouseDown -> {
					dragging = e.button == 1;
					dragX = x;
					dragY = y;
				}
				case SWT.MouseUp -> dragging = false;
				case SWT.MouseMove -> {
					if (!dragging) {
						return; // ImageJ shows the position
					}
					synchronized (this) {
						double ppc = Math.scalb(1.0, zoom);
						centerX -= (x - dragX) / ppc;
						centerY -= (y - dragY) / ppc;
					}
					dragX = x;
					dragY = y;
				}
				case SWT.MouseWheel -> {
					if (e.count != 0)
						zoomAt(e.count > 0 ? 1 : -1, x, y);
				}
				case SWT.KeyDown -> key(e);
				default -> {
				}
			}
			changed = true;
			e.type = SWT.None; // not for ImageJ (its tools, zoom and shortcuts)
			e.doit = false;
		}

		void key(Event e) {
			synchronized (this) {
				double ppc = Math.scalb(1.0, zoom);
				switch (e.character) {
					case ' ' -> running = !running;
					case '+', '=' -> speed = Math.min(40, speed + 1);
					case '-' -> speed = Math.max(0, speed - 1);
					case 'n', 'N' -> stepOnce = true;
					case 'f', 'F' -> fit();
					case 'c', 'C' -> follow = !follow;
					case 'r', 'R' -> loadPattern = names.contains(pattern) ? pattern : names.get(0); // again (a new random start)
					case 'p', 'P', 'o', 'O' -> { // the next / previous pattern
						int i = names.indexOf(pattern), n = names.size();
						loadPattern = names.get(Math.floorMod(i + (Character.toLowerCase(e.character) == 'p' ? 1 : -1), n));
					}
					case '1' -> zoomAt(-zoom, width / 2.0, height / 2.0);
					default -> {
						switch (e.keyCode) {
							case SWT.ARROW_LEFT -> centerX -= width / 8.0 / ppc;
							case SWT.ARROW_RIGHT -> centerX += width / 8.0 / ppc;
							case SWT.ARROW_UP -> centerY -= height / 8.0 / ppc;
							case SWT.ARROW_DOWN -> centerY += height / 8.0 / ppc;
							default -> {
							}
						}
					}
				}
			}
		}

		/* Zoom by steps of 2 (positive: in); the cell under the mouse (x, y: a pixel of the image) stays there */
		synchronized void zoomAt(int steps, double x, double y) {
			int z = Math.max(-50, Math.min(5, zoom + steps));
			double ppc = Math.scalb(1.0, zoom), ppc2 = Math.scalb(1.0, z);
			double cellX = centerX + (x - width / 2.0) / ppc, cellY = centerY + (y - height / 2.0) / ppc;
			centerX = cellX - (x - width / 2.0) / ppc2;
			centerY = cellY - (y - height / 2.0) / ppc2;
			zoom = z;
		}

		/* The middle of the pattern in the middle of the view (the zoom stays) */
		void center() {
			if (life.root.population == 0) {
				return;
			}
			long[] box = life.bounds(Math.max(0, life.root.level - 12));
			synchronized (this) {
				centerX = (box[0] + box[2] + 1) / 2.0;
				centerY = (box[1] + box[3] + 1) / 2.0;
			}
		}

		/* The whole pattern in the view */
		synchronized void fit() {
			if (life.root.population == 0) {
				return;
			}
			long[] box = life.bounds(Math.max(0, life.root.level - 12));
			double span = Math.max(box[2] - box[0], box[3] - box[1]) + 1;
			zoom = Math.max(-50, Math.min(5, (int) Math.floor(Math.log(0.9 * Math.min(width, height) / span) / Math.log(2))));
			centerX = (box[0] + box[2] + 1) / 2.0;
			centerY = (box[1] + box[3] + 1) / 2.0;
			changed = true;
		}

		/* The visible part of the latest universe into the pixels */
		void render() {
			double left, top, ppc;
			byte[] px;
			int w, h;
			synchronized (this) {
				ppc = Math.scalb(1.0, zoom);
				px = pixels;
				w = width;
				h = height;
				left = centerX - w / 2.0 / ppc;
				top = centerY - h / 2.0 / ppc;
			}
			java.util.Arrays.fill(px, (byte) 0);
			Node r = life.root;
			long half = 1L << (r.level - 1);
			draw(r, -half, -half, left, top, ppc, px, w, h);
		}

		/* Draws node m (top left cell x, y) if visible: a square of at most one pixel as one pixel (its density) */
		void draw(Node m, long x, long y, double left, double top, double ppc, byte[] px, int w, int h) {
			if (m.population == 0) {
				return;
			}
			long size = 1L << m.level;
			double px0 = (x - left) * ppc, py0 = (y - top) * ppc, extent = size * ppc;
			if (px0 >= w || py0 >= h || px0 + extent <= 0 || py0 + extent <= 0) {
				return; // outside of the view
			}
			if (m.level == 0 || extent <= 1) {
				int value = m.level == 0 ? 255 : (int) Math.min(255, 60 + 195 * Math.sqrt((double) m.population / ((double) size * size)) * 1.5);
				int gap = extent >= 6 ? 1 : 0; // a grid between large cells
				int x0 = (int) Math.max(0, Math.floor(px0)), y0 = (int) Math.max(0, Math.floor(py0));
				int x1 = (int) Math.min(w, Math.max(x0 + 1, Math.floor(px0 + extent) - gap));
				int y1 = (int) Math.min(h, Math.max(y0 + 1, Math.floor(py0 + extent) - gap));
				for (int yy = y0; yy < y1; yy++) {
					int row = yy * w;
					for (int xx = x0; xx < x1; xx++) {
						if ((px[row + xx] & 0xFF) < value) {
							px[row + xx] = (byte) value;
						}
					}
				}
				return;
			}
			long half = size / 2;
			draw(m.nw, x, y, left, top, ppc, px, w, h);
			draw(m.ne, x + half, y, left, top, ppc, px, w, h);
			draw(m.sw, x, y + half, left, top, ppc, px, w, h);
			draw(m.se, x + half, y + half, left, top, ppc, px, w, h);
		}
	}
}
