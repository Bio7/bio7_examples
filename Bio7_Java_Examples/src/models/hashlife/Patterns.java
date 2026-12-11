package models.hashlife;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.Function;

/*
 * The patterns of HashLife: classic patterns of the Game of Life in the RLE format of LifeWiki
 * (https://conwaylife.com/wiki) and huge patterns built from them (fleets, gun rows, fields).
 *
 * RLE: b dead, o alive, $ next row, ! end; a number repeats the next symbol (3o: 3 living cells).
 *
 * For beginners, the glider "bo$2bo$3o!" read symbol by symbol:
 *
 *   bo     dead, alive              . O .
 *   $2bo   next row: 2 dead, alive  . . O
 *   $3o!   next row: 3 alive, end   O O O
 *
 * The huge patterns are not written as text: small patterns are copied many times with place
 * (moved, turned or mirrored), e.g. 64 glider guns in a row. Add your own: a method which returns
 * Cells, and a line ALL.put("My pattern", r -> myPattern()) in the list below. Patterns from
 * LifeWiki: copy their RLE text into a String (or set RLE_FILE in HashLife to a downloaded file).
 */
public class Patterns {

	/** Living cells: x[i], y[i] (any coordinates; the universe centers them). */
	public static final class Cells {
		long[] x = new long[64], y = new long[64];
		int size;

		public void add(long cx, long cy) {
			if (size == x.length) {
				x = Arrays.copyOf(x, size * 2);
				y = Arrays.copyOf(y, size * 2);
			}
			x[size] = cx;
			y[size] = cy;
			size++;
		}

		/** Adds the cells of p, transformed (t: 0-3 rotations by 90 degrees, 4-7 the same mirrored) and moved by dx, dy. */
		public Cells place(Cells p, long dx, long dy, int t) {
			for (int i = 0; i < p.size; i++) {
				long px = p.x[i], py = p.y[i];
				if (t >= 4) {
					px = -px;
				}
				for (int r = 0; r < t % 4; r++) { // 90 degrees clockwise
					long h = px;
					px = -py;
					py = h;
				}
				add(px + dx, py + dy);
			}
			return this;
		}

		public Cells place(Cells p, long dx, long dy) {
			return place(p, dx, dy, 0);
		}
	}

	// ---------------------------------------------------------------- classic patterns (RLE)

