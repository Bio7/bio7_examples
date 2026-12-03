/*
 * ISO SURFACE: A KARST CAVE SYSTEM (THE SMOOTH OUTSIDE AND THE ROUGH INSIDE)
 *
 * Compile the class with the Bio7 Java compiler. The 3D perspective is opened
 * and the iso surface of a block of limestone (a smooth, rounded block) is
 * displayed. A cave system runs through it: a great hall, three chambers and
 * the passages between them, full of stalactites (hanging from the ceilings),
 * stalagmites (growing from the floors) and columns (both grown together).
 * The caves can be seen from outside:
 *    - the cave mouth in the front cliff (the side z = max) leads into the
 *      great hall,
 *    - a doline (a sinkhole: a bowl in the top and a shaft) opens the ceiling
 *      of the great hall: look down onto the stalagmites,
 *    - a second shaft opens the east chamber, a side entrance the west chamber.
 * One chamber is sealed (no entrance): it can only be found by cutting the
 * block open (a cavity for the Volume tool).
 *
 * The example is made for measurements inside which are seen from outside:
 * through the doline or the cave mouth a polygon is drawn on the floor or the
 * wall of a cave. With "Hide Selections Behind the Surface" (tab "Measure")
 * the measured triangles are only shown where they are visible: the rock
 * around the opening hides the parts of the selection behind it, and nothing
 * of the selection is shown on the outside of the block.
 *
 * Up is the top of the image (y = 0) as in ImageJ: each slice of the stack is
 * a vertical section through the caves, the stalactites hang down. The
 * expected values are printed to the console (in voxels).
 *
 * --- HOW THE CODE WORKS ---
 * 1. The solid is a signed field (positive in the rock, 0 on the surface):
 *       block:      a superellipsoid (|x/a|^4 + |y/b|^4 + |z/c|^4 = 1), a box
 *                   with rounded edges
 *       caves:      the smooth union (smooth minimum) of ellipsoids (the hall,
 *                   the chambers, the bowl of the doline, the cave mouth) and
 *                   capsules (the passages and the shafts); where they reach
 *                   the outside of the block, they are open
 *       formations: cones (pointing down from a ceiling or up from a floor)
 *                   with their bases 3 voxels inside of the rock; they are
 *                   rock in the cave (the smooth maximum: rounded joints)
 *       field = min(block, max(caves, formations))
 *    A formation is only placed where its base is in the rock (not below a
 *    shaft), so no part floats.
 *
 * 2. The expected values: the volume of the rock (counted voxels), the surface
 *    of the outside and of the cave walls (a numerical estimate, the coarea
 *    formula: the sum of the gradient of the field in the band around the
 *    surface), the sealed chamber, the roughness (rugosity: the surface area
 *    divided by the flat area below it) of a square on the top and of a square
 *    on the floor of the great hall below the doline, and the highest
 *    stalagmites below the doline (their positions in voxels of the stack).
 *
 * --- MEASURE IT (Spatial view, tab "Measure") ---
 * Before: no clipping (box or plane) active and the smoothing of the tab
 * "Iso Surface" left at 0 (the example sets it). The results are in the table
 * "3D Areas".
 *
 * a) Outside against inside (the roughness): look from above. The Polygon
 *    tool: a polygon on the smooth top of the block: Surface Area / Polygon
 *    Area is about 1. A polygon through the doline on the floor of the great
 *    hall (the stalagmites): the ratio is much larger. Compare with the printed
 *    rugosity (the tool measures the surface which faces the camera, the
 *    hidden sides of the stalagmites are not included). Turn the view with and
 *    without "Hide Selections Behind the Surface": the selection in the cave
 *    is hidden by the rock around the doline.
 * b) The same through the cave mouth: look into the front cliff and draw a
 *    polygon on the wall or the floor of the great hall.
 * c) The whole rock: Volume tool, Object: Material, click on the block: the
 *    volume of the rock and its surface (the outside and all open cave walls:
 *    one connected surface).
 * d) The sealed chamber: cut the block open with the Surface Eraser at the
 *    printed position (front right, below the middle), then click on the inner
 *    wall (blue, Volume (Cavity)): its volume and surface.
 * e) The formations: the Point tool (straight line) from the floor to the tip
 *    of a stalagmite below the doline (the printed highest ones).
 * f) A clipping plane (tab "Clipping") cuts the block: the section shows the
 *    whole cave system.
 */

