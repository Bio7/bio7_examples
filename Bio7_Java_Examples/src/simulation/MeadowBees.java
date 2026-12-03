package simulation;

import java.util.ArrayList;

import com.eco.bio7.simulation.Action;
import com.eco.bio7.simulation.Agent;
import com.eco.bio7.simulation.AgentModel;
import com.eco.bio7.simulation.Param;

/**
 * Honey bees forage in a meadow (a 3D agent model): the bees of a hive search
 * flower patches, collect the nectar of the flowers and bring it home. A bee is
 * <ul>
 * <li>a scout: it flies a random search over the meadow until it finds a flower
 * with nectar,</li>
 * <li>a forager: it visits the flowers of its patch (the nearest flowers with
 * nectar, mostly of the same species: the flower constancy) until its crop is
 * full,</li>
 * <li>a returning bee: it flies home, unloads the nectar and dances (the waggle
 * dance) if the trip was good: the better the patch, the longer the dance,</li>
 * <li>a bee in the hive: it flies back to its patch, follows a dance to a patch
 * of another bee (recruitment) or scouts.</li>
 * </ul>
 * The flower patches lie far from the hive and are hard to find. The flowers
 * refill their nectar slowly; three species differ in the nectar per flower and
 * the refill rate (cornflower, buttercup, clover), a patch has mostly one
 * species and some of the others. The dances
 * send the bees to the best patches; without dances (the checkbox) the bees
 * find them only by scouting (with the dances the hive gets about 30 % more
 * nectar, compare it in an Experiment with paramValues("dances", true, false)).
 * A visit of a bee which came from a flower of the
 * same species pollinates the flower: the flower constancy of the bees makes the
 * pollination efficient.
 * <p>
 * Drawing: the meadow (drawBox), the hive (boxes and a roof of drawPolygon3),
 * the flowers (stems: drawPillar, heads: drawSphere; pale when empty), the
 * flight tracks of some bees (drawPath3) and the bees (the agents: colored by
 * their state, with shadows). A click plants a new flower patch; the camera can
 * follow a bee. Charts: the nectar in the hive, the bees in each state, the
 * visits of the flower species (bars) and the pollinated flowers.
 */
public class MeadowBees extends AgentModel<MeadowBees.Bee> {

	/* The meadow (m) and the hive */
	static final double W = 100, H = 70, TOP = 15, HIVE_X = 8, HIVE_Y = 35, CRUISE = 3.5;
	static final int TRACKS = 6, TRACK_LENGTH = 200;
	/* The states of a bee */
	static final int IN_HIVE = 0, SCOUT = 1, TO_PATCH = 2, FORAGING = 3, RETURNING = 4;
	static final String[] STATE_COLORS = { "#9e9e9e", "#ff922b", "#ffd43b", "#fab005", "#e8590c" };
	/* The flower species: the name, the color, the nectar per flower and the refill per step */
	static final String[] SPECIES = { "Cornflower", "Buttercup", "Clover" };
	static final String[] FLOWER_COLORS = { "#4c6ef5", "#fcc419", "#e64980" };
	static final double[] NECTAR = { 1.0, 0.5, 1.6 };
	static final double[] REFILL = { 0.012, 0.03, 0.005 };

	@Param(label = "Bees", min = 5, max = 150, restart = true, group = "Hive")
	int bees = 40;

	@Param(label = "Flower patches", min = 2, max = 12, restart = true, group = "Meadow")
	int patches = 5;

	@Param(label = "Waggle dance (recruitment)", group = "Hive")
	boolean dances = true;

	@Param(label = "Flower constancy", min = 0, max = 1, step = 0.05, group = "Bees")
	double constancy = 0.8;

	@Param(label = "Flight speed (m per step)", min = 0.2, max = 1.5, step = 0.05, group = "Bees")
	double flightSpeed = 0.6;

	@Param(label = "Refill of the nectar (factor)", min = 0, max = 3, step = 0.1, group = "Meadow")
	double refill = 1;

	@Param(label = "Show the flight tracks", group = "Display")
	boolean tracks = true;

	@Param(label = "Camera follows a bee", group = "Display")
	boolean follow = false;

	/** A flower: the position, the height of the stem, the species and its nectar. */
	static class Flower {
		double x, y, stem, nectar;
		int species;
		boolean pollinated;