	/* Spaceships */
	static final String GLIDER = "bo$2bo$3o!"; // c/4 diagonal (to the south east)
	static final String LWSS = "bo2bo$o$o3bo$4o!"; // the light weight spaceship: c/2 (to the west)
	static final String MWSS = "3bo$bo3bo$o$o4bo$5o!";
	static final String HWSS = "3b2o$bo4bo$o$o5bo$6o!";
	/* Larger spaceships (periodic: after a period the same shape, moved) */
	static final String COPPERHEAD = "b2o2b2o$3b2o$3b2o$obo2bobo$o6bo2$o6bo$b2o2b2o$2b4o2$3b2o$3b2o!"; // c/10 to the north
	static final String CANADA_GOOSE = "3o10b$o9b2ob$bo6b3obo$3b2o2b2o4b$4bo8b$8bo4b$4b2o3bo3b$3bobob2o4b$3bobo2bob2ob$2bo4b2o4b$2b2o9b$2b2o!"; // c/4 diagonal, like a big glider
	static final String WEEKENDER = "bo12bob$bo12bob$obo10bobo$bo12bob$bo12bob$2bo3b4o3bo2b$6b4o6b$2b4o4b4o2b2$4bo6bo4b$5b2o2b2o!"; // 2c/7 to the north
	static final String LOAFER = "b2o2bob2o$o2bo2b2o$bobo$2bo$8bo$6b3o$5bo$6bo$7b2o!"; // c/7 to the west
	static final String SPIDER = "9bo7bo9b$3b2obobob2o3b2obobob2o3b$3obob3o9b3obob3o$o3bobo5bobo5bobo3bo$4b2o6bobo6b2o4b$b2o9bobo9b2ob$b2ob2o15b2ob2ob$5bo15bo!"; // c/5 to the north
	static final String SCHICK_ENGINE = "bo2bo15b$o19b$o3bo15b$4o9b2o4b$6b3o5b2o3b$6b2ob2o6b3o$6b3o5b2o3b$4o9b2o4b$o3bo15b$o19b$bo2bo!"; // c/2 to the west
	/* Oscillators */
	static final String PULSAR = "2b3o3b3o2$o4bobo4bo$o4bobo4bo$o4bobo4bo$2b3o3b3o2$2b3o3b3o$o4bobo4bo$o4bobo4bo$o4bobo4bo2$2b3o3b3o!"; // period 3
	static final String PENTADECATHLON = "2bo4bo$2ob4ob2o$2bo4bo!"; // period 15
	/* Guns: a new glider every 30 (Gosper) or 120 (Simkin) generations */
	static final String GOSPER_GUN = "24bo$22bobo$12b2o6b2o12b2o$11bo3bo4b2o12b2o$2o8bo5bo3b2o$2o8bo3bob2o4bobo$10bo5bo7bo$11bo3bo$12b2o!";
	static final String SIMKIN_GUN = "2o5b2o$2o5b2o2$4b2o$4b2o5$22b2ob2o$21bo5bo$21bo6bo2b2o$21b3o3bo3b2o$26bo4$20b2o$20bo$21b3o$23bo!";
	/* Methuselahs: small patterns which change for a long time */
	static final String ACORN = "bo$3bo$2o2b3o!"; // 5206 generations (633 cells and gliders)
	static final String R_PENTOMINO = "b2o$2o$bo!"; // 1103 generations (116 cells)
	static final String DIEHARD = "6bo$2o$bo3b3o!"; // dies after 130 generations
	/* Infinite growth: each becomes a block-laying switch engine, a puffer which leaves a trail of blocks */
	static final String SWITCH_ENGINE = "6bo$4bob2o$4bobo$4bo$2bo$obo!"; // 10 cells
	static final String GROWTH_5X5 = "3obo$o$3b2o$b2obo$obobo!"; // the smallest square (5 x 5)
	static final String GROWTH_LINE = "8ob5o3b3o6b7ob5o!"; // one cell high

	/** All patterns by name (in this order: P and O in the view go through them). */
	static final Map<String, Function<Random, Cells>> ALL = new LinkedHashMap<>();
	static {
		ALL.put("Random soup", r -> soup(512, 0.35, r));
		ALL.put("Huge random soup (2048 x 2048)", r -> soup(2048, 0.35, r));
		ALL.put("Giant glider (a glider of gliders of gliders ..., 6 levels)", r -> giantGlider(6));
		ALL.put("Giant glider (each cell 24 x 24 gliders)", r -> filledGlider(24));
		ALL.put("Giant glider shape of Canada geese (flies north west)", r -> gliderOf(rle(CANADA_GOOSE), 24, 3));
		ALL.put("Gosper glider gun", r -> rle(GOSPER_GUN));
		ALL.put("Simkin glider gun", r -> rle(SIMKIN_GUN));
		ALL.put("Gun row (64 Gosper guns, 64 glider streams)", r -> gunRow(64));
		ALL.put("Gun battle (4 guns, crossing streams)", r -> gunBattle());
		ALL.put("Gun field (16 x 16 guns, streams destroy guns)", r -> gunField(16, 160));
		ALL.put("Glider fleet (64 x 64 gliders)", r -> grid(rle(GLIDER), 64, 64, 10, 10));
		ALL.put("Spaceship armada (LWSS, MWSS, HWSS)", r -> armada(48));
		ALL.put("Glider rain (5000 random gliders)", r -> gliderRain(5000, 2000, r));
		ALL.put("Acorn field (24 x 24 acorns)", r -> field(rle(ACORN), 24, 300, r));
		ALL.put("R-pentomino field (24 x 24)", r -> field(rle(R_PENTOMINO), 24, 250, r));
		ALL.put("Oscillator garden (pulsars and pentadecathlons)", r -> garden(32));
		ALL.put("Switch engine squadron (16 puffers)", r -> squadron(16));
		ALL.put("Acorn", r -> rle(ACORN));
		ALL.put("R-pentomino", r -> rle(R_PENTOMINO));
		ALL.put("Diehard", r -> rle(DIEHARD));
		ALL.put("Switch engine (10 cells, grows forever)", r -> rle(SWITCH_ENGINE));
		ALL.put("Infinite growth 5 x 5", r -> rle(GROWTH_5X5));
		ALL.put("Infinite growth, one cell high", r -> rle(GROWTH_LINE));
		ALL.put("Glider", r -> rle(GLIDER));
		ALL.put("Lightweight spaceship", r -> rle(LWSS));
		ALL.put("Canada goose (a big glider)", r -> rle(CANADA_GOOSE));
		ALL.put("Copperhead", r -> rle(COPPERHEAD));
		ALL.put("Weekender", r -> rle(WEEKENDER));
		ALL.put("Loafer", r -> rle(LOAFER));
		ALL.put("Spider", r -> rle(SPIDER));
		ALL.put("Schick engine", r -> rle(SCHICK_ENGINE));
		ALL.put("Pulsar", r -> rle(PULSAR));
		ALL.put("Pentadecathlon", r -> rle(PENTADECATHLON));
	}