package models.isosurface;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import com.eco.bio7.collection.Work;
import com.eco.bio7.spatial.IsoSurface;
import com.eco.bio7.spatial.SpatialUtil;
import com.jogamp.opengl.GL2;
import com.jogamp.opengl.glu.GLU;
import com.jogamp.opengl.util.gl2.GLUT;

public class IsoCaveSystem extends com.eco.bio7.compile.Model {

	// The size of the stack (x, y: up is y = 0, z)
	static final int NX = 240, NY = 136, NZ = 200;
	// The block: the semi-axes (x, up, z) and the exponent of the superellipsoid (2: an ellipsoid, larger: a box)
	static final double BLOCK_X = 112, BLOCK_UP = 52, BLOCK_Z = 92, BLOCK_POWER = 4;
	// The chambers with formations: the center (x, up, z) and the semi-axes (x, up, z), relative to the center of the block
	static final double[][] CHAMBERS = {
			{ 0, -2, 12, 54, 30, 46 }, // the great hall
			{ -70, 5, 20, 25, 18, 22 }, // the west chamber
			{ 65, -10, -25, 28, 20, 24 }, // the east chamber
			{ -20, 0, -62, 20, 14, 16 }, // the north grotto
			{ 76, -26, 56, 15, 10, 13 } }; // the sealed chamber (no passage)
	static final int SEALED = 4;
	// The formations per chamber
	static final int[] FORMATIONS = { 130, 26, 30, 16, 12 };
	// Further open spaces without formations: the bowl of the doline and the cave mouth (ellipsoids)
	static final double[][] OPENINGS = {
			{ -6, 56, 6, 52, 16, 44 }, // the doline (a collapsed roof: a large sinkhole in the top)
			{ 10, -8, 94, 40, 28, 26 } }; // the cave mouth (a wide portal in the front cliff)
	// The passages and shafts: the start (x, up, z), the end (x, up, z) and the radius
	static final double[][] PASSAGES = {
			{ 6, -8, 40, 10, -8, 86, 22 }, // the hall to the cave mouth
			{ -6, 14, 6, -6, 70, 6, 30 }, // the shaft of the doline (the collapsed part of the roof)
			{ -40, 0, 10, -55, 4, 18, 8 }, // the hall to the west chamber
			{ -85, 4, 24, -130, -2, 30, 14 }, // the west chamber to the side entrance
			{ 40, -6, -6, 50, -10, -20, 8 }, // the hall to the east chamber
			{ 66, 6, -26, 70, 90, -24, 13 }, // the shaft of the east chamber
			{ -10, 0, -28, -18, 0, -50, 7 } }; // the hall to the north grotto
	static final int DOLINE_SHAFT = 1;
	// The blend of the caves and of the formations (voxels), the depth of the bases of the formations, the radius of the tips
	static final double CAVE_BLEND = 6, FORMATION_BLEND = 1.5, EMBED = 3, TIP = 0.8;
	// The squares for the roughness: the center (x, z) on the top and below the doline, the side (voxels)
	static final double[] ROUGH_TOP = { -70, -60 }, ROUGH_HALL = { -6, 6 };
	static final double ROUGH_SIDE = 20;
	static final long SEED = 11;

	/** A formation: a cone with the base (x, up, z) and the direction (-1: down, a stalactite; 1: up, a stalagmite). */
	public static class Formation {
		double x, base, z, length, radius;
		int direction, chamber;
		boolean column;

		Formation(int chamber, double x, double base, double z, double length, double radius, int direction, boolean column) {
			this.chamber = chamber;
			this.x = x;
			this.base = base;
			this.z = z;
			this.length = length;
			this.radius = radius;
			this.direction = direction;
			this.column = column;
		}

		/* The signed distance (approximately, negative inside) */
		double distance(double px, double up, double pz) {
			double dx = px - x, dz = pz - z;
			if (Math.abs(dx) > radius + 3 || Math.abs(dz) > radius + 3) {
				return Math.max(Math.abs(dx), Math.abs(dz)) - radius;
			}
			double total = length + EMBED;
			double s = (up - base) * direction;
			double rho = Math.sqrt(dx * dx + dz * dz);
			double t = Math.max(0, Math.min(1, s / total));
			double r = radius + (TIP - radius) * t;
			double side = (rho - r) / Math.sqrt(1 + Math.pow((radius - TIP) / total, 2));
			return Math.max(side, Math.max(-s, s - total));
		}
	}

	private boolean created;