		Flower(double x, double y, double stem, int species, double nectar) {
			this.x = x;
			this.y = y;
			this.stem = stem;
			this.species = species;
			this.nectar = nectar;
		}
	}

	/** A dance in the hive: the patch, its quality and the steps it lasts. */
	static class Dance {
		double x, y, quality;
		int steps;

		Dance(double x, double y, double quality, int steps) {
			this.x = x;
			this.y = y;
			this.quality = quality;
			this.steps = steps;
		}
	}

	/** A bee: the state, the heading, the target, the load, the patch it knows and the trip. */
	public static class Bee extends Agent {
		int state = IN_HIVE, wait, lastSpecies = -1, tripSteps;
		double dir, tx, ty, tz, load, patchX, patchY, patchQuality;
		boolean knowsPatch;
		Flower flower;
		ArrayList<Double> trackX, trackY, trackZ;

		Bee(double x, double y, double z) {
			super(x, y, z);
		}
	}

	ArrayList<Flower> flowers = new ArrayList<>();
	ArrayList<Dance> danceFloor = new ArrayList<>();
	double hiveNectar;
	double[] visits = new double[3];

	public void init() {
		box(W, H, TOP);
		agentRadius = 0.35;
		shadows = true;
		floor = "none";
		flowers = new ArrayList<>();
		danceFloor = new ArrayList<>();
		hiveNectar = 0;
		visits = new double[3];
		for (int i = 0; i < patches; i++) {
			addPatch(random(40, W - 6), random(6, H - 6), i % 3);
		}
		agents.clear();
		for (int i = 0; i < bees; i++) {
			Bee b = new Bee(HIVE_X, HIVE_Y, 1.5);
			b.wait = randomInt(40);
			if (i < TRACKS) {
				b.trackX = new ArrayList<>();
				b.trackY = new ArrayList<>();
				b.trackZ = new ArrayList<>();
			}
			agents.add(b);
		}
		show();
	}

	public void step() {
		for (Flower f : flowers) {
			f.nectar = Math.min(NECTAR[f.species], f.nectar + REFILL[f.species] * NECTAR[f.species] * refill);
		}
		for (Bee b : agents) {
			if (b.state == IN_HIVE) {
				inHive(b);
			} else if (b.state == SCOUT) {
				scout(b);
			} else if (b.state == TO_PATCH) {
				toPatch(b);
			} else if (b.state == FORAGING) {
				forage(b);
			} else {
				home(b);
			}
			if (b.state != IN_HIVE) {
				b.tripSteps++;
			}
			if (b.trackX != null) {
				b.trackX.add(b.x);
				b.trackY.add(b.y);
				b.trackZ.add(b.z);
				if (b.trackX.size() > TRACK_LENGTH) {
					b.trackX.remove(0);
					b.trackY.remove(0);
					b.trackZ.remove(0);
				}
			}
		}
		ArrayList<Dance> going = new ArrayList<>();
		for (Dance d : danceFloor) {
			d.steps--;
			if (d.steps > 0) {
				going.add(d);
			}
		}
		danceFloor = going;
		show();
	}

	/* In the hive: unloads, then flies to its patch, follows a dance or scouts */
	void inHive(Bee b) {
		b.x = HIVE_X;
		b.y = HIVE_Y;
		b.z = 1.5;
		if (b.wait > 0) {
			b.wait--;
			return;
		}
		b.tripSteps = 0;
		if (b.knowsPatch) {
			b.state = TO_PATCH;
			return;
		}
		Dance d = chooseDance();
		if (d != null && chance(0.8)) {
			b.patchX = d.x + random(-1.5, 1.5);
			b.patchY = d.y + random(-1.5, 1.5);
			b.knowsPatch = true;
			b.state = TO_PATCH;
		} else {
			b.state = SCOUT;
			b.dir = random(0, 360);
		}
	}

	/* A dance of the dance floor, the better patches more likely (null: none) */
	Dance chooseDance() {
		if (!dances || danceFloor.isEmpty()) {
			return null;
		}
		double[] w = new double[danceFloor.size()];
		for (int i = 0; i < w.length; i++) {
			w[i] = danceFloor.get(i).quality;
		}
		return danceFloor.get(randomWeighted(w));
	}