	static List<String> names() {
		return new ArrayList<>(ALL.keySet());
	}

	/** The cells of a pattern (by name; random: for the random patterns). */
	static Cells get(String name, Random random) {
		Function<Random, Cells> f = ALL.get(name);
		if (f == null) {
			throw new IllegalArgumentException("No pattern \"" + name + "\", one of: " + ALL.keySet());
		}
		return f.apply(random);
	}

	/** The cells of an RLE text (comment lines # and the header x = .. are skipped). */
	public static Cells rle(String rle) {
		Cells cells = new Cells();
		long x = 0, y = 0, count = 0;
		lines: for (String line : rle.split("\n")) {
			line = line.trim();
			if (line.startsWith("#") || line.startsWith("x")) {
				continue;
			}
			for (char ch : line.toCharArray()) {
				if (Character.isDigit(ch)) {
					count = count * 10 + (ch - '0');
					continue;
				}
				long n = count == 0 ? 1 : count;
				count = 0;
				if (ch == '$') {
					y += n;
					x = 0;
				} else if (ch == 'b' || ch == '.') {
					x += n;
				} else if (ch == '!') {
					break lines;
				} else if (Character.isLetter(ch)) { // o (and the states of other rules: alive)
					for (long i = 0; i < n; i++) {
						cells.add(x++, y);
					}
				}
			}
		}
		return cells;
	}

	// ---------------------------------------------------------------- huge patterns

	/** A square of size x size cells, each alive with the probability density. */
	static Cells soup(int size, double density, Random random) {
		Cells c = new Cells();
		for (int y = 0; y < size; y++) {
			for (int x = 0; x < size; x++) {
				if (random.nextDouble() < density) {
					c.add(x, y);
				}
			}
		}
		return c;
	}

	/* The 5 cells of a glider (the shape of GLIDER: . O . / . . O / O O O) */
	static final int[][] GLIDER_CELLS = { { 1, 0 }, { 2, 1 }, { 0, 2 }, { 1, 2 }, { 2, 2 } };

	/**
	 * A giant glider: a glider made of 5 gliders, made of 5 of those, ... (levels times). All its
	 * gliders fly the same way at the same speed (1 cell in 4 generations): the giant flies too.
	 * Level 6: 5^6 = 15625 gliders. The gaps keep the gliders from touching each other.
	 */
	static Cells giantGlider(int levels) {
		Cells c = rle(GLIDER);
		long size = 3;
		for (int level = 1; level <= levels; level++) {
			long pitch = size + 5; // the size of a part and a gap
			c = gliderOf(c, pitch, 1);
			size = 2 * pitch + size;
		}
		return c;
	}

	/** A giant glider: each of its 5 cells is a square of n x n gliders. */
	static Cells filledGlider(int n) {
		return gliderOf(grid(rle(GLIDER), n, n, 8, 8), n * 8L + 8, 1);
	}

	/** The glider shape made of copies of p (pitch: cells from copy to copy; scale: copies per cell, scale x scale). */
	static Cells gliderOf(Cells p, long pitch, int scale) {
		Cells c = new Cells();
		for (int[] cell : GLIDER_CELLS) {
			for (int i = 0; i < scale; i++) {
				for (int j = 0; j < scale; j++) {
					c.place(p, (cell[0] * scale + i) * pitch, (cell[1] * scale + j) * pitch);
				}
			}
		}
		return c;
	}