	/* Start after compilation if run action is active! */
	public IsoCaveSystem() {
		setup();
	}

	// Called when the class is compiled! Action in the main toolbar!
	public void setup() {
		Work.openPerspective("com.eco.bio7.perspective_3d");
		created = false;
		if (!SpatialUtil.isStarted()) {
			SpatialUtil.startStop();
		}
	}

	public void setup(GL2 gl, GLU glu, GLUT glut) {
		setup();
	}

	public void run(GL2 gl, GLU glu, GLUT glut) {
		if (created) {
			return;
		}
		// The 3D view is available now
		IsoSurface iso = SpatialUtil.getIsoSurface();
		if (iso == null) {
			return;
		}
		created = true;
		List<Formation> formations = createFormations();
		float[] field = createField(formations);
		// No smoothing: the measured values stay close to the expected ones
		iso.resetColors();
		iso.setIsoValue(0);
		iso.setSmoothing(0f);
		iso.setMeshSmoothing(0);
		iso.setOpacity(1f);
		iso.setColorMode(IsoSurface.COLOR_DEPTH);
		iso.setData(field, NX, NY, NZ);
		printExpected(field, formations);
	}

	/* ---------------------------- The geometry ---------------------------- */

	/** The stalactites, stalagmites and columns of the chambers (random, the same with the same seed). */
	public static List<Formation> createFormations() {
		Random random = new Random(SEED);
		List<Formation> list = new ArrayList<>();
		for (int c = 0; c < CHAMBERS.length; c++) {
			double[] ch = CHAMBERS[c];
			int placed = 0;
			for (int attempt = 0; placed < FORMATIONS[c] && attempt < FORMATIONS[c] * 20; attempt++) {
				// A position on the floor plan of the chamber (not too close to the walls)
				double fx = random.nextDouble() * 2 - 1, fz = random.nextDouble() * 2 - 1;
				double q = fx * fx + fz * fz;
				if (q > 0.65) {
					continue;
				}
				double x = ch[0] + fx * ch[3], z = ch[2] + fz * ch[5];
				double half = ch[4] * Math.sqrt(1 - q);
				double ceiling = ch[1] + half, floor = ch[1] - half, gap = 2 * half;
				// Thicker formations in the higher chambers
				double scale = 0.7 + gap / 60;
				double kind = random.nextDouble();
				List<Formation> candidates = new ArrayList<>();
				if (kind < 0.4) {
					// A stalactite: slender, hanging from the ceiling
					candidates.add(new Formation(c, x, ceiling + EMBED, z, gap * (0.3 + 0.4 * random.nextDouble()), scale * (1.7 + 1.5 * random.nextDouble()), -1, false));
				} else if (kind < 0.8) {
					// A stalagmite: thicker and blunter, growing from the floor
					candidates.add(new Formation(c, x, floor - EMBED, z, gap * (0.2 + 0.35 * random.nextDouble()), scale * (2.5 + 2 * random.nextDouble()), 1, false));
				} else {
					// A column: a stalactite and a stalagmite grown together
					double r = scale * (2.2 + 1.5 * random.nextDouble());
					candidates.add(new Formation(c, x, ceiling + EMBED, z, gap * 0.58, r, -1, true));
					candidates.add(new Formation(c, x, floor - EMBED, z, gap * 0.58, r * 1.3, 1, true));
				}
				// Only with the bases in the rock (not below a shaft or in a passage): nothing floats
				boolean inRock = true;
				for (Formation f : candidates) {
					inRock &= caves(f.x, f.base, f.z) > 1.5;
				}
				if (inRock) {
					list.addAll(candidates);
					placed++;
				}
			}
		}
		return list;
	}

	/** The field of the whole stack: positive in the rock (formations == null: the caves without formations). */
	public static float[] createField(List<Formation> formations) {
		float[] field = new float[NX * NY * NZ];
		for (int z = 0; z < NZ; z++) {
			for (int y = 0; y < NY; y++) {
				for (int x = 0; x < NX; x++) {
					double[] p = position(x, y, z);
					field[x + y * NX + z * NX * NY] = (float) Math.min(block(p[0], p[1], p[2]), rock(p[0], p[1], p[2], formations));
				}
			}
		}
		return field;
	}

	/* The position relative to the center of the block (x, up, z) of a voxel */
	static double[] position(int x, int y, int z) {
		return new double[] { x - (NX - 1) / 2.0, (NY - 1) / 2.0 - y, z - (NZ - 1) / 2.0 };
	}