	/* A scout: a correlated random flight; a flower with nectar nearby makes it a forager */
	void scout(Bee b) {
		b.dir += randomGaussian(0, 18);
		double nx = b.x + flightSpeed * sinDeg(b.dir), ny = b.y + flightSpeed * cosDeg(b.dir);
		if (nx < 1 || nx > W - 1 || ny < 1 || ny > H - 1) {
			b.dir += 180;
		} else {
			b.x = nx;
			b.y = ny;
		}
		b.z += (CRUISE - b.z) * 0.1;
		Flower f = nearestFlower(b, 2.5, -1);
		if (f != null) {
			b.patchX = f.x;
			b.patchY = f.y;
			b.knowsPatch = true;
			b.state = FORAGING;
			b.flower = f;
		} else if (b.tripSteps > 300) {
			b.state = RETURNING;
		}
	}

	/* Flies to the known patch */
	void toPatch(Bee b) {
		if (flyTo(b, b.patchX, b.patchY, CRUISE)) {
			b.state = FORAGING;
			b.flower = null;
		}
	}

	/* Visits the flowers of the patch until the crop is full or no flower with nectar is near */
	void forage(Bee b) {
		if (b.flower == null) {
			int prefer = chance(constancy) ? b.lastSpecies : -1;
			b.flower = nearestFlower(b, 6, prefer);
			if (b.flower == null && prefer >= 0) {
				b.flower = nearestFlower(b, 6, -1);
			}
			if (b.flower == null) {
				/* An empty patch: home (with what it has); a bee without nectar forgets the patch */
				if (b.load < 0.3) {
					b.knowsPatch = false;
				}
				b.state = RETURNING;
				return;
			}
		}
		Flower f = b.flower;
		if (flyTo(b, f.x, f.y, f.stem + 0.3)) {
			double taken = Math.min(1 - b.load, f.nectar);
			f.nectar -= taken;
			b.load += taken;
			visits[f.species]++;
			if (b.lastSpecies == f.species) {
				f.pollinated = true;
			}
			b.lastSpecies = f.species;
			b.patchX = f.x;
			b.patchY = f.y;
			b.flower = null;
			if (b.load >= 0.95) {
				b.state = RETURNING;
			}
		}
		if (b.tripSteps > 600) {
			b.state = RETURNING;
		}
	}

	/* Flies home, unloads and dances (the better the trip, the longer) */
	void home(Bee b) {
		if (flyTo(b, HIVE_X, HIVE_Y, 1.5)) {
			hiveNectar += b.load;
			double quality = b.load / Math.max(30, b.tripSteps) * 100;
			if (dances && b.knowsPatch && b.load > 0.5) {
				danceFloor.add(new Dance(b.patchX, b.patchY, quality, (int) (quality * 60)));
			}
			b.patchQuality = quality;
			b.load = 0;
			b.state = IN_HIVE;
			b.wait = 10 + randomInt(10);
		}
	}

	/* One step of flight to a point at the height z (cruising between); true on arrival */
	boolean flyTo(Bee b, double x, double y, double z) {
		double dx = x - b.x, dy = y - b.y, d = Math.sqrt(dx * dx + dy * dy);
		double s = flightSpeed;
		if (d <= s && Math.abs(b.z - z) < 0.4) {
			b.x = x;
			b.y = y;
			b.z = z;
			return true;
		}
		if (d > s) {
			/* A little wobble in the flight */
			double a = headingOf(dx, dy) + randomGaussian(0, 8);
			b.x += s * sinDeg(a);
			b.y += s * cosDeg(a);
		} else {
			b.x = x;
			b.y = y;
		}
		/* Cruising height on the way, the target height near the target */
		double wanted = d > 3 ? CRUISE : z;
		b.z += clamp(wanted - b.z, -0.35, 0.35);
		return false;
	}

	/* The nearest flower with nectar within the radius (of the species, -1: any) */
	Flower nearestFlower(Bee b, double radius, int species) {
		Flower best = null;
		double bestD = radius;
		for (Flower f : flowers) {
			if (f.nectar < 0.08 || (species >= 0 && f.species != species)) {
				continue;
			}
			double d = distance3(b.x, b.y, 0, f.x, f.y, 0);
			if (d < bestD) {
				bestD = d;
				best = f;
			}
		}
		return best;
	}

