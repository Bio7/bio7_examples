package simulation;

import java.util.ArrayList;

import com.eco.bio7.simulation.Action;
import com.eco.bio7.simulation.Param;
import com.eco.bio7.simulation.ValueGridModel;

/**
 * A school of fish in 2D (a continuous swarm model after Couzin et al. 2002):
 * each fish reacts to its neighbors in three zones around it:
 * <ul>
 * <li>the zone of repulsion (radius 1): it turns away from fish which are too
 * close (this has priority),</li>
 * <li>the zone of orientation (the width "Alignment zone"): it aligns with the
 * direction of these fish,</li>
 * <li>the zone of attraction (the width "Attraction zone"): it turns towards
 * these fish.</li>
 * </ul>
 * A fish can't see behind it (a blind angle of 90 degrees), turns at most a
 * few degrees per step and has a little noise in its direction. The width of
 * the alignment zone changes the collective state of the school: a swarm (0: no
 * alignment, a loose, unordered group), a mill (about 1 - 5: a torus, the fish
 * circle around an empty center) or a parallel school (about 12 and more: all
 * swim in one direction; between, the school often splits into groups). Two order
 * parameters measure the state: the polarization (1: all fish swim in the same
 * direction) and the milling (1: all circle around the center of the school).
 * Change the alignment zone while the model runs: the school keeps its state
 * for a while (a collective memory, as in the paper).
 * <p>
 * The space is continuous and wraps around at the edges (no walls). The image
 * has one color only, so no grid is visible: the fish are triangles colored by
 * their heading (drawPolygon), the state and a legend are ImageJ overlays
 * (drawTextOverlay, drawRectOverlay: sharp at each zoom). A shark (optional)
 * hunts the nearest fish, the fish flee from it; a click moves the shark.
 * <p>
 * Charts: the polarization and the milling (a line chart), the state of the
 * school as an XY chart (polarization against milling: the swarm is near 0, 0,
 * the mill at the top left, the parallel school at the right) and the headings
 * of the fish (a bar chart with the colors of the fish).
 */
public class FishSchool extends ValueGridModel {

	/* The space (cells, wraps around) and the radius of the zone of repulsion */
	static final int W = 80, H = 50;
	static final double REPULSION = 1;
	/* The field of view of a fish (degrees): 270, a blind angle of 90 behind it */
	static final double VIEW = 270;
	/* The colors of the eight directions (N, NE, E, SE, S, SW, W, NW) */
	static final String[] COLORS = { "#ff6b6b", "#ffa94d", "#ffd43b", "#a9e34b", "#38d9a9", "#4dabf7", "#9775fa", "#f783ac" };
	static final String[] DIRECTIONS = { "N", "NE", "E", "SE", "S", "SW", "W", "NW" };

	@Param(label = "Fish", min = 20, max = 300, restart = true, group = "School")
	int fish = 120;

	@Param(label = "Alignment zone (width)", min = 0, max = 15, step = 0.1, group = "Zones")
	double alignment = 2;

	@Param(label = "Attraction zone (width)", min = 1, max = 20, step = 0.5, group = "Zones")
	double attraction = 12;

	@Param(label = "Speed (cells per step)", min = 0.1, max = 1, step = 0.05, group = "Fish")
	double speed = 0.35;

	@Param(label = "Turning (degrees per step)", min = 1, max = 30, step = 1, group = "Fish")
	double maxTurn = 10;

	@Param(label = "Noise (degrees)", min = 0, max = 20, step = 0.5, group = "Fish")
	double jitter = 3;

	@Param(label = "Shark", group = "Shark")
	boolean shark = false;

	@Param(label = "Flight distance from the shark", min = 2, max = 15, step = 0.5, group = "Shark")
	double flight = 7;

	/** A fish (or the shark): the position and the heading (degrees, 0 up, clockwise). */
	static class Fish {
		double x, y, heading, next;

		Fish(double x, double y, double heading) {
			this.x = x;
			this.y = y;
			this.heading = heading;
		}
	}

	ArrayList<Fish> school = new ArrayList<>();
	Fish predator = new Fish(5, 5, 90);

