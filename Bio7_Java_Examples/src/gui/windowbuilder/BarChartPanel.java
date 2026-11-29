package gui.windowbuilder;

import org.eclipse.swt.SWT;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Combo;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.Spinner;

/**
 * A panel designed with the WindowBuilder (right click > Open With >
 * WindowBuilder Editor): a row of controls, the custom widget BarCanvas (it
 * paints the chart in Java) and a status line. R and Python
 * (Bio7_R_Examples/Bio7_API/24_WindowBuilder_Bar_Canvas.R,
 * Bio7_Python_Examples/Bio7_API/31_WindowBuilder_Bar_Canvas.py) compute the data
 * and give it to the canvas; the clicks and keys on the canvas and the controls
 * call R or Python.
 * <p>
 * The widgets are exposed with getters (in the WindowBuilder: right click on a
 * widget > Expose component...).
 */
public class BarChartPanel extends Composite {

	private Combo dataSet;
	private Spinner bins;
	private Button newData;
	private Button animate;
	private BarCanvas canvas;
	private Label status;

	public BarChartPanel(Composite parent, int style) {
		super(parent, style);
		setLayout(new GridLayout(1, false));

		Composite controls = new Composite(this, SWT.NONE);
		controls.setLayout(new GridLayout(6, false));
		controls.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false, 1, 1));

		Label lblData = new Label(controls, SWT.NONE);
		lblData.setText("Data");

		dataSet = new Combo(controls, SWT.READ_ONLY);
		dataSet.setItems(new String[] { "Histogram of a sample", "Monthly rainfall", "Species counts" });
		GridData gdData = new GridData(SWT.LEFT, SWT.CENTER, false, false, 1, 1);
		gdData.widthHint = 180;
		dataSet.setLayoutData(gdData);
		dataSet.select(0);

		Label lblBins = new Label(controls, SWT.NONE);
		lblBins.setText("Bins");

		bins = new Spinner(controls, SWT.BORDER);
		bins.setMaximum(80);
		bins.setMinimum(3);
		bins.setSelection(24);

		newData = new Button(controls, SWT.NONE);
		newData.setText("New data");

		animate = new Button(controls, SWT.NONE);
		animate.setText("Animate");

		canvas = new BarCanvas(this, SWT.BORDER);
		canvas.setLayoutData(new GridData(SWT.FILL, SWT.FILL, true, true, 1, 1));

		status = new Label(this, SWT.NONE);
		status.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false, 1, 1));
		status.setText("Click on a bar (the arrow keys move the selection)");
	}

	@Override
	protected void checkSubclass() {
		// Disable the check that prevents subclassing of SWT components
	}

	public Combo getDataSet() {
		return dataSet;
	}

	public Spinner getBins() {
		return bins;
	}

	public Button getNewData() {
		return newData;
	}

	public Button getAnimate() {
		return animate;
	}

	public BarCanvas getCanvas() {
		return canvas;
	}

	public Label getStatus() {
		return status;
	}
}
