package gui.windowbuilder;

import org.eclipse.swt.SWT;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Combo;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Group;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.swt.widgets.Spinner;
import org.eclipse.swt.widgets.Table;
import org.eclipse.swt.widgets.TableColumn;
import org.eclipse.swt.widgets.TableItem;
import org.eclipse.swt.widgets.Text;

/**
 * A window for the entry of field observations, designed with the WindowBuilder
 * (right click > Open With > WindowBuilder Editor, the Design tab): a form
 * (species, habitat, count, notes), buttons and a table of the observations. The
 * R and Python scripts (Bio7_R_Examples/Bio7_API/23_WindowBuilder_Data_Entry.R,
 * Bio7_Python_Examples/Bio7_API/30_WindowBuilder_Data_Entry.py) compile it with
 * bio7_java_source / java.source, open it and keep the observations in a data
 * frame: the buttons and the table call R or Python.
 * <p>
 * The widgets are exposed with getters (in the WindowBuilder: right click on a
 * widget > Expose component...); addRow and removeRow are helper methods for the
 * table (the WindowBuilder ignores them).
 */
public class DataEntryShell extends Shell {

	private Text species;
	private Combo habitat;
	private Spinner count;
	private Text notes;
	private Button add;
	private Button remove;
	private Button clear;
	private Button summary;
	private Table table;
	private Label status;

	/**
	 * Creates the window (in the UI thread, e.g., java.ui(cls)() in Python).
	 */
	public DataEntryShell() {
		super(Display.getDefault(), SWT.SHELL_TRIM);
		createContents();
	}

	protected void createContents() {
		setText("Field observations");
		setSize(620, 520);
		setLayout(new GridLayout(1, false));

		Group grpObservation = new Group(this, SWT.NONE);
		grpObservation.setText("Observation");
		grpObservation.setLayout(new GridLayout(4, false));
		grpObservation.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false, 1, 1));

		Label lblSpecies = new Label(grpObservation, SWT.NONE);
		lblSpecies.setText("Species");

		species = new Text(grpObservation, SWT.BORDER);
		species.setMessage("e.g., Calluna vulgaris (Enter adds)");
		species.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false, 3, 1));

		Label lblHabitat = new Label(grpObservation, SWT.NONE);
		lblHabitat.setText("Habitat");

		habitat = new Combo(grpObservation, SWT.READ_ONLY);
		habitat.setItems(new String[] { "Heath", "Dry grassland", "Forest edge", "Wetland", "Dune" });
		habitat.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false, 1, 1));
		habitat.select(0);

		Label lblCount = new Label(grpObservation, SWT.NONE);
		lblCount.setText("Count");

		count = new Spinner(grpObservation, SWT.BORDER);
		count.setMaximum(10000);
		count.setMinimum(1);
		count.setSelection(1);
		GridData gdCount = new GridData(SWT.LEFT, SWT.CENTER, false, false, 1, 1);
		gdCount.widthHint = 70;
		count.setLayoutData(gdCount);

		Label lblNotes = new Label(grpObservation, SWT.NONE);
		lblNotes.setText("Notes");

		notes = new Text(grpObservation, SWT.BORDER);
		notes.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false, 3, 1));

		Composite buttons = new Composite(this, SWT.NONE);
		buttons.setLayout(new GridLayout(4, true));
		buttons.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false, 1, 1));

		add = new Button(buttons, SWT.NONE);
		add.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false, 1, 1));
		add.setText("Add");

		remove = new Button(buttons, SWT.NONE);
		remove.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false, 1, 1));
		remove.setText("Remove selected");

		clear = new Button(buttons, SWT.NONE);
		clear.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false, 1, 1));
		clear.setText("Clear all");

		summary = new Button(buttons, SWT.NONE);
		summary.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false, 1, 1));
		summary.setText("Summary and plot");

		table = new Table(this, SWT.BORDER | SWT.FULL_SELECTION);
		table.setLayoutData(new GridData(SWT.FILL, SWT.FILL, true, true, 1, 1));
		table.setHeaderVisible(true);
		table.setLinesVisible(true);

		TableColumn colSpecies = new TableColumn(table, SWT.NONE);
		colSpecies.setWidth(200);
		colSpecies.setText("Species");

		TableColumn colHabitat = new TableColumn(table, SWT.NONE);
		colHabitat.setWidth(130);
		colHabitat.setText("Habitat");

		TableColumn colCount = new TableColumn(table, SWT.RIGHT);
		colCount.setWidth(70);
		colCount.setText("Count");

		TableColumn colNotes = new TableColumn(table, SWT.NONE);
		colNotes.setWidth(180);
		colNotes.setText("Notes");

		status = new Label(this, SWT.NONE);
		status.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false, 1, 1));
		status.setText("No observations");
	}

	/** Adds a row to the table. */
	public void addRow(String species, String habitat, int count, String notes) {
		TableItem item = new TableItem(table, SWT.NONE);
		item.setText(new String[] { species, habitat, Integer.toString(count), notes });
	}

	/** Removes a row of the table (from 0). */
	public void removeRow(int index) {
		if (index >= 0 && index < table.getItemCount()) {
			table.remove(index);
		}
	}

	@Override
	protected void checkSubclass() {
		// Disable the check that prevents subclassing of SWT components
	}

	public Text getSpecies() {
		return species;
	}

	public Combo getHabitat() {
		return habitat;
	}

	public Spinner getCount() {
		return count;
	}

	public Text getNotes() {
		return notes;
	}

	public Button getAdd() {
		return add;
	}

	public Button getRemove() {
		return remove;
	}

	public Button getClear() {
		return clear;
	}

	public Button getSummary() {
		return summary;
	}

	public Table getTable() {
		return table;
	}

	public Label getStatus() {
		return status;
	}
}
