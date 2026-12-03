package simulation;

import java.util.ArrayList;

import com.eco.bio7.simulation.Action;
import com.eco.bio7.simulation.Agent;
import com.eco.bio7.simulation.AgentModel;
import com.eco.bio7.simulation.Param;

/**
 * Forest succession in 3D (a gap model, like JABOWA and SORTIE): trees on a plot
 * of 100 x 100 m compete for light. A step is a year. Each tree has a diameter
 * (cm); its height and the radius of its crown follow from the diameter (the
 * allometry of its species). The light of a tree is reduced by the crowns of the
 * taller trees around it. The trees grow with their light (each species with
 * its own light response), die of age, weakness (little growth) or a storm, and
 * produce seedlings around them, which only establish with enough light on the
 * ground.
 * <p>
 * Three species with different strategies:
 * <ul>
 * <li>Birch (Betula pendula): a pioneer, grows fast, needs much light, short
 * life, seeds fly far,</li>
 * <li>Spruce (Picea abies): grows tall, tolerates some shade,</li>
 * <li>Beech (Fagus sylvatica): grows slowly, tolerates deep shade, lives long,
 * heavy seeds (near the mother tree).</li>
 * </ul>
 * The plot starts as a field: the seeds rain in from outside. Birch forms the
 * first forest, spruce and beech grow up in its shade and replace it (the
 * succession). Storms and a click (felling the trees around the point) open gaps
 * in which the birch comes back.
 * <p>
 * Drawing (3D shapes of the agent model, no agents): the ground (drawBox), the
 * trunks (drawPillar), the crowns of birch and beech (drawSphere at the height of
 * the crown), the spruces (drawCone), dead trees as gray snags, the gap of the
 * last storm (drawPath3). Charts: the basal area of the species (m^2/ha), the
 * height classes (bars), the self-thinning (XY: stems per ha against the mean
 * diameter).
 */
public class ForestSuccession extends AgentModel<Agent> {

	/* The plot (m) and the most trees (no seedlings above) */
	static final double SIZE = 100, TOP = 45;
	static final int MAX_TREES = 900;
	/* The species: birch, spruce, beech */
	static final String[] NAMES = { "Birch", "Spruce", "Beech" };
	static final String[] CROWN = { "#9ccc65", "#1f5a46", "#3f8f3a" };
	static final String[] TRUNK = { "#ece8dc", "#6d4c41", "#9e9e95" };
	/* The maximal height (m), the maximal diameter (cm), the growth rate, the light response (k, minimum), the maximal age */
	static final double[] H_MAX = { 26, 40, 38 };
	static final double[] D_MAX = { 50, 90, 110 };
	static final double[] GROWTH = { 2.0, 1.25, 0.95 };
	static final double[] LIGHT_K = { 3.0, 4.5, 7.0 };
	static final double[] LIGHT_MIN = { 0.30, 0.14, 0.05 };
	static final double[] AGE_MAX = { 90, 250, 320 };
	/* The seeds: the dispersal distance (m), the seedlings per adult tree and year, the light needed on the ground */
	static final double[] DISPERSAL = { 35, 20, 9 };
	static final double[] FECUNDITY = { 1.2, 0.5, 0.45 };
	static final double[] GROUND_LIGHT = { 0.45, 0.2, 0.06 };

	@Param(label = "Seed rain (seedlings per year)", min = 0, max = 20, step = 0.5, group = "Start")
	double seedRain = 4;

	@Param(label = "Birch in the seed rain", min = 0, max = 1, step = 0.05, group = "Start")
	double birchShare = 0.6;

	@Param(label = "Storms (per 100 years)", min = 0, max = 10, step = 0.5, group = "Disturbance")
	double storms = 1.5;

	@Param(label = "Storm size (m)", min = 5, max = 40, step = 1, group = "Disturbance")
	double stormSize = 18;

	@Param(label = "Shading by the crowns", min = 0.2, max = 4, step = 0.1, group = "Light")
	double shading = 2;

	@Param(label = "Show the seedlings", group = "Display")
	boolean seedlings = true;

	/** A tree: the position, the species (0 - 2), the diameter (cm), the age, the light and the years of weakness. */
	static class Tree {
		double x, y, diameter, age, light;
		int species, weak;
		boolean dead;
		int deadYears;

		Tree(double x, double y, int species, double diameter) {
			this.x = x;
			this.y = y;
			this.species = species;
			this.diameter = diameter;
		}
	}

	ArrayList<Tree> trees = new ArrayList<>();
	ArrayList<Tree> snags = new ArrayList<>();
	/* The last storm: the center and the radius (0: none) */
	double stormX, stormY, stormR;

	public void init() {
		box(SIZE, SIZE, TOP);
		floor = "none";
		trees = new ArrayList<>();
		snags = new ArrayList<>();
		stormR = 0;
		/* A field with a few young trees */
		for (int i = 0; i < 25; i++) {
			trees.add(new Tree(random(0, SIZE), random(0, SIZE), chance(birchShare) ? 0 : 1 + randomInt(2), random(0.5, 3)));
		}
		show();
	}

