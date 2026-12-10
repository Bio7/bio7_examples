# A window designed with the WindowBuilder for the entry of data, controlled by
# Python: the Java class DataEntryShell
# (Bio7_Java_Examples/src/gui/windowbuilder/DataEntryShell.java) is a window with a
# form, buttons and a table; Python compiles it with java.source, opens it and
# keeps the observations in a list (a pandas DataFrame for the summary if pandas
# is installed). The buttons, the Enter key, the selection of a table row and the
# closing of the window call Python.
#
#   Shell = java.source("DataEntryShell.java")
#   shell = java.ui(Shell)()                       # a window: created in the UI thread
#   java.listen(java.ui(shell).getAdd(), "Selection", add)
#   java.ui(shell).open()
#
# Change the design with the WindowBuilder (right click on DataEntryShell.java >
# Open With > WindowBuilder Editor) and run the script again.
#
# Run the script in Bio7 (the Python editor or the Python-Shell).

import csv
import os
import tempfile
from collections import Counter, defaultdict

from bio7 import java

# The project Bio7_Java_Examples where it is (also imported from another folder, e.g., a git repository)
java_examples = java.org.eclipse.core.resources.ResourcesPlugin.getWorkspace().getRoot().getProject("Bio7_Java_Examples").getLocation().toOSString()
DataEntryShell = java.source(os.path.join(java_examples, "src", "gui", "windowbuilder", "DataEntryShell.java"))

shell = java.ui(DataEntryShell)()
ui = java.ui(shell)
species, habitat, count, notes = ui.getSpecies(), ui.getHabitat(), ui.getCount(), ui.getNotes()
add_button, remove_button, clear_button, summary_button = ui.getAdd(), ui.getRemove(), ui.getClear(), ui.getSummary()
table, status = ui.getTable(), ui.getStatus()

# The observations (the rows of the table in the same order)
rows = []


def update_status(text=None):
    total = sum(r["count"] for r in rows)
    java.ui(status).setText(text or "%d observations, %d individuals of %d species" % (len(rows), total, len({r["species"] for r in rows})))


def add_row(sp, hab, n, note):
    rows.append({"species": sp, "habitat": hab, "count": n, "notes": note})
    ui.addRow(sp, hab, n, note)


# ---------------------------------------------------------------- the events

def add(event):
    """The Add button and Enter in the species field."""
    sp = str(java.ui(species).getText()).strip()
    if not sp:
        update_status("Please enter a species")
        return
    add_row(sp, str(java.ui(habitat).getText()), int(java.ui(count).getSelection()), str(java.ui(notes).getText()))
    java.ui(species).setText("")
    java.ui(notes).setText("")
    java.ui(species).setFocus()
    update_status()


def selected(event):
    """A row of the table selected: its values in the form ("index": the row)."""
    i = int(event["index"])
    if 0 <= i < len(rows):
        r = rows[i]
        java.ui(species).setText(r["species"])
        java.ui(habitat).setText(r["habitat"])
        java.ui(count).setSelection(r["count"])
        java.ui(notes).setText(r["notes"])


def remove(event):
    i = int(java.ui(table).getSelectionIndex())
    if i < 0:
        update_status("Please select a row")
        return
    removed = rows.pop(i)
    ui.removeRow(i)
    update_status("Removed: %s" % removed["species"])


def clear(event):
    rows.clear()
    java.ui(table).removeAll()
    update_status()


def summary(event):
    """The individuals per habitat and per species (printed), the observations as CSV file."""
    by_habitat, by_species = defaultdict(int), defaultdict(int)
    for r in rows:
        by_habitat[r["habitat"]] += r["count"]
        by_species[r["species"]] += r["count"]
    print("Individuals per habitat:")
    for name, n in sorted(by_habitat.items(), key=lambda kv: -kv[1]):
        print("  %-15s %5d  %s" % (name, n, "#" * min(60, n)))
    print("Most frequent species:", ", ".join("%s (%d)" % kv for kv in Counter(by_species).most_common(3)))
    try:
        import pandas as pd
        df = pd.DataFrame(rows)
        print(df.pivot_table(index="species", columns="habitat", values="count", aggfunc="sum", fill_value=0))
    except ImportError:
        pass
    path = os.path.join(tempfile.gettempdir(), "observations.csv")
    with open(path, "w", newline="") as f:
        writer = csv.DictWriter(f, fieldnames=["species", "habitat", "count", "notes"])
        writer.writeheader()
        writer.writerows(rows)
    update_status("Summary printed, saved: %s" % path)


def closed(event):
    print("The window was closed with %d observations." % len(rows))


java.listen(add_button, "Selection", add)
java.listen(species, "DefaultSelection", add)
java.listen(table, "Selection", selected)
java.listen(remove_button, "Selection", remove)
java.listen(clear_button, "Selection", clear)
java.listen(summary_button, "Selection", summary)
java.listen(shell, "Close", closed)

# Some observations to start with
for row in (("Calluna vulgaris", "Heath", 120, "flowering"), ("Corynephorus canescens", "Dune", 35, ""),
            ("Genista anglica", "Heath", 8, "rare"), ("Drosera rotundifolia", "Wetland", 14, "")):
    add_row(*row)
update_status()
ui.open()
print("The window is open: add, select and remove observations, press 'Summary and plot'.")
