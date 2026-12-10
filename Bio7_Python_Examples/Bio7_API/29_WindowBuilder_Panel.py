# A panel designed with the WindowBuilder and controlled by Python: the Java class
# SamplePanel (Bio7_Java_Examples/src/gui/windowbuilder/SamplePanel.java) has only the
# widgets; Python compiles it with java.source, creates it in the Custom
# perspective and listens to the events of its widgets (java.listen): a histogram
# explorer with the chart as SVG in the browser of the panel.
#
#   Panel = java.source("SamplePanel.java")              # the class of a Java file (compiled by Bio7)
#   panel = java.ui(Panel)(composite, SWT.NONE)          # the widget in the UI thread
#   java.listen(java.ui(panel).getNewSample(), "Selection", function)
#
# Change the design: open SamplePanel.java with the WindowBuilder (right click >
# Open With > WindowBuilder Editor, the Design tab), add a widget, expose it
# (right click > Expose component...) and run this script again (the file is
# compiled again).
#
# Run the script in Bio7 (the Python editor or the Python-Shell).
#
# Requires: numpy

import os

import numpy as np
from bio7 import java

Work = java.com.eco.bio7.collection.Work
CustomView = java.com.eco.bio7.collection.CustomView
SWT = java.org.eclipse.swt.SWT

# The project Bio7_Java_Examples where it is (also imported from another folder, e.g., a git repository)
java_examples = java.org.eclipse.core.resources.ResourcesPlugin.getWorkspace().getRoot().getProject("Bio7_Java_Examples").getLocation().toOSString()
source = os.path.join(java_examples, "src", "gui", "windowbuilder", "SamplePanel.java")
SamplePanel = java.source(source)
print("Compiled:", source)

# The panel in the Custom perspective
CUSTOM = "com.eco.bio7.CustomPerspective"
Work.openPerspective(CUSTOM)
Work.setPerspectiveLabel(CUSTOM, "WindowBuilder Panel")
composite = java.ui(CustomView("Histogram Explorer")).getComposite("subRightTop")
java.ui(composite).setLayout(java.org.eclipse.swt.layout.FillLayout())
panel = java.ui(SamplePanel)(composite, SWT.NONE)
java.ui(composite).layout(True)

# The widgets of the panel (its getters)
ui = java.ui(panel)
distribution, sample_size, size_value = ui.getDistribution(), ui.getSampleSize(), ui.getSizeValue()
bins, show_mean, title = ui.getBins(), ui.getShowMean(), ui.getTitle()
new_sample, status, chart = ui.getNewSample(), ui.getStatus(), ui.getChart()

# ---------------------------------------------------------------- the state and the chart

rng = np.random.default_rng(1)
state = {"distribution": "Normal", "n": 300, "bins": 20, "mean": True, "title": "A sample"}
sample = None


def draw_sample():
    global sample
    n, d = state["n"], state["distribution"]
    if d == "Normal":
        sample = rng.normal(10, 2, n)
    elif d == "Exponential":
        sample = rng.exponential(2, n)
    elif d == "Uniform":
        sample = rng.uniform(0, 20, n)
    else:
        sample = np.concatenate([rng.normal(6, 1.5, n // 2), rng.normal(14, 2, n - n // 2)])


def show():
    """The histogram as SVG in the browser of the panel."""
    counts, edges = np.histogram(sample, bins=state["bins"])
    width, height, top = 480, 260, max(1, counts.max())
    bw = width / len(counts)
    x = lambda v: 40 + width * (v - edges[0]) / (edges[-1] - edges[0])
    bars = "".join('<rect x="%.1f" y="%.1f" width="%.1f" height="%.1f" fill="#4a90a4" stroke="#f4f6f8"/>'
                   % (40 + i * bw, 20 + height * (1 - c / top), bw, height * c / top) for i, c in enumerate(counts))
    lines = ""
    if state["mean"]:
        for value, color, name in ((sample.mean(), "#e53935", "mean"), (np.median(sample), "#fb8c00", "median")):
            lines += ('<line x1="%.1f" y1="15" x2="%.1f" y2="%d" stroke="%s" stroke-width="2"/>'
                      '<text x="%.1f" y="%d" fill="%s" text-anchor="middle">%s %.2f</text>'
                      % (x(value), x(value), height + 20, color, x(value), height + 36 if name == "median" else 12, color, name, value))
    java.ui(chart).setText("""<html><body style="font-family: sans-serif; background: #f4f6f8; color: #223; margin: 10px">
<h3 style="margin: 4px 0">%s</h3><div>%s, n = %d, sd = %.2f</div>
<svg width="%d" height="%d" style="font-size: 12px">%s%s</svg></body></html>"""
                           % (state["title"], state["distribution"], len(sample), sample.std(ddof=1), width + 60, height + 50, bars, lines))


def note(text):
    java.ui(status).setText(text)


# ---------------------------------------------------------------- the events of the widgets

def on_distribution(event):
    state["distribution"] = str(event["text"])
    note("Distribution: %s" % event["text"])
    draw_sample()
    show()


def on_size(event):
    state["n"] = int(event["selection"])
    java.ui(size_value).setText(str(state["n"]))
    draw_sample()
    show()


def on_bins(event):
    state["bins"] = int(event["selection"])
    note("Bins: %d" % state["bins"])
    show()


def on_mean(event):
    state["mean"] = bool(event["selection"])
    show()


def on_title(event):
    state["title"] = str(event["text"])
    show()


def on_new_sample(event):
    draw_sample()
    note("A new sample of %d values" % state["n"])
    show()


java.listen(distribution, "Selection", on_distribution)
java.listen(sample_size, "Selection", on_size)
java.listen(bins, "Selection", on_bins)
java.listen(show_mean, "Selection", on_mean)
java.listen(title, "Modify", on_title)
java.listen(new_sample, "Selection", on_new_sample)

draw_sample()
show()
print("The panel is in the Custom perspective: change the controls.")
