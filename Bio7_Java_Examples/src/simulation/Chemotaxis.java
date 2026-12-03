package simulation;

import java.util.ArrayList;

import com.eco.bio7.simulation.Action;
import com.eco.bio7.simulation.Param;
import com.eco.bio7.simulation.ValueGridModel;

/**
 * Chemotaxis of bacteria (a continuous 2D model): bacteria like Escherichia
 * coli swim in a Petri dish towards drops of a nutrient with the run and tumble
 * strategy (after Berg and Brown 1972). A bacterium swims straight (a run) and
 * now and then tumbles: it turns to a new random direction (about 68 degrees).
 * It can't sense the direction of the gradient, only if the concentration rose
 * since the last step, relative to the concentration (a temporal comparison):
 * while it rises, it tumbles less often, so the runs up the gradient get
 * longer. This biased random walk brings the bacteria to the food.
 * <p>
 * The positions, the directions and the drops are continuous (no cells): the
 * concentration at a point is the sum of the drops, each a Gaussian bell
 * (amount * exp(-d^2 / (2 sigma^2))). The image only shows this concentration
 * as a background. The bacteria take up the nutrient (the drops shrink), gain
 * energy, divide at an energy of 2 and starve at 0. The drops also fade slowly.
 * New drops fall into the dish now and then; a click adds a drop.
 * <p>
 * Compare the bacteria with and without chemotaxis (the checkbox): without it
 * they are random walkers. The accumulation index (the mean concentration at the
 * bacteria / the mean concentration in the dish) is about 1 for random walkers
 * and about 2 with chemotaxis. With growth, chemotaxis pays: the drops are
 * scarce, the chemotactic bacteria find them sooner and keep about three times
 * as many bacteria as the random walkers (until they use up the drops). An
 * experiment:
 *
 * <pre>
 * Experiment.Table t = new Experiment(Chemotaxis.class)
 * 		.paramValues("chemotaxis", true, false)
 * 		.steps(1000).repetitions(5).every(50)
 * 		.run();
 * </pre>
 *
 * Drawing: the dish (drawCircle), the drops (the circle shrinks with the amount
 * left), the bacteria (running: white,
 * tumbling: orange), the tracks of some bacteria (drawPath) and a text. Charts:
 * the bacteria, the nutrient, the accumulation index and the lengths of the
 * runs (chartBars).
 */
public class Chemotaxis extends ValueGridModel {

	/* The size of the image (cells) and the dish: center and radius */
	static final int W = 120, H = 80;
	static final double CX = 60, CY = 40, R = 38;
	/* The most bacteria (no division above) and the bacteria with a track */
	static final int MAX_BACTERIA = 1500, TRACKS = 12, TRACK_LENGTH = 60;

	@Param(label = "Bacteria at the start", min = 20, max = 600, restart = true, group = "Start")
	int bacteria = 150;

	@Param(label = "Drops at the start", min = 1, max = 8, restart = true, group = "Start")
	int drops = 3;

	@Param(label = "Chemotaxis (sense the change)", group = "Bacteria")
	boolean chemotaxis = true;

	@Param(label = "Run speed (cells per step)", min = 0.1, max = 1.5, step = 0.05, group = "Bacteria")
	double speed = 0.6;

	@Param(label = "Tumble probability", min = 0.02, max = 0.6, step = 0.01, group = "Bacteria")
	double tumbleRate = 0.25;

	@Param(label = "Sensitivity to a rise", min = 0, max = 60, step = 1, group = "Bacteria")
	double sensitivity = 30;

	@Param(label = "Growth and division", group = "Bacteria")
	boolean growth = true;

	@Param(label = "Uptake (per step)", min = 0, max = 0.05, step = 0.002, group = "Nutrient")
	double uptake = 0.02;

	@Param(label = "New drops (per 100 steps)", min = 0, max = 5, step = 0.5, group = "Nutrient")
	double newDrops = 1;

	@Param(label = "Show the tracks", group = "Display")
	boolean tracks = true;

	/** A drop of the nutrient: the position, the amount (1 at the start) and the width of the bell. */
	static class Drop {
		double x, y, amount, sigma;

		Drop(double x, double y, double amount, double sigma) {
			this.x = x;
			this.y = y;
			this.amount = amount;
			this.sigma = sigma;
		}
	}

