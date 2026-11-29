package gui.windowbuilder;

import org.eclipse.swt.SWT;
import org.eclipse.swt.browser.Browser;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Combo;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Group;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.Scale;
import org.eclipse.swt.widgets.Spinner;
import org.eclipse.swt.widgets.Text;

/**
 * A panel designed with the WindowBuilder (right click > Open With > WindowBuilder
 * Editor, the Design tab): the controls of a histogram explorer on the left and a
 * browser for the chart on the right. The panel has no logic: the R and Python
 * scripts (Bio7_R_Examples/Bio7_API/22_WindowBuilder_Panel.R,
 * Bio7_Python_Examples/Bio7_API/29_WindowBuilder_Panel.py) compile it with
 * bio7_java_source / java.source, create it in a panel of the Custom perspective
 * and listen to the events of its widgets.
 * <p>
 * The widgets are exposed with getters (in the WindowBuilder: right click on a
 * widget > Expose component...).
 */
public class SamplePanel extends Composite {

	private Combo distribution;
	private Scale sampleSize;
	private Label sizeValue;
	private Spinner bins;
	private Button showMean;
	private Text title;
	private Button newSample;
	private Label status;
	private Browser chart;

	public SamplePanel(Composite parent, int style) {
		super(parent, style);
		setLayout(new GridLayout(2, false));

		Composite controls = new Composite(this, SWT.NONE);
		controls.setLayout(new GridLayout(1, false));
		GridData gdControls = new GridData(SWT.LEFT, SWT.FILL, false, true, 1, 1);
		gdControls.widthHint = 230;
		controls.setLayoutData(gdControls);

		Group grpSample = new Group(controls, SWT.NONE);
		grpSample.setText("Sample");
		grpSample.setLayout(new GridLayout(2, false));
		grpSample.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false, 1, 1));

		Label lblDistribution = new Label(grpSample, SWT.NONE);
		lblDistribution.setText("Distribution");

		distribution = new Combo(grpSample, SWT.READ_ONLY);
		distribution.setItems(new String[] { "Normal", "Exponential", "Uniform", "Bimodal" });
		distribution.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false, 1, 1));
		distribution.select(0);

		Label lblSize = new Label(grpSample, SWT.NONE);
		lblSize.setLayoutData(new GridData(SWT.LEFT, SWT.CENTER, false, false, 2, 1));
		lblSize.setText("Sample size");

		sampleSize = new Scale(grpSample, SWT.NONE);
		sampleSize.setPageIncrement(100);
		sampleSize.setMaximum(2000);
		sampleSize.setMinimum(10);
		sampleSize.setSelection(300);
		sampleSize.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false, 1, 1));

		sizeValue = new Label(grpSample, SWT.RIGHT);
		GridData gdSizeValue = new GridData(SWT.RIGHT, SWT.CENTER, false, false, 1, 1);
		gdSizeValue.widthHint = 45;
		sizeValue.setLayoutData(gdSizeValue);
		sizeValue.setText("300");

		Label lblBins = new Label(grpSample, SWT.NONE);
		lblBins.setText("Bins");

		bins = new Spinner(grpSample, SWT.BORDER);
		bins.setMaximum(60);
		bins.setMinimum(3);
		bins.setSelection(20);
		bins.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false, 1, 1));

		showMean = new Button(grpSample, SWT.CHECK);
		showMean.setLayoutData(new GridData(SWT.LEFT, SWT.CENTER, false, false, 2, 1));
		showMean.setSelection(true);
		showMean.setText("Show the mean and the median");

		Group grpChart = new Group(controls, SWT.NONE);
		grpChart.setText("Chart");
		grpChart.setLayout(new GridLayout(1, false));
		grpChart.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false, 1, 1));

		Label lblTitle = new Label(grpChart, SWT.NONE);
		lblTitle.setText("Title");

		title = new Text(grpChart, SWT.BORDER);
		title.setText("A sample");
		title.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false, 1, 1));

		newSample = new Button(grpChart, SWT.NONE);
		newSample.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false, 1, 1));
		newSample.setText("New sample");

		status = new Label(controls, SWT.WRAP);
		status.setLayoutData(new GridData(SWT.FILL, SWT.TOP, true, true, 1, 1));
		status.setText("Ready");

		chart = new Browser(this, SWT.NONE);
		chart.setLayoutData(new GridData(SWT.FILL, SWT.FILL, true, true, 1, 1));
	}

	@Override
	protected void checkSubclass() {
		// Disable the check that prevents subclassing of SWT components
	}

	public Combo getDistribution() {
		return distribution;
	}

	public Scale getSampleSize() {
		return sampleSize;
	}

	public Label getSizeValue() {
		return sizeValue;
	}

	public Spinner getBins() {
		return bins;
	}

	public Button getShowMean() {
		return showMean;
	}

	public Text getTitle() {
		return title;
	}

	public Button getNewSample() {
		return newSample;
	}

	public Label getStatus() {
		return status;
	}

	public Browser getChart() {
		return chart;
	}
}
