package simulation;

import java.util.ArrayList;

import com.eco.bio7.simulation.Action;
import com.eco.bio7.simulation.Agent;
import com.eco.bio7.simulation.AgentModel;
import com.eco.bio7.simulation.Param;

/**
 * A coral reef in 3D: corals, algae and herbivorous fish (after the ideas of
 * Mumby et al. 2007 on the phase shifts of reefs). A step is a month. Corals and
 * algae compete for the space of the floor (patches of 2.5 x 2.5 m): the corals
 * grow slowly and settle (recruit) on free space, the algae grow fast, cover the
 * free space and overgrow the corals. The fish (parrotfish, surgeonfish) graze
 * the algae and keep space free for the corals; they swim to the patches with
 * much algae, multiply with the food and the shelter of the corals and are
 * removed by the fishing.
 * <p>
 * The warm water bleaches the corals (above 29.5 degrees, a heat wave adds 2.5
 * degrees for six months): a bleached coral doesn't grow and dies if the heat
 * lasts, else it recovers. Branching and table corals are sensitive, massive
 * corals tolerant. With enough grazers the reef recovers after a heat wave;
 * with strong fishing the algae take the free space and the reef shifts to an
 * algae reef (compare both in the phase plane: coral against algae cover).
 * With little fishing (0.1 per year) the reef recovers from a heat wave in
 * about 20 years; with 0.2 per year it loses a third of its corals and stays
 * there (a hysteresis: the heat wave shifts the reef for good).
 * <p>
 * Drawing (3D shapes and agents): the sand (drawBox), the algae on the patches
 * (drawPolygon3), the branching corals (branches of drawPillar with tips of
 * drawSphere), the massive corals (half buried drawSphere), the table corals (a
 * stalk and a flat plate of drawPolygon3), bleached corals in white, the fish as
 * gliders (the agents, with shadows) and the temperature (drawText). A click on
 * the floor plants a coral fragment (restoration). Charts: the cover of corals
 * and algae, the fish, the phase plane (XY) and the colonies (bars).
 */
public class CoralReef extends AgentModel<CoralReef.Fish> {

	/* The reef (m), the patches of the floor */
	static final double W = 40, H = 30, TOP = 12, TILE = 2.5;
	static final int NX = 16, NY = 12;
	/* The coral types: branching, massive, table */
	static final String[] TYPES = { "Branching", "Massive", "Table" };
	static final String[] CORAL_COLORS = { "#ff8a65", "#c9a227", "#4db6ac" };
	static final double[] CORAL_GROWTH = { 0.012, 0.004, 0.015 };
	static final double[] CORAL_MAX = { 1.2, 1.5, 1.8 };
	static final double[] HEAT_SENSITIVITY = { 1.5, 0.6, 1.3 };
	static final String BLEACHED = "#f4f1ea";
	static final double BLEACHING = 29.5, HEAT_WAVE = 2.5;

	@Param(label = "Herbivorous fish at the start", min = 0, max = 150, restart = true, group = "Start")
	int fishStart = 70;

	@Param(label = "Coral colonies at the start", min = 0, max = 150, restart = true, group = "Start")
	int coralsStart = 120;

	@Param(label = "Fishing (part of the fish per year)", min = 0, max = 0.9, step = 0.05, group = "People")
	double fishing = 0.1;

	@Param(label = "Water temperature (deg C)", min = 26, max = 31, step = 0.1, group = "Climate")
	double temperature = 28.5;

	@Param(label = "Algae growth (nutrients)", min = 0.02, max = 0.4, step = 0.01, group = "Algae")
	double algaeGrowth = 0.15;

	@Param(label = "Grazing per fish", min = 0, max = 0.2, step = 0.005, group = "Algae")
	double bite = 0.05;

	/** A fish (the agent): its heading and the color of its species. */
	public static class Fish extends Agent {
		double dir, climb;

		Fish(double x, double y, double z, double dir, String color) {
			super(x, y, z);
			this.dir = dir;
			this.color = color;
		}
	}

	/** A coral colony: the position, the type, the radius (m), the months bleached. */
	static class Colony {
		double x, y, radius, phase;
		int type, bleached;
		boolean dead;

		Colony(double x, double y, int type, double radius, double phase) {
			this.x = x;
			this.y = y;
			this.type = type;
			this.radius = radius;
			this.phase = phase;
		}
	}

	ArrayList<Colony> corals = new ArrayList<>();
	/* The algae cover of the patches (0 - 1) */
	double[] algae = new double[NX * NY];
	/* The months of the heat wave which are left */
	int heatWave;

	public void init() {
		box(W, H, TOP);
		agentShape = "glider";
		agentRadius = 0.55;
		shadows = true;
		floor = "none";
		corals = new ArrayList<>();
		algae = new double[NX * NY];
		for (int i = 0; i < algae.length; i++) {
			algae[i] = random(0, 0.15);
		}
		heatWave = 0;
		for (int i = 0; i < coralsStart; i++) {
			corals.add(new Colony(random(1, W - 1), random(1, H - 1), randomInt(3), random(0.4, 1.4), random(0, 360)));
		}
		agents.clear();
		for (int i = 0; i < fishStart; i++) {
			agents.add(newFish(random(0, W), random(0, H)));
		}
		show();
	}