	/* The block: positive inside (about the distance near the surface) */
	static double block(double x, double up, double z) {
		double s = Math.pow(Math.abs(x / BLOCK_X), BLOCK_POWER) + Math.pow(Math.abs(up / BLOCK_UP), BLOCK_POWER) + Math.pow(Math.abs(z / BLOCK_Z), BLOCK_POWER);
		return (1 - Math.pow(s, 1 / BLOCK_POWER)) * Math.min(BLOCK_X, Math.min(BLOCK_UP, BLOCK_Z));
	}

	/* The caves without formations: positive in the rock */
	static double caves(double x, double up, double z) {
		double cave = Double.MAX_VALUE;
		for (double[] c : CHAMBERS) {
			cave = smoothMin(cave, ellipsoid(x - c[0], up - c[1], z - c[2], c[3], c[4], c[5]), CAVE_BLEND);
		}
		for (double[] c : OPENINGS) {
			cave = smoothMin(cave, ellipsoid(x - c[0], up - c[1], z - c[2], c[3], c[4], c[5]), CAVE_BLEND);
		}
		for (double[] t : PASSAGES) {
			cave = smoothMin(cave, capsule(x, up, z, t), CAVE_BLEND);
		}
		return cave;
	}

	/* The rock around the caves and the formations in them: positive in the rock */
	static double rock(double x, double up, double z, List<Formation> formations) {
		double cave = caves(x, up, z);
		if (formations == null || cave > 8) {
			return cave;
		}
		double inside = -Double.MAX_VALUE;
		for (Formation f : formations) {
			inside = Math.max(inside, -f.distance(x, up, z));
		}
		/* The smooth maximum (rounded joints at the bases of the formations) */
		return -smoothMin(-cave, -inside, FORMATION_BLEND);
	}

	/* The signed distance to an ellipsoid (approximately, I. Quilez; negative inside) */
	static double ellipsoid(double x, double y, double z, double a, double b, double c) {
		double k0 = Math.sqrt(sq(x / a) + sq(y / b) + sq(z / c));
		double k1 = Math.sqrt(sq(x / (a * a)) + sq(y / (b * b)) + sq(z / (c * c)));
		return k1 == 0 ? -Math.min(a, Math.min(b, c)) : k0 * (k0 - 1) / k1;
	}

	/* The signed distance to a capsule (a passage: start, end, radius) */
	static double capsule(double x, double up, double z, double[] t) {
		double ax = t[3] - t[0], ay = t[4] - t[1], az = t[5] - t[2];
		double px = x - t[0], py = up - t[1], pz = z - t[2];
		double h = Math.max(0, Math.min(1, (px * ax + py * ay + pz * az) / (ax * ax + ay * ay + az * az)));
		return Math.sqrt(sq(px - ax * h) + sq(py - ay * h) + sq(pz - az * h)) - t[6];
	}

	/* The smooth minimum (a polynomial, k: the width of the blend) */
	static double smoothMin(double a, double b, double k) {
		double h = Math.max(k - Math.abs(a - b), 0) / k;
		return Math.min(a, b) - h * h * k / 4;
	}

	static double sq(double v) {
		return v * v;
	}

	/* ---------------------------- The expected values ---------------------------- */

	/*
	 * The sums of the field in a region (x, up, z: from - to): [0] the rock
	 * voxels, [1] the surface area of the outside, [2] the surface area of the
	 * cave walls (coarea formula: the gradient in the band |f| < 0.5), [3] the
	 * voxels of the open space in the block
	 */
	static double[] sums(float[] f, double x0, double x1, double up0, double up1, double z0, double z1) {
		double[] s = new double[4];
		for (int z = 1; z < NZ - 1; z++) {
			for (int y = 1; y < NY - 1; y++) {
				for (int x = 1; x < NX - 1; x++) {
					double[] p = position(x, y, z);
					if (p[0] < x0 || p[0] >= x1 || p[1] < up0 || p[1] >= up1 || p[2] < z0 || p[2] >= z1) {
						continue;
					}
					int i = x + y * NX + z * NX * NY;
					if (f[i] > 0) {
						s[0]++;
					} else if (block(p[0], p[1], p[2]) > 0) {
						s[3]++;
					}
					if (Math.abs(f[i]) < 0.5) {
						double gx = (f[i + 1] - f[i - 1]) / 2.0, gy = (f[i + NX] - f[i - NX]) / 2.0;
						double gz = (f[i + NX * NY] - f[i - NX * NY]) / 2.0;
						double g = Math.sqrt(gx * gx + gy * gy + gz * gz);
						/* The outside: where the block is the nearer surface */
						if (block(p[0], p[1], p[2]) < caves(p[0], p[1], p[2])) {
							s[1] += g;
						} else {
							s[2] += g;
						}
					}
				}
			}
		}
		return s;
	}