	public void step() {
		computeLight();
		ArrayList<Tree> born = new ArrayList<>();
		for (Tree tr : trees) {
			grow(tr);
			reproduce(tr, born);
		}
		/* The seed rain from outside */
		int rain = randomPoisson(seedRain);
		for (int i = 0; i < rain; i++) {
			int s = chance(birchShare) ? 0 : 1 + randomInt(2);
			plantIfLight(random(0, SIZE), random(0, SIZE), s, born);
		}
		if (chance(storms / 100)) {
			storm(random(0, SIZE), random(0, SIZE), stormSize);
		}
		/* The dead trees become snags (for some years) */
		ArrayList<Tree> alive = new ArrayList<>();
		for (Tree tr : trees) {
			if (tr.dead) {
				if (height(tr) > 4) {
					snags.add(tr);
				}
			} else {
				alive.add(tr);
			}
		}
		for (Tree tr : born) {
			if (alive.size() < MAX_TREES) {
				alive.add(tr);
			}
		}
		trees = alive;
		ArrayList<Tree> standing = new ArrayList<>();
		for (Tree sn : snags) {
			sn.deadYears++;
			if (sn.deadYears < 15) {
				standing.add(sn);
			}
		}
		snags = standing;
		show();
	}

	/* The height (m) and the crown radius (m) of a tree: the allometry of its species */
	double height(Tree tr) {
		int s = tr.species;
		return 1.3 + (H_MAX[s] - 1.3) * (1 - Math.exp(-2.8 * tr.diameter / D_MAX[s]));
	}

	double crownRadius(Tree tr) {
		double f = tr.species == 1 ? 0.55 : tr.species == 0 ? 0.75 : 1.0;
		return f * (0.8 + 0.16 * Math.pow(tr.diameter, 0.85));
	}

	/*
	 * The light of each tree (1: full sun): reduced by the crowns of the taller
	 * trees which overlap its crown (the closer and the larger, the more shade);
	 * neighbors of about the same height compete from the side (a part of the
	 * shade)
	 */
	void computeLight() {
		int n = trees.size();
		double[] hs = new double[n], rs = new double[n];
		for (int i = 0; i < n; i++) {
			hs[i] = height(trees.get(i));
			rs[i] = crownRadius(trees.get(i));
		}
		for (int i = 0; i < n; i++) {
			Tree a = trees.get(i);
			double shade = 0;
			for (int j = 0; j < n; j++) {
				/* The weight of the height: 0 below 85 % of the height of the tree, 1 from 115 % */
				double above = j == i ? 0 : clamp((hs[j] - 0.85 * hs[i]) / (0.3 * hs[i]), 0, 1);
				if (above == 0) {
					continue;
				}
				Tree b = trees.get(j);
				double reach = rs[i] + rs[j];
				double dx = b.x - a.x, dy = b.y - a.y;
				if (Math.abs(dx) >= reach || Math.abs(dy) >= reach) {
					continue;
				}
				double d = Math.sqrt(dx * dx + dy * dy);
				if (d < reach) {
					/* The overlap and the size of the shading crown (a spruce casts denser shade) */
					double dense = b.species == 1 ? 1.25 : b.species == 0 ? 0.6 : 1.1;
					shade += above * (1 - d / reach) * Math.min(1.5, sq(rs[j] / rs[i])) * dense;
				}
			}
			a.light = Math.exp(-shading * shade);
		}
	}

	/* The light on the ground at a point (for a seedling) */
	double groundLight(double x, double y) {
		double shade = 0;
		for (Tree b : trees) {
			double r = crownRadius(b);
			if (height(b) < 2 || Math.abs(b.x - x) >= r || Math.abs(b.y - y) >= r) {
				continue;
			}
			double d = distance3(b.x, b.y, 0, x, y, 0);
			if (d < r) {
				shade += (1 - d / r) * (b.species == 1 ? 1.25 : b.species == 0 ? 0.6 : 1.1);
			}
		}
		return Math.exp(-shading * shade);
	}

	/* The growth of the diameter with the light; the mortality */
	void grow(Tree tr) {
		int s = tr.species;
		double response = Math.max(0, 1 - Math.exp(-LIGHT_K[s] * (tr.light - LIGHT_MIN[s])));
		double dd = GROWTH[s] * response * (1 - tr.diameter / D_MAX[s]);
		tr.diameter += Math.max(0, dd);
		tr.age++;
		tr.weak = dd < 0.1 * GROWTH[s] ? tr.weak + 1 : 0;
		/* Mortality: a background rate, the age and weakness (the shade-tolerant species endure longer) */
		double p = 0.004 + (tr.age > AGE_MAX[s] ? 0.1 : 0);
		if (tr.weak > (s == 2 ? 12 : s == 1 ? 7 : 3)) {
			p += 0.25;
		}
		if (chance(p)) {
			tr.dead = true;
		}
	}