	Fish newFish(double x, double y) {
		return new Fish(x, y, random(1.5, 6), random(0, 360), chance(0.5) ? "#26c6da" : "#ffd54f");
	}

	public void step() {
		double water = temperature + (heatWave > 0 ? HEAT_WAVE : 0);
		if (heatWave > 0) {
			heatWave--;
		}
		double stress = Math.max(0, water - BLEACHING);
		double[] coralCover = coverOfPatches();
		/* The fish on each patch graze the algae */
		int[] fishOn = new int[NX * NY];
		for (Fish f : agents) {
			swim(f);
			fishOn[patchOf(f.x, f.y)]++;
		}
		double meanCoral = 0;
		for (int i = 0; i < algae.length; i++) {
			double free = Math.max(0, 1 - coralCover[i] - algae[i]);
			double grown = algaeGrowth * algae[i] * free + 0.003 * free;
			double grazed = Math.min(algae[i] + grown, bite * fishOn[i]);
			algae[i] = clamp(algae[i] + grown - grazed, 0, 1 - coralCover[i]);
			meanCoral += coralCover[i] / algae.length;
		}
		/* The corals: bleaching, growth, overgrowth by algae */
		for (Colony c : corals) {
			int patch = patchOf(c.x, c.y);
			double a = algae[patch];
			/* The pressure of the algae: the part of the space around the coral which they hold */
			double pressure = clamp(a / Math.max(0.05, 1 - coralCover[patch]), 0, 1);
			if (c.bleached > 0) {
				c.bleached++;
				if (stress > 0 && chance(0.12 * stress * HEAT_SENSITIVITY[c.type])) {
					c.dead = true;
				} else if (stress == 0 && chance(0.1)) {
					c.bleached = 0;
				}
			} else if (stress > 0 && chance(0.2 * stress * HEAT_SENSITIVITY[c.type])) {
				c.bleached = 1;
			} else {
				c.radius += CORAL_GROWTH[c.type] * (1 - c.radius / CORAL_MAX[c.type]) * (1 - a);
			}
			/* Algae overgrow the corals: they shrink and may die */
			if (pressure > 0.5) {
				c.radius *= 1 - 0.012 * pressure;
				if (chance(0.006 * pressure) || c.radius < 0.08) {
					c.dead = true;
				}
			}
		}
		ArrayList<Colony> alive = new ArrayList<>();
		for (Colony c : corals) {
			if (!c.dead) {
				alive.add(c);
			}
		}
		corals = alive;
		/* Coral recruitment on free space without algae (the larvae from the reef and from outside) */
		for (int i = 0; i < algae.length; i++) {
			double free = Math.max(0, 1 - coralCover[i] - algae[i]);
			if (corals.size() < 400 && chance(0.01 * free * (0.15 + 3 * meanCoral))) {
				double x = (i % NX + random()) * TILE, y = (i / NX + random()) * TILE;
				corals.add(new Colony(x, y, randomInt(3), 0.1, random(0, 360)));
			}
		}
		fishPopulation(meanCoral);
		show();
	}

	/* The births (with food and shelter: the carrying capacity grows with the corals) and the fishing */
	void fishPopulation(double meanCoral) {
		double meanAlgae = 0;
		for (double a : algae) {
			meanAlgae += a / algae.length;
		}
		int n = agents.size();
		double capacity = 30 + 250 * meanCoral;
		double births = 0.03 * n * (1 - n / capacity) * (meanAlgae / (0.05 + meanAlgae));
		int born = births > 0 ? randomPoisson(births) : 0;
		ArrayList<Fish> left = new ArrayList<>();
		for (Fish f : agents) {
			/* Fishing per month; a natural mortality above the capacity */
			if (!chance(fishing / 12) && !(n > capacity && chance(0.01))) {
				left.add(f);
			}
		}
		for (int i = 0; i < born; i++) {
			left.add(newFish(random(0, W), random(0, H)));
		}
		agents.clear();
		agents.addAll(left);
	}

	/* A fish: turns towards the patch with the most algae nearby, stays in the water of the reef */
	void swim(Fish f) {
		double best = -1, bestDir = f.dir;
		for (int k = 0; k < 4; k++) {
			double d = f.dir + random(-70, 70);
			double px = f.x + 4 * sinDeg(d), py = f.y + 4 * cosDeg(d);
			if (px > 0 && px < W && py > 0 && py < H) {
				double a = algae[patchOf(px, py)];
				if (a > best) {
					best = a;
					bestDir = d;
				}
			}
		}
		f.dir = best < 0 ? f.dir + 150 : f.dir + clamp(((bestDir - f.dir) % 360 + 540) % 360 - 180, -25, 25);
		f.x = clamp(f.x + 0.6 * sinDeg(f.dir), 0.2, W - 0.2);
		f.y = clamp(f.y + 0.6 * cosDeg(f.dir), 0.2, H - 0.2);
		/* Up and down between the corals and the surface */
		f.climb = clamp(f.climb + randomGaussian(0, 0.08), -0.25, 0.25);
		f.z = clamp(f.z + f.climb, 1.2, TOP - 3);
		if (f.z <= 1.2 || f.z >= TOP - 3) {
			f.climb = -f.climb;
		}
	}