	/** Prints the expected results of the measurements. */
	public static void printExpected(float[] field, List<Formation> formations) {
		double inf = 1e9;
		double[] all = sums(field, -inf, inf, -inf, inf, -inf, inf);
		double[] plain = sums(createField(null), -inf, inf, -inf, inf, -inf, inf);
		double[] sc = CHAMBERS[SEALED];
		double m = 6;
		double[] sealed = sums(field, sc[0] - sc[3] - m, sc[0] + sc[3] + m, sc[1] - sc[4] - m, sc[1] + sc[4] + m, sc[2] - sc[5] - m, sc[2] + sc[5] + m);
		double h = ROUGH_SIDE / 2;
		double[] top = sums(field, ROUGH_TOP[0] - h, ROUGH_TOP[0] + h, 0, inf, ROUGH_TOP[1] - h, ROUGH_TOP[1] + h);
		double[] hall = sums(field, ROUGH_HALL[0] - h, ROUGH_HALL[0] + h, -inf, CHAMBERS[0][1], ROUGH_HALL[1] - h, ROUGH_HALL[1] + h);
		int stalactites = 0, stalagmites = 0, columns = 0;
		for (Formation f : formations) {
			if (f.column) {
				columns++;
			} else if (f.direction < 0) {
				stalactites++;
			} else {
				stalagmites++;
			}
		}
		double cx = (NX - 1) / 2.0, cy = (NY - 1) / 2.0, cz = (NZ - 1) / 2.0;
		double flat = ROUGH_SIDE * ROUGH_SIDE;
		System.out.println("A block of limestone with a cave system (all values in voxels):");
		System.out.printf("  %d stalactites, %d stalagmites and %d columns in %d chambers%n", stalactites, stalagmites, columns / 2, CHAMBERS.length);
		System.out.printf("  Rock: volume %.0f, surface %.0f (the outside %.0f, the cave walls %.0f)%n", all[0], all[1] + all[2], all[1], all[2]);
		System.out.printf("  The cave walls without the formations: %.0f, the formations add %.0f %%%n", plain[2], 100 * (all[2] / plain[2] - 1));
		System.out.printf("  Sealed chamber (center x %.0f, y %.0f, z %.0f in the stack): volume %.0f, surface %.0f%n", sc[0] + cx, cy - sc[1], sc[2] + cz, sealed[3], sealed[2]);
		System.out.printf("  Rugosity (surface / flat area of a square of %.0f x %.0f): the top %.2f (x %.0f, z %.0f),%n", ROUGH_SIDE, ROUGH_SIDE, (top[1] + top[2]) / flat, ROUGH_TOP[0] + cx, ROUGH_TOP[1] + cz);
		System.out.printf("  the floor of the great hall below the doline %.2f (x %.0f, z %.0f)%n", hall[2] / flat, ROUGH_HALL[0] + cx, ROUGH_HALL[1] + cz);
		System.out.println("The highest stalagmites below the doline (the base and the tip in voxels of the stack x, y, z):");
		List<Formation> below = new ArrayList<>();
		double[] shaft = PASSAGES[DOLINE_SHAFT];
		for (Formation f : formations) {
			if (f.direction > 0 && !f.column && f.chamber == 0 && Math.hypot(f.x - shaft[0], f.z - shaft[2]) < shaft[6]) {
				below.add(f);
			}
		}
		below.sort((a, b) -> Double.compare(b.length, a.length));
		for (int i = 0; i < Math.min(3, below.size()); i++) {
			Formation f = below.get(i);
			double base = f.base + EMBED, tip = base + f.length;
			System.out.printf("  %4.1f high: base (%.0f, %.0f, %.0f) - tip (%.0f, %.0f, %.0f)%n", f.length, f.x + cx, cy - base, f.z + cz, f.x + cx, cy - tip, f.z + cz);
		}
		System.out.println("The measured values differ a little: the surface consists of flat triangles, the polygon tool measures the");
		System.out.println("surface which faces the camera, and the base of a formation is rounded into the floor.");
	}
}
