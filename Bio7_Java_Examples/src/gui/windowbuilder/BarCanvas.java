package gui.windowbuilder;

import org.eclipse.swt.SWT;
import org.eclipse.swt.graphics.Color;
import org.eclipse.swt.graphics.GC;
import org.eclipse.swt.graphics.Point;
import org.eclipse.swt.graphics.RGB;
import org.eclipse.swt.graphics.Rectangle;
import org.eclipse.swt.widgets.Canvas;
import org.eclipse.swt.widgets.Composite;

/**
 * A bar chart which paints itself (a custom widget for the WindowBuilder: it is
 * in the palette under "Choose component" and shown in the Design tab). The
 * painting is Java (a paint listener in the UI thread, double buffered); R and
 * Python only give the data with setValues, setLabels, setTitle and setSelected
 * (the canvas repaints itself) and get the bar under the mouse with getBarAt.
 * <p>
 * Used by BarChartPanel and the examples
 * Bio7_R_Examples/Bio7_API/24_WindowBuilder_Bar_Canvas.R and
 * Bio7_Python_Examples/Bio7_API/31_WindowBuilder_Bar_Canvas.py.
 */
public class BarCanvas extends Canvas {

	private static final int LEFT = 50, RIGHT = 15, TOP = 34, BOTTOM = 38;

	private double[] values = new double[0];
	private String[] labels = new String[0];
	private String title = "";
	private int selected = -1;
	private RGB barColor = new RGB(74, 144, 164);
	private RGB selectedColor = new RGB(229, 57, 53);

	public BarCanvas(Composite parent, int style) {
		super(parent, style | SWT.DOUBLE_BUFFERED);
		addPaintListener(e -> paint(e.gc));
	}

	/* The painting: the axis, the bars, the labels and the value of the selected bar */
	private void paint(GC gc) {
		Rectangle area = getClientArea();
		gc.setAntialias(SWT.ON);
		gc.setBackground(getBackground());
		gc.fillRectangle(area);
		Color text = getForeground();
		gc.setForeground(text);
		gc.drawText(title, LEFT, 8, true);
		int width = area.width - LEFT - RIGHT, height = area.height - TOP - BOTTOM;
		if (width <= 0 || height <= 0) {
			return;
		}
		double max = 0;
		for (double v : values) {
			max = Math.max(max, v);
		}
		max = niceMax(max);
		/* The axis with 5 ticks */
		gc.setAlpha(80);
		for (int k = 0; k <= 5; k++) {
			int y = TOP + height - (int) Math.round(height * k / 5.0);
			gc.drawLine(LEFT, y, LEFT + width, y);
		}
		gc.setAlpha(255);
		for (int k = 0; k <= 5; k++) {
			int y = TOP + height - (int) Math.round(height * k / 5.0);
			String tick = format(max * k / 5.0);
			Point size = gc.textExtent(tick);
			gc.drawText(tick, LEFT - size.x - 6, y - size.y / 2, true);
		}
		if (values.length == 0) {
			return;
		}
		/* The bars */
		double bw = (double) width / values.length;
		Color bar = new Color(getDisplay(), barColor), active = new Color(getDisplay(), selectedColor);
		for (int i = 0; i < values.length; i++) {
			int h = max > 0 ? (int) Math.round(height * Math.max(0, values[i]) / max) : 0;
			int x = LEFT + (int) Math.round(i * bw);
			int w = Math.max(1, (int) Math.round((i + 1) * bw) - (int) Math.round(i * bw) - 2);
			gc.setBackground(i == selected ? active : bar);
			gc.fillRectangle(x + 1, TOP + height - h, w, h);
			/* The labels below the bars (every n-th if they don't fit) */
			if (i < labels.length && labels[i] != null) {
				Point size = gc.textExtent(labels[i]);
				int step = Math.max(1, (int) Math.ceil((size.x + 6) / bw));
				if (i % step == 0) {
					gc.drawText(labels[i], x + (int) (bw / 2) - size.x / 2, TOP + height + 6, true);
				}
			}
		}
		/* The value of the selected bar above it */
		if (selected >= 0 && selected < values.length) {
			int h = max > 0 ? (int) Math.round(height * Math.max(0, values[selected]) / max) : 0;
			String value = format(values[selected]);
			Point size = gc.textExtent(value);
			int x = LEFT + (int) Math.round((selected + 0.5) * bw) - size.x / 2;
			gc.setForeground(active);
			gc.drawText(value, x, TOP + height - h - size.y - 2, true);
		}
		bar.dispose();
		active.dispose();
	}

	/* A round maximum of the axis (1, 2 or 5 times a power of 10) */
	private static double niceMax(double max) {
		if (max <= 0) {
			return 1;
		}
		double p = Math.pow(10, Math.floor(Math.log10(max)));
		for (double f : new double[] { 1, 2, 5, 10 }) {
			if (f * p >= max) {
				return f * p;
			}
		}
		return 10 * p;
	}

	private static String format(double v) {
		return v == Math.rint(v) && Math.abs(v) < 1e9 ? Long.toString((long) v) : String.format(java.util.Locale.ROOT, "%.2f", v);
	}

	/** The values of the bars (repaints the chart). */
	public void setValues(double[] values) {
		this.values = values == null ? new double[0] : values.clone();
		if (selected >= this.values.length) {
			selected = -1;
		}
		redraw();
	}

	/** The labels below the bars. */
	public void setLabels(String[] labels) {
		this.labels = labels == null ? new String[0] : labels.clone();
		redraw();
	}

	/** The title above the chart. */
	public void setTitle(String title) {
		this.title = title == null ? "" : title;
		redraw();
	}

	/** The selected bar (from 0, -1: none), painted in red with its value. */
	public void setSelected(int index) {
		this.selected = index;
		redraw();
	}

	public int getSelected() {
		return selected;
	}

	/** The color of the bars (red, green, blue: 0 - 255). */
	public void setBarColor(int red, int green, int blue) {
		this.barColor = new RGB(red, green, blue);
		redraw();
	}

	/**
	 * The bar at a horizontal position of the canvas (e.g., x of a mouse event),
	 * -1 if none.
	 */
	public int getBarAt(int x) {
		int width = getClientArea().width - LEFT - RIGHT;
		if (values.length == 0 || width <= 0 || x < LEFT || x >= LEFT + width) {
			return -1;
		}
		return Math.min(values.length - 1, (int) ((x - LEFT) * values.length / (double) width));
	}

	public int getBarCount() {
		return values.length;
	}
}