	int patchOf(double x, double y) {
		int i = (int) clamp(Math.floor(x / TILE), 0, NX - 1), j = (int) clamp(Math.floor(y / TILE), 0, NY - 1);
		return j * NX + i;
	}

	/* The coral cover of the patches (the area of the colonies on the patch of their center) */
	double[] coverOfPatches() {
		double[] cover = new double[NX * NY];
		for (Colony c : corals) {
			int i = patchOf(c.x, c.y);
			cover[i] = Math.min(1, cover[i] + Math.PI * c.radius * c.radius / (TILE * TILE));
		}
		return cover;
	}

	/* The 3D drawing and the charts of the month */
	void show() {
		drawBox(0, 0, -0.3, W, H, 0.3, "#d8c9a3", null);
		/* The algae on the patches */
		double meanAlgae = 0;
		for (int i = 0; i < algae.length; i++) {
			double a = algae[i];
			meanAlgae += a / algae.length;
			if (a > 0.1) {
				double x = (i % NX) * TILE, y = (i / NX) * TILE;
				String c = a > 0.6 ? "#4b6b1a" : a > 0.3 ? "#6b8e23" : "#9bb06a";
				drawPolygon3(new double[] { x, x + TILE, x + TILE, x }, new double[] { y, y, y + TILE, y + TILE }, new double[] { 0.02, 0.02, 0.02, 0.02 }, c, null);
			}
		}
		double[] counts = new double[4];
		for (Colony c : corals) {
			String color = c.bleached > 0 ? BLEACHED : CORAL_COLORS[c.type];
			counts[c.bleached > 0 ? 3 : c.type]++;
			double r = c.radius;
			if (c.type == 0) {
				/* Branching: five branches around a center, spheres at the tips */
				drawPillar(c.x, c.y, 0.06 + 0.05 * r, r * 1.3, color);
				for (int k = 0; k < 5; k++) {
					double a = c.phase + k * 72, bx = c.x + 0.55 * r * sinDeg(a), by = c.y + 0.55 * r * cosDeg(a);
					double h = r * (0.8 + 0.25 * Math.sin(k * 1.7 + c.phase));
					drawPillar(bx, by, 0.04 + 0.04 * r, h, color);
					drawSphere(bx, by, h, 0.06 + 0.06 * r, color);
				}
			} else if (c.type == 1) {
				/* Massive: a half buried sphere */
				drawSphere(c.x, c.y, 0, r * 0.9, color);
			} else {
				/* Table: a stalk and a flat plate (an octagon) */
				double h = 0.25 + 0.6 * r;
				drawPillar(c.x, c.y, 0.06 + 0.06 * r, h, color);
				double[] xs = new double[8], ys = new double[8], zs = new double[8];
				for (int k = 0; k < 8; k++) {
					xs[k] = c.x + r * sinDeg(c.phase + k * 45);
					ys[k] = c.y + r * cosDeg(c.phase + k * 45);
					zs[k] = h;
				}
				drawPolygon3(xs, ys, zs, color, "#2f7f77");
			}
		}
		double[] cover = coverOfPatches();
		double coral = 0;
		for (double v : cover) {
			coral += v / cover.length;
		}
		double water = temperature + (heatWave > 0 ? HEAT_WAVE : 0);
		drawText(1, H - 1, "Month " + t + ": " + Math.round(water * 10) / 10.0 + " deg C" + (heatWave > 0 ? " (heat wave)" : ""), water > BLEACHING ? "#d32f2f" : "#0d47a1", 1, TOP - 1);
		chart("Cover (%)", "Corals", 100 * coral);
		chart("Cover (%)", "Algae", 100 * meanAlgae);
		chartColors("Cover (%)", "#ff8a65", "#6b8e23");
		chart("Fish", "Herbivorous fish", agents.size());
		chartXY("Phase plane", "Coral cover - algae cover (%)", 100 * coral, 100 * meanAlgae);
		chartBars("Colonies", new String[] { "Branching", "Massive", "Table", "Bleached" }, counts);
		chartColors("Colonies", "#ff8a65", "#c9a227", "#4db6ac", "#cfcac0");
		record("Coral cover (%)", 100 * coral);
		record("Algae cover (%)", 100 * meanAlgae);
		record("Fish", agents.size());
	}

	/** A click on the floor: a coral fragment (restoration) of a random type. */
	public void click(double x, double y) {
		corals.add(new Colony(x, y, randomInt(3), 0.25, random(0, 360)));
	}

	@Action(label = "Heat wave (6 months)", group = "Climate")
	public void heatWaveAction() {
		heatWave = 6;
	}
}