	/* A patch of 16 flowers: mostly of one species, some of the others (a mixed patch) */
	void addPatch(double x, double y, int species) {
		for (int i = 0; i < 16; i++) {
			double a = random(0, 360), d = Math.sqrt(random()) * 4;
			double fx = clamp(x + d * sinDeg(a), 1, W - 1), fy = clamp(y + d * cosDeg(a), 1, H - 1);
			int s = chance(0.6) ? species : randomInt(3);
			flowers.add(new Flower(fx, fy, random(0.7, 1.4), s, NECTAR[s] * random(0.3, 1)));
		}
	}

	/* The 3D drawing and the charts of the step */
	void show() {
		cameraFollow(follow ? 0 : -1);
		drawBox(0, 0, -0.3, W, H, 0.3, "#6a8f3a", null);
		/* The hive: two boxes and a roof */
		drawBox(HIVE_X - 1.8, HIVE_Y - 1.5, 0, 3.6, 3, 0.6, "#6d4c41", null);
		drawBox(HIVE_X - 1.5, HIVE_Y - 1.2, 0.6, 3, 2.4, 1.4, "#e0b562", "#8d6e3f");
		drawBox(HIVE_X - 1.5, HIVE_Y - 1.2, 2.0, 3, 2.4, 1.4, "#d9a94e", "#8d6e3f");
		drawPolygon3(new double[] { HIVE_X - 1.8, HIVE_X + 1.8, HIVE_X + 1.8, HIVE_X - 1.8 }, new double[] { HIVE_Y - 1.5, HIVE_Y - 1.5, HIVE_Y, HIVE_Y }, new double[] { 3.4, 3.4, 4.3, 4.3 }, "#b23a2b", null);
		drawPolygon3(new double[] { HIVE_X - 1.8, HIVE_X + 1.8, HIVE_X + 1.8, HIVE_X - 1.8 }, new double[] { HIVE_Y, HIVE_Y, HIVE_Y + 1.5, HIVE_Y + 1.5 }, new double[] { 4.3, 4.3, 3.4, 3.4 }, "#b23a2b", null);
		int pollinated = 0;
		for (Flower f : flowers) {
			drawPillar(f.x, f.y, 0.06, f.stem, "#2f6b2f");
			/* The head: the full color with nectar, pale when empty */
			boolean full = f.nectar > 0.5 * NECTAR[f.species];
			drawSphere(f.x, f.y, f.stem, full ? 0.45 : 0.32, full ? FLOWER_COLORS[f.species] : "#d8d2c4");
			if (f.pollinated) {
				pollinated++;
			}
		}
		int[] inState = new int[5];
		for (Bee b : agents) {
			b.color = STATE_COLORS[b.state];
			inState[b.state]++;
			if (tracks && b.trackX != null && b.trackX.size() > 1) {
				int n = b.trackX.size();
				double[] xs = new double[n], ys = new double[n], zs = new double[n];
				for (int i = 0; i < n; i++) {
					xs[i] = b.trackX.get(i);
					ys[i] = b.trackY.get(i);
					zs[i] = b.trackZ.get(i);
				}
				drawPath3(xs, ys, zs, "#fff3bf", 1.5);
			}
		}
		chart("Nectar in the hive", "Nectar", hiveNectar);
		chart("Bees", "Scouts", inState[SCOUT]);
		chart("Bees", "Foragers", inState[TO_PATCH] + inState[FORAGING]);
		chart("Bees", "Returning", inState[RETURNING]);
		chart("Bees", "In the hive", inState[IN_HIVE]);
		chartColors("Bees", "#ff922b", "#fab005", "#e8590c", "#9e9e9e");
		chartBars("Visits of the flowers", SPECIES, visits);
		chartColors("Visits of the flowers", FLOWER_COLORS);
		chart("Pollination", "Pollinated flowers (%)", flowers.isEmpty() ? 0 : 100.0 * pollinated / flowers.size());
		record("Nectar in the hive", hiveNectar);
		record("Pollinated flowers (%)", flowers.isEmpty() ? 0 : 100.0 * pollinated / flowers.size());
	}

	/** A click on the meadow: a new flower patch (of a random species). */
	public void click(double x, double y) {
		addPatch(x, y, randomInt(3));
	}

	@Action(label = "New flower patch", group = "Meadow")
	public void newPatch() {
		addPatch(random(40, W - 6), random(6, H - 6), randomInt(3));
	}
}