	/** A bacterium: the position, the heading (degrees, 0 up), the concentration of the last step, the energy and the steps of the current run. */
	static class Bacterium {
		double x, y, heading, lastC, energy;
		int run;
		boolean tumbled;
		ArrayList<Double> trackX, trackY;

		Bacterium(double x, double y, double heading, double energy) {
			this.x = x;
			this.y = y;
			this.heading = heading;
			this.energy = energy;
		}
	}

	ArrayList<Drop> dropList = new ArrayList<>();
	ArrayList<Bacterium> cells = new ArrayList<>();
	/* The lengths of the finished runs (steps): 1-2, 3-5, 6-10, 11-20, 21+ */
	double[] runBins = new double[5];

	public void init() {
		size(W, H);
		range(-0.15, 1);
		colorMap("#0b1016", "#142a33", "#2f6f73", "#9fd1a3", "#f4e8a4");
		dropList = new ArrayList<>();
		for (int i = 0; i < drops; i++) {
			addRandomDrop();
		}
		cells = new ArrayList<>();
		for (int i = 0; i < bacteria; i++) {
			/* All start in a small area at the left of the dish */
			double a = random(0, 360), d = Math.sqrt(random()) * 6;
			Bacterium b = new Bacterium(CX - R * 0.6 + d * sinDeg(a), CY - d * cosDeg(a), random(0, 360), random(0.8, 1.2));
			b.lastC = concentration(b.x, b.y);
			if (i < TRACKS) {
				b.trackX = new ArrayList<>();
				b.trackY = new ArrayList<>();
			}
			cells.add(b);
		}
		runBins = new double[5];
		show();
	}

	public void step() {
		ArrayList<Bacterium> born = new ArrayList<>();
		for (Bacterium b : cells) {
			swim(b);
			if (growth) {
				eat(b);
				if (b.energy >= 2 && cells.size() + born.size() < MAX_BACTERIA) {
					b.energy /= 2;
					Bacterium c = new Bacterium(b.x, b.y, random(0, 360), b.energy);
					c.lastC = b.lastC;
					born.add(c);
				}
			}
		}
		ArrayList<Bacterium> alive = new ArrayList<>();
		for (Bacterium b : cells) {
			if (!growth || b.energy > 0) {
				alive.add(b);
			}
		}
		for (Bacterium b : born) {
			alive.add(b);
		}
		cells = alive;
		/* The drops fade slowly (decay); used up drops disappear, new drops fall into the dish */
		ArrayList<Drop> left = new ArrayList<>();
		for (Drop d : dropList) {
			d.amount *= 0.998;
			if (d.amount > 0.05) {
				left.add(d);
			}
		}
		dropList = left;
		if (chance(newDrops / 100)) {
			addRandomDrop();
		}
		show();
	}

	/*
	 * A run or a tumble: the tumble probability falls while the concentration
	 * rises. The bacteria sense the relative change (as E. coli: Weber's law), so
	 * they also follow the weak gradient far from a drop.
	 */
	void swim(Bacterium b) {
		double c = concentration(b.x, b.y);
		double rise = (c - b.lastC) / (b.lastC + 0.01);
		b.lastC = c;
		double p = tumbleRate;
		if (chemotaxis && rise > 0) {
			p = tumbleRate * Math.exp(-sensitivity * rise);
		}
		b.tumbled = chance(p);
		if (b.tumbled) {
			/* A tumble: a new direction, about 68 degrees to the left or the right */
			b.heading += (chance(0.5) ? 1 : -1) * randomGaussian(68, 25);
			countRun(b.run);
			b.run = 0;
		} else {
			/* A run: straight, with a small rotational diffusion */
			b.heading += randomGaussian(0, 4);
			b.run++;
		}
		b.heading = (b.heading % 360 + 360) % 360;
		double nx = b.x + speed * sinDeg(b.heading), ny = b.y - speed * cosDeg(b.heading);
		if (distance(nx, ny, CX, CY) > R - 0.5) {
			/* The wall of the dish: turn inwards */
			b.heading = (headingOf(CX - b.x, b.y - CY) + random(-70, 70) + 360) % 360;
		} else {
			b.x = nx;
			b.y = ny;
		}
		if (b.trackX != null) {
			b.trackX.add(b.x);
			b.trackY.add(b.y);
			if (b.trackX.size() > TRACK_LENGTH) {
				b.trackX.remove(0);
				b.trackY.remove(0);
			}
		}
	}