	/** n Gosper guns in a row, each 100 cells to the east of the last: n parallel glider streams (south east). */
	static Cells gunRow(int n) {
		Cells gun = rle(GOSPER_GUN), c = new Cells();
		for (int i = 0; i < n; i++) {
			c.place(gun, i * 100L, 0);
		}
		return c;
	}

	/** 4 Gosper guns in the corners of a square, all shooting into it: the streams cross and collide. */
	static Cells gunBattle() {
		Cells gun = rle(GOSPER_GUN), c = new Cells();
		long d = 300;
		c.place(gun, -d, -d, 0); // shoots to the south east
		c.place(gun, d, -d, 4); // mirrored: to the south west
		c.place(gun, -d, d, 6); // to the north east
		c.place(gun, d, d, 2); // rotated by 180 degrees: to the north west
		return c;
	}

	/** n x n Gosper guns: the streams hit the guns further south east, a field of wreckage grows. */
	static Cells gunField(int n, long spacing) {
		Cells gun = rle(GOSPER_GUN), c = new Cells();
		for (int i = 0; i < n; i++) {
			for (int j = 0; j < n; j++) {
				c.place(gun, i * spacing + (j % 2) * spacing / 3, j * spacing);
			}
		}
		return c;
	}

	/** nx x ny copies of p (dx, dy cells apart). */
	static Cells grid(Cells p, int nx, int ny, long dx, long dy) {
		Cells c = new Cells();
		for (int i = 0; i < nx; i++) {
			for (int j = 0; j < ny; j++) {
				c.place(p, i * dx, j * dy);
			}
		}
		return c;
	}

	/** Rows of light, middle and heavy weight spaceships (all fly to the west at c/2). */
	static Cells armada(int rows) {
		Cells[] ships = { rle(LWSS), rle(MWSS), rle(HWSS) };
		Cells c = new Cells();
		for (int row = 0; row < rows; row++) {
			Cells ship = ships[row % 3];
			for (int i = 0; i < 24; i++) {
				c.place(ship, i * 14L + (row % 2) * 7, row * 12L);
			}
		}
		return c;
	}

	/** n gliders at random places in a square of size x size cells, in all 4 directions: they collide. */
	static Cells gliderRain(int n, int size, Random random) {
		Cells glider = rle(GLIDER), c = new Cells();
		for (int i = 0; i < n; i++) {
			/* On a grid of 8 cells: gliders don't touch at the start */
			c.place(glider, random.nextInt(size / 8) * 8L, random.nextInt(size / 8) * 8L, random.nextInt(4));
		}
		return c;
	}

	/** n x n copies of p (spacing cells apart, randomly rotated and mirrored). */
	static Cells field(Cells p, int n, long spacing, Random random) {
		Cells c = new Cells();
		for (int i = 0; i < n; i++) {
			for (int j = 0; j < n; j++) {
				c.place(p, i * spacing, j * spacing, random.nextInt(8));
			}
		}
		return c;
	}

	/** n x n oscillators: pulsars and pentadecathlons like a checkerboard. */
	static Cells garden(int n) {
		Cells pulsar = rle(PULSAR), penta = rle(PENTADECATHLON), c = new Cells();
		for (int i = 0; i < n; i++) {
			for (int j = 0; j < n; j++) {
				/* 24 cells apart: closer, the sparks of neighbours touch */
				if ((i + j) % 2 == 0) {
					c.place(pulsar, i * 24L, j * 24L);
				} else {
					c.place(penta, i * 24L + 1, j * 24L + 7, i % 2); // horizontal or vertical (turned by 90 degrees)
				}
			}
		}
		return c;
	}

	/** n block-laying switch engines on a diagonal: n trails of blocks. */
	static Cells squadron(int n) {
		Cells engine = rle(SWITCH_ENGINE), c = new Cells();
		for (int i = 0; i < n; i++) {
			c.place(engine, i * 120L, -i * 120L);
		}
		return c;
	}
}
