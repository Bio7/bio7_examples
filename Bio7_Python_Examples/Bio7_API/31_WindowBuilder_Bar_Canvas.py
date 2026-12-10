# A custom widget which paints in Java, with the data and the events in Python:
# BarChartPanel (designed with the WindowBuilder) contains BarCanvas, a bar chart
# which paints itself in Java (Bio7_Java_Examples/src/gui/windowbuilder). Python
# computes the data and gives it to the canvas (setValues, setLabels, setTitle);
# a click on a bar selects it (getBarAt gives the bar under the mouse), the arrow
# keys move the selection, "Animate" sends 120 new data sets in a row.
#
#   Panel = java.source("BarChartPanel.java")     # compiles the panel and BarCanvas
#   canvas = java.ui(panel).getCanvas()
#   java.ui(canvas).setValues(counts.astype(float))   # a numpy array as double[]: the canvas repaints itself
#   java.listen(canvas, "MouseDown", lambda e: java.ui(canvas).setSelected(java.ui(canvas).getBarAt(e["x"])))
#
# Painting in Java is fast (the canvas repaints itself when resized or covered);
# Python only sends new data. Change the canvas (e.g., the colors in paint) or the
# panel with the WindowBuilder and run the script again.
#
# Run the script in Bio7 (the Python editor or the Python-Shell).
#
# Requires: numpy

import os
import time

import numpy as np
from bio7 import java

Work = java.com.eco.bio7.collection.Work
CustomView = java.com.eco.bio7.collection.CustomView
SWT = java.org.eclipse.swt.SWT

# The project Bio7_Java_Examples where it is (also imported from another folder, e.g., a git repository)
java_examples = java.org.eclipse.core.resources.ResourcesPlugin.getWorkspace().getRoot().getProject("Bio7_Java_Examples").getLocation().toOSString()
BarChartPanel = java.source(os.path.join(java_examples, "src", "gui", "windowbuilder", "BarChartPanel.java"))

CUSTOM = "com.eco.bio7.CustomPerspective"
Work.openPerspective(CUSTOM)
Work.setPerspectiveLabel(CUSTOM, "Bar Canvas")
composite = java.ui(CustomView("Bar Chart")).getComposite("subRightTop")
java.ui(composite).setLayout(java.org.eclipse.swt.layout.FillLayout())
panel = java.ui(BarChartPanel)(composite, SWT.NONE)
java.ui(composite).layout(True)

ui = java.ui(panel)
data_set, bins, new_data, animate = ui.getDataSet(), ui.getBins(), ui.getNewData(), ui.getAnimate()
canvas, status = ui.getCanvas(), ui.getStatus()
draw = java.ui(canvas)

# ---------------------------------------------------------------- the data

rng = np.random.default_rng(3)
state = {"data": "Histogram of a sample", "bins": 24, "values": np.zeros(0), "labels": []}
MONTHS = ["Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"]
SPECIES = ["Calluna", "Erica", "Genista", "Molinia", "Nardus", "Festuca", "Carex", "Juncus", "Drosera", "Sphagnum"]
sample = rng.normal(10, 2.5, 1000)


def compute():
    """The values and the labels of the chosen data."""
    d = state["data"]
    if d == "Histogram of a sample":
        counts, edges = np.histogram(sample, bins=state["bins"])
        state["values"] = counts.astype(float)
        state["labels"] = ["%.1f" % ((a + b) / 2) for a, b in zip(edges[:-1], edges[1:])]
        title = "Histogram of %d values (%d bins)" % (len(sample), state["bins"])
    elif d == "Monthly rainfall":
        season = 60 + 35 * np.cos((np.arange(12) - 6.5) / 12 * 2 * np.pi)
        state["values"] = np.round(season * rng.gamma(8, 1 / 8, 12), 1)
        state["labels"] = MONTHS
        title = "Monthly rainfall (mm), total %.0f mm" % state["values"].sum()
    else:
        state["values"] = rng.poisson(rng.uniform(5, 80, len(SPECIES))).astype(float)
        state["labels"] = SPECIES
        title = "Species counts of a plot, %d individuals" % state["values"].sum()
    return title


def show():
    title = compute()
    draw.setTitle(title)
    draw.setLabels(state["labels"])
    draw.setValues(state["values"])


def select(index):
    draw.setSelected(index)
    if 0 <= index < len(state["values"]):
        java.ui(status).setText("%s: %s" % (state["labels"][index], state["values"][index]))
    else:
        java.ui(status).setText("Click on a bar (the arrow keys move the selection)")


# ---------------------------------------------------------------- the events

def on_data(event):
    state["data"] = str(event["text"])
    java.ui(bins).setEnabled(state["data"] == "Histogram of a sample")
    show()
    select(-1)


def on_bins(event):
    state["bins"] = int(event["selection"])
    show()


def on_new_data(event):
    global sample
    sample = rng.normal(rng.uniform(6, 14), rng.uniform(1.5, 3.5), 1000)
    show()


def on_click(event):
    """A click on the canvas: the bar under the mouse (computed by the canvas)."""
    draw.setFocus()
    select(int(draw.getBarAt(int(event["x"]))))


def on_key(event):
    """The arrow keys move the selection."""
    n = len(state["values"])
    current = int(draw.getSelected())
    if event["keyCode"] == SWT.ARROW_RIGHT:
        select(min(n - 1, current + 1))
    elif event["keyCode"] == SWT.ARROW_LEFT:
        select(max(0, current - 1))


def on_animate(event):
    """120 data sets in a row: a distribution which moves and widens (Java paints each frame)."""
    global sample
    java.ui(animate).setEnabled(False)
    state["data"] = "Histogram of a sample"
    java.ui(data_set).select(0)
    base = rng.standard_normal(1000)
    for frame in range(120):
        a = frame / 119
        sample = 6 + 8 * a + (1.5 + 2 * np.sin(np.pi * a)) * base
        show()
        time.sleep(0.03)
    java.ui(animate).setEnabled(True)
    java.ui(status).setText("120 frames painted by the canvas")


java.listen(data_set, "Selection", on_data)
java.listen(bins, "Selection", on_bins)
java.listen(new_data, "Selection", on_new_data)
java.listen(animate, "Selection", on_animate)
java.listen(canvas, "MouseDown", on_click)
java.listen(canvas, "KeyDown", on_key)

show()
print("The bar canvas is in the Custom perspective: click on the bars, change the data, press 'Animate'.")