	/* The seedlings of an adult tree around it (if there is enough light on the ground) */
	void reproduce(Tree tr, ArrayList<Tree> born) {
		int s = tr.species;
		if (tr.dead || height(tr) < 0.45 * H_MAX[s]) {
			return;
		}
		int n = randomPoisson(FECUNDITY[s]);
		for (int i = 0; i < n; i++) {
			double a = random(0, 360), d = randomExponential(1 / DISPERSAL[s]);
			double x = tr.x + d * sinDeg(a), y = tr.y + d * cosDeg(a);
			if (x >= 0 && x < SIZE && y >= 0 && y < SIZE) {
				plantIfLight(x, y, s, born);
			}
		}
	}

	void plantIfLight(double x, double y, int species, ArrayList<Tree> born) {
		if (trees.size() + born.size() < MAX_TREES && groundLight(x, y) > GROUND_LIGHT[species] * random(0.7, 1.3)) {
			born.add(new Tree(x, y, species, 0.3));
		}
	}

	/* A storm: fells the taller trees in a circle (the larger, the more likely) */
	void storm(double x, double y, double radius) {
		for (Tree tr : trees) {
			double d = distance3(tr.x, tr.y, 0, x, y, 0);
			if (d < radius && chance(clamp(height(tr) / 25, 0.15, 0.95))) {
				tr.dead = true;
			}
		}
		stormX = x;
		stormY = y;
		stormR = radius;
	}

	/* The 3D drawing and the charts of the year */
	void show() {
		drawBox(0, 0, -0.4, SIZE, SIZE, 0.4, "#5b6b2e", null);
		if (stormR > 0) {
			double[] xs = new double[37], ys = new double[37], zs = new double[37];
			for (int i = 0; i <= 36; i++) {
				xs[i] = clamp(stormX + stormR * sinDeg(i * 10), 0, SIZE);
				ys[i] = clamp(stormY + stormR * cosDeg(i * 10), 0, SIZE);
				zs[i] = 0.3;
			}
			drawPath3(xs, ys, zs, "#ffb74d", 2);
		}
		for (Tree sn : snags) {
			drawPillar(sn.x, sn.y, Math.max(0.15, sn.diameter / 120), height(sn) * 0.6, "#8a8a84");
		}
		double[] basal = new double[3];
		double[] classes = new double[5];
		int stems = 0;
		double sumD = 0;
		for (Tree tr : trees) {
			int s = tr.species;
			double h = height(tr), r = crownRadius(tr);
			basal[s] += Math.PI * sq(tr.diameter / 200) / (SIZE * SIZE / 10000);
			if (h >= 1.3 && tr.diameter >= 5) {
				stems++;
				sumD += tr.diameter;
				classes[(int) clamp(Math.floor(h / 10), 0, 4)]++;
			}
			if (h < 2) {
				if (seedlings) {
					drawPoint3(tr.x, tr.y, 0.4, 0.9, CROWN[s]);
				}
				continue;
			}
			/* The trunks are drawn a bit thicker than in nature (visible from afar) */
			double trunk = Math.max(0.12, tr.diameter / 120);
			if (s == 1) {
				drawPillar(tr.x, tr.y, trunk, h * 0.35, TRUNK[s]);
				drawCone(tr.x, tr.y, r, h, CROWN[s]);
			} else {
				double cr = Math.min(r, h * 0.38);
				drawPillar(tr.x, tr.y, trunk, h - cr, TRUNK[s]);
				drawSphere(tr.x, tr.y, h - cr, cr, tr.light < 0.25 ? "#7f9a4a" : CROWN[s]);
			}
		}
		chart("Basal area (m^2/ha)", "Birch", basal[0]);
		chart("Basal area (m^2/ha)", "Spruce", basal[1]);
		chart("Basal area (m^2/ha)", "Beech", basal[2]);
		chartColors("Basal area (m^2/ha)", "#9ccc65", "#1f5a46", "#3f8f3a");
		chartBars("Height classes (trees >= 5 cm)", new String[] { "0-10 m", "10-20 m", "20-30 m", "30-40 m", "40+ m" }, classes);
		double perHa = stems / (SIZE * SIZE / 10000);
		if (stems > 0) {
			chartXY("Self-thinning", "Stems per ha - mean diameter (cm)", perHa, sumD / stems);
		}
		record("Basal area birch", basal[0]);
		record("Basal area spruce", basal[1]);
		record("Basal area beech", basal[2]);
		record("Stems per ha", perHa);
	}

	/** A click on the floor: fells the trees in 10 m around the point (a gap). */
	public void click(double x, double y) {
		for (Tree tr : trees) {
			if (distance3(tr.x, tr.y, 0, x, y, 0) < 10) {
				tr.dead = true;
			}
		}
		stormX = x;
		stormY = y;
		stormR = 10;
		ArrayList<Tree> alive = new ArrayList<>();
		for (Tree tr : trees) {
			if (!tr.dead) {
				alive.add(tr);
			}
		}
		trees = alive;
	}

	@Action(label = "Storm", group = "Disturbance")
	public void stormAction() {
		storm(random(0, SIZE), random(0, SIZE), stormSize);
	}
}