	/* The uptake of the nutrient of all drops at the position; the cost of living */
	void eat(Bacterium b) {
		for (Drop d : dropList) {
			double taken = uptake * d.amount * bell(d, b.x, b.y);
			b.energy += taken;
			d.amount -= taken * 0.004;
		}
		b.energy -= 0.006;
	}

	/* The concentration at a point: the sum of the bells of the drops */
	double concentration(double x, double y) {
		double c = 0;
		for (Drop d : dropList) {
			c += d.amount * bell(d, x, y);
		}
		return c;
	}

	double bell(Drop d, double x, double y) {
		double d2 = sq(x - d.x) + sq(y - d.y);
		return Math.exp(-d2 / (2 * d.sigma * d.sigma));
	}

	/* A drop of the nutrient at a point */
	void addDrop(double x, double y) {
		dropList.add(new Drop(x, y, 1, random(5, 9)));
	}

	/* A drop at a random point of the dish (not too close to the wall) */
	void addRandomDrop() {
		double a = random(0, 360), d = Math.sqrt(random()) * R * 0.8;
		addDrop(CX + d * sinDeg(a), CY - d * cosDeg(a));
	}

	void countRun(int steps) {
		int bin = steps <= 2 ? 0 : steps <= 5 ? 1 : steps <= 10 ? 2 : steps <= 20 ? 3 : 4;
		runBins[bin]++;
	}

	/* The background (the concentration in the dish), the drawing and the charts of the step */
	void show() {
		double sumDish = 0;
		int nDish = 0;
		for (int y = 0; y < H; y++) {
			for (int x = 0; x < W; x++) {
				double px = x + 0.5, py = y + 0.5;
				if (distance(px, py, CX, CY) <= R) {
					double c = concentration(px, py);
					set(x, y, Math.min(c, 1));
					sumDish += c;
					nDish++;
				} else {
					set(x, y, -0.15);
				}
			}
		}
		drawCircle(CX, CY, R, null, "#c9d6df");
		for (Drop d : dropList) {
			/* The circle shrinks with the amount left */
			drawCircle(d.x, d.y, 1 + d.sigma * 0.6 * Math.sqrt(d.amount), null, "#f4e8a4aa");
		}
		if (tracks) {
			for (Bacterium b : cells) {
				if (b.trackX != null && b.trackX.size() > 1) {
					double[] xs = new double[b.trackX.size()], ys = new double[b.trackY.size()];
					for (int i = 0; i < xs.length; i++) {
						xs[i] = b.trackX.get(i);
						ys[i] = b.trackY.get(i);
					}
					drawPath(xs, ys, "#ffffff66", 1.5);
				}
			}
		}
		double sumC = 0;
		for (Bacterium b : cells) {
			drawCircle(b.x, b.y, 0.45, b.tumbled ? "#ff8a50" : "#e8f1f2", null);
			sumC += concentration(b.x, b.y);
		}
		double food = 0;
		for (Drop d : dropList) {
			food += d.amount;
		}
		int n = cells.size();
		double dishMean = nDish == 0 ? 0 : sumDish / nDish;
		double index = n == 0 || dishMean <= 1e-9 ? 0 : sumC / n / dishMean;
		drawText(2, 4, "Step " + t + ": " + n + " bacteria, " + dropList.size() + " drops" + (chemotaxis ? "" : " (random walk)"), "#ffffff", 1.6);
		chart("Bacteria", n);
		chart("Nutrient", "Food in the drops", food);
		chart("Accumulation", "Concentration at the bacteria / dish mean", index);
		chartBars("Run lengths (steps)", new String[] { "1-2", "3-5", "6-10", "11-20", "21+" }, runBins);
		record("Bacteria", n);
		record("Accumulation index", index);
	}

	/** A click: a drop of the nutrient at the position (in the dish). */
	public void click(double x, double y) {
		if (distance(x, y, CX, CY) < R - 2) {
			addDrop(x, y);
		}
	}

	@Action(label = "Add a drop")
	public void dropAction() {
		addRandomDrop();
	}
}