	public void init() {
		size(W, H);
		/* One color: the water (no visible grid) */
		range(0, 1);
		colorMap("#0b2233", "#0b2233");
		school = new ArrayList<>();
		/* The fish start close together with random headings */
		for (int i = 0; i < fish; i++) {
			double a = random(0, 360), d = Math.sqrt(random()) * 7;
			school.add(new Fish(W / 2.0 + d * sinDeg(a), H / 2.0 - d * cosDeg(a), random(0, 360)));
		}
		predator = new Fish(5, 5, 135);
		show();
	}

	public void step() {
		for (Fish f : school) {
			f.next = decide(f);
		}
		for (Fish f : school) {
			f.heading = f.next;
			move(f, speed);
		}
		if (shark) {
			hunt();
		}
		show();
	}

	/* The new heading of a fish: the zones of repulsion, orientation and attraction (or the flight) */
	double decide(Fish f) {
		double rx = 0, ry = 0, ox = sinDeg(f.heading), oy = -cosDeg(f.heading), ax = 0, ay = 0;
		int nr = 0, na = 0;
		double zoo = REPULSION + alignment, zoa = zoo + attraction;
		for (Fish g : school) {
			if (g == f) {
				continue;
			}
			double dx = delta(g.x - f.x, W), dy = delta(g.y - f.y, H);
			double d = Math.sqrt(dx * dx + dy * dy);
			if (d >= zoa || d == 0 || !seen(f, dx, dy)) {
				continue;
			}
			if (d < REPULSION) {
				rx -= dx / d;
				ry -= dy / d;
				nr++;
			} else if (d < zoo) {
				ox += sinDeg(g.heading);
				oy -= cosDeg(g.heading);
			} else {
				ax += dx / d;
				ay += dy / d;
				na++;
			}
		}
		double dx, dy;
		if (shark && distance2(f, predator) < flight * flight) {
			/* The flight from the shark has priority */
			dx = -delta(predator.x - f.x, W);
			dy = -delta(predator.y - f.y, H);
		} else if (nr > 0) {
			dx = rx;
			dy = ry;
		} else {
			/* The mean of the orientation (with the own direction) and the attraction, each normalized */
			double lo = Math.sqrt(ox * ox + oy * oy), la = Math.sqrt(ax * ax + ay * ay);
			dx = ox / lo;
			dy = oy / lo;
			if (na > 0 && la > 0) {
				dx = 0.5 * (dx + ax / la);
				dy = 0.5 * (dy + ay / la);
			}
		}
		double wanted = (dx == 0 && dy == 0) ? f.heading : headingOf(dx, -dy);
		return turn(f.heading, wanted, maxTurn) + randomGaussian(0, jitter);
	}

	/* The shark: turns towards the nearest fish (slower than the fish, but a bit faster) */
	void hunt() {
		Fish best = null;
		double bestD = Double.MAX_VALUE;
		for (Fish f : school) {
			double d = distance2(predator, f);
			if (d < bestD) {
				bestD = d;
				best = f;
			}
		}
		if (best != null) {
			double wanted = headingOf(delta(best.x - predator.x, W), -delta(best.y - predator.y, H));
			predator.heading = turn(predator.heading, wanted, 4);
		}
		move(predator, speed * 1.15);
	}

	/* Turns from the heading towards the wanted heading by at most max degrees */
	double turn(double heading, double wanted, double max) {
		double diff = ((wanted - heading) % 360 + 540) % 360 - 180;
		return (heading + clamp(diff, -max, max) + 360) % 360;
	}

	/* True if the fish sees the point (dx, dy): not in the blind angle behind it */
	boolean seen(Fish f, double dx, double dy) {
		double diff = ((headingOf(dx, -dy) - f.heading) % 360 + 540) % 360 - 180;
		return Math.abs(diff) <= VIEW / 2;
	}

	/* Moves in the heading (0 up, clockwise; y down in the image) and wraps around */
	void move(Fish f, double s) {
		f.x = wrapAround(f.x + s * sinDeg(f.heading), W);
		f.y = wrapAround(f.y - s * cosDeg(f.heading), H);
	}

	/* The shortest difference of two coordinates in a space which wraps around */
	double delta(double d, double size) {
		if (d > size / 2) {
			return d - size;
		}
		if (d < -size / 2) {
			return d + size;
		}
		return d;
	}

	double distance2(Fish a, Fish b) {
		double dx = delta(b.x - a.x, W), dy = delta(b.y - a.y, H);
		return dx * dx + dy * dy;
	}

	/* The direction (0 - 7) of a heading */
	int sector(double heading) {
		return (int) Math.floor(((heading + 22.5) % 360) / 45) % 8;
	}

	/* The fish (triangles), the shark, the overlays and the charts of the step */
	void show() {
		double[] counts = new double[8];
		for (Fish f : school) {
			int s = sector(f.heading);
			counts[s]++;
			triangle(f, 0.9, 0.35, COLORS[s]);
		}
		if (shark) {
			triangle(predator, 2.6, 0.9, "#d0d7de");
			drawCircle(predator.x, predator.y, flight, null, "#d0d7de55");
		}
		/* The order parameters: the polarization and the milling (around the center of the school) */
		double vx = 0, vy = 0;
		double sx = 0, cx = 0, sy = 0, cy = 0;
		for (Fish f : school) {
			vx += sinDeg(f.heading);
			vy -= cosDeg(f.heading);
			/* The center in a space which wraps around: the mean of the angles */
			sx += Math.sin(2 * Math.PI * f.x / W);
			cx += Math.cos(2 * Math.PI * f.x / W);
			sy += Math.sin(2 * Math.PI * f.y / H);
			cy += Math.cos(2 * Math.PI * f.y / H);
		}
		int n = school.size();
		double polarization = n == 0 ? 0 : Math.sqrt(vx * vx + vy * vy) / n;
		double mx = wrapAround(Math.atan2(sx, cx) / (2 * Math.PI) * W, W), my = wrapAround(Math.atan2(sy, cy) / (2 * Math.PI) * H, H);
		double m = 0;
		for (Fish f : school) {
			double rx = delta(f.x - mx, W), ry = delta(f.y - my, H), r = Math.sqrt(rx * rx + ry * ry);
			if (r > 0) {
				/* The cross product of the direction to the fish and its heading */
				m += (rx * -cosDeg(f.heading) - ry * sinDeg(f.heading)) / r;
			}
		}
		double milling = n == 0 ? 0 : Math.abs(m) / n;
		String state = polarization > 0.65 ? "parallel school" : milling > 0.4 ? "mill (torus)" : "swarm";
		drawTextOverlay(1, 2.2, "Step " + t + ": " + state, "#ffffff", 1.6);
		drawTextOverlay(1, 4.2, "Polarization " + Math.round(polarization * 100) / 100.0 + ", milling " + Math.round(milling * 100) / 100.0, "#c9d6df", 1.2);
		/* The legend of the colors (the directions) */
		for (int i = 0; i < 8; i++) {
			drawRectOverlay(W - 17.5 + i * 2.1, H - 3.2, 1.6, 1.2, COLORS[i], null);
			drawTextOverlay(W - 17.5 + i * 2.1, H - 3.6, DIRECTIONS[i], "#c9d6df", 0.9);
		}
		chart("Order", "Polarization", polarization);
		chart("Order", "Milling", milling);
		chartXY("State of the school", "Polarization - milling", polarization, milling);
		chartBars("Headings", DIRECTIONS, counts);
		chartColors("Headings", COLORS);
		chartColors("Order", "#4dabf7", "#ffa94d");
		record("Polarization", polarization);
		record("Milling", milling);
	}

	/* A fish as a triangle: the tip in the heading (length and half width in cells) */
	void triangle(Fish f, double length, double width, String color) {
		double hx = sinDeg(f.heading), hy = -cosDeg(f.heading);
		double[] xs = { f.x + hx * length, f.x - hx * length * 0.6 - hy * width, f.x - hx * length * 0.6 + hy * width };
		double[] ys = { f.y + hy * length, f.y - hy * length * 0.6 + hx * width, f.y - hy * length * 0.6 - hx * width };
		drawPolygon(xs, ys, color, null);
	}

	/** A click: the shark at the position (and on). */
	public void click(double x, double y) {
		shark = true;
		predator.x = x;
		predator.y = y;
	}

	@Action(label = "Scatter the school", group = "School")
	public void scatter() {
		for (Fish f : school) {
			f.x = random(0, W);
			f.y = random(0, H);
			f.heading = random(0, 360);
		}
	}
}
