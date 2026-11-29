# Views and perspectives of Bio7 from Python with bio7.java: open, activate and
# close views, switch perspectives, rename the Custom perspective and fill its
# panels with SWT widgets (text, a label updated by the script, an HTML report,
# a slider and a button which call Python) and with an image of ImageJ in its
# own view.
#
#   from bio7 import java
#   Work = java.com.eco.bio7.collection.Work
#   Work.openPerspective("com.eco.bio7.CustomPerspective")   # a perspective by its id
#   Work.openView("com.eco.bio7.browser.Browser")            # a view by its id
#   panel = java.ui(java.com.eco.bio7.collection.CustomView("Tab")).getComposite("subLeftTop")
#   label = java.ui(java.org.eclipse.swt.widgets.Label)(panel, SWT.NONE)   # widgets in the UI thread
#   java.ui(label).setText("Hello")                           # methods of widgets in the UI thread
#
#   java.listen(button, "Selection", lambda event: print(event["text"]))   # a click calls Python
#
# SWT widgets must be created and changed in the UI thread: java.ui(cls)(...)
# creates an object in the UI thread, java.ui(obj).method(...) calls a method
# there. java.listen(widget, event, function) calls a Python function for an
# event of a widget (a click of a button, a moved slider, a typed text); the
# function runs in a thread of Python, after the script too.
#
# Run the script in Bio7 (the Python editor or the Python-Shell).
#
# Requires: numpy

import time

import numpy as np
from bio7 import java

Work = java.com.eco.bio7.collection.Work
CustomView = java.com.eco.bio7.collection.CustomView
SWT = java.org.eclipse.swt.SWT
widgets = java.org.eclipse.swt.widgets
FillLayout = java.org.eclipse.swt.layout.FillLayout
Browser = java.org.eclipse.swt.browser.Browser

# ---------------------------------------------------------------- the ids

# The perspectives of Bio7 (the ids, the labels of the perspective bar)
PERSPECTIVES = {
    "Resource": "com.eco.bio7.bio7resource",
    "R": "com.eco.bio7.rbridge.RPerspective",
    "Python": "com.eco.bio7.pybridge.PythonPerspective",
    "Image Analysis": "com.eco.bio7.rbridge.RImagePerspective",
    "ImageJ Edit": "com.eco.bio7.ijmacro.editor.perspectives.ImageJEditPerspective",
    "Document": "com.eco.bio7.document.DocumentPerspective",
    "3d": "com.eco.bio7.perspective_3d",
    "WorldWind": "com.eco.bio7.WorldWind.3dglobe",
    "Web": "com.eco.bio7.browser.HtmlEditorPerspective",
    "Custom": "com.eco.bio7.CustomPerspective",
}

# Some views of Bio7 (Window > Show View lists all of them)
VIEWS = {
    "ImageJ-Canvas": "com.eco.bio7.imagej",
    "ImageJ-Toolbar": "com.eco.bio7.ijtoolbar",
    "Thumbnails": "com.eco.bio7.thumbnails",
    "Browser": "com.eco.bio7.browser.Browser",
    "R-Shell": "com.eco.bio7.RShell",
    "Python-Shell": "com.eco.bio7.PythonShell",
    "Table": "com.eco.bio7.rbridge.RTable",
    "Space (3D)": "com.eco.bio7.spatial",
    "Options Space": "com.eco.bio7.discrete3d.Options3d",
    "WorldWind": "com.eco.bio7.worldwind.WorldWindView",
    "Console": "org.eclipse.ui.console.ConsoleView",
}

# The panels of the Custom perspective (the secondary ids of the custom views):
#
#   +----------------+----------------------------------+
#   | subLeftTop     | subRightTop                      |
#   |                |                                  |
#   +----------------+-----------------+----------------+
#   | subLeftBottom  | subRightBottom- | subRightBottom-|
#   |                | Left            | Right          |
#   +----------------+-----------------+----------------+
#
# (also "left", "right", "subRightBottom", "subRightBottomLeftTop" and
# "subRightBottomLeftBottom"; several panels in one place are tabs)

# ---------------------------------------------------------------- views and perspectives

# Open a perspective and a view in it, activate a view (bring it to the front)
Work.openPerspective(PERSPECTIVES["Image Analysis"])
Work.openView(VIEWS["Thumbnails"])
Work.activateView(VIEWS["ImageJ-Canvas"])
print("Opened the perspective", Work.getPerspectiveLabel(PERSPECTIVES["Image Analysis"]))
time.sleep(1.5)
# Close the view again
Work.closeView(VIEWS["Thumbnails"])

# ---------------------------------------------------------------- the Custom perspective

custom = PERSPECTIVES["Custom"]
Work.openPerspective(custom)
# The label and the icon of the Custom perspective in the perspective bar
# (setPerspectiveLabel(custom, None) and setPerspectiveIcon(custom, None): the original)
Work.setPerspectiveLabel(custom, "My Analysis")
Work.setPerspectiveIcon(custom, "platform:/plugin/com.eco.bio7/icons/perspective/simulationpersp.svg")

# Some data for the panels
rng = np.random.default_rng(1)
groups = {"Meadow": rng.normal(12, 3, 40), "Forest": rng.normal(8, 2, 40), "Wetland": rng.normal(15, 4, 40)}


def panel(location, title):
    """An empty panel of the Custom perspective (a custom view with a tab) with a FillLayout."""
    composite = java.ui(CustomView(title)).getComposite(location)
    java.ui(composite).setLayout(FillLayout())
    return composite


# 1. A text field with the statistics (subLeftTop)
notes = panel("subLeftTop", "Statistics")
text = java.ui(widgets.Text)(notes, SWT.MULTI | SWT.V_SCROLL | SWT.READ_ONLY | SWT.WRAP)


def show_statistics():
    lines = ["Group      n    mean    sd", "-" * 28]
    for name, values in groups.items():
        lines.append("%-9s %3d  %6.2f  %5.2f" % (name, len(values), values.mean(), values.std(ddof=1)))
    java.ui(text).setText("\n".join(lines))


show_statistics()
java.ui(notes).layout(True)

# 2. An HTML report with a bar chart (SVG) in a browser widget (subRightTop)
report = panel("subRightTop", "Report")
browser = java.ui(Browser)(report, SWT.NONE)


def show_report():
    means = {name: float(v.mean()) for name, v in groups.items()}
    top = max(means.values())
    bars = "".join(
        '<rect x="%d" y="%.1f" width="60" height="%.1f" fill="#4a90a4"/>'
        '<text x="%d" y="195" text-anchor="middle">%s</text>'
        '<text x="%d" y="%.1f" text-anchor="middle">%.1f</text>'
        % (40 + i * 100, 175 - 150 * m / top, 150 * m / top, 70 + i * 100, name, 70 + i * 100, 168 - 150 * m / top, m)
        for i, (name, m) in enumerate(means.items()))
    java.ui(browser).setText("""<html><body style="font-family: sans-serif; background: #f4f6f8; color: #223">
<h2>Report from Python</h2><p>The mean of each group (40 values each).</p>
<svg width="%d" height="210" style="font-size: 13px">%s</svg></body></html>""" % (60 + 100 * len(means), bars))


show_report()
java.ui(report).layout(True)

# 3. An image of the script in a panel: Work.showImageInPanel shows an ImageJ
# image in its own view (the "Image" view of ImageJ) at the place of a panel; the
# view keeps working (closing the view closes the image). Other open views are
# moved with Work.moveViewToCustomPanel(view id, secondary id or None, panel).
yy, xx = np.mgrid[0:200, 0:300]
image = (np.sin(xx / 15.0) * np.cos(yy / 12.0) * 100).astype(np.float32)
imp = java.ij.ImagePlus("Waves (Python)", java.ij.process.FloatProcessor(300, 200, image.ravel()))
Work.showImageInPanel(imp, "subRightBottomLeft")

# 4. A label which the script updates: the progress of a calculation (subLeftBottom)
status = panel("subLeftBottom", "Status")
label = java.ui(widgets.Label)(status, SWT.WRAP)
java.ui(status).layout(True)
total = 0.0
for step in range(1, 21):
    total += float(rng.normal(size=100000).std())
    java.ui(label).setText("Step %d of 20\nThe mean sd so far: %.5f" % (step, total / step))
    time.sleep(0.15)
java.ui(label).setText("Done: the mean sd of 20 samples is %.5f" % (total / 20))

# 5. Controls which call Python (subRightBottomRight): a slider for the mean of a
# new group and a button which adds the group (java.listen: the event is a dict with
# the state of the widget, e.g., "selection" of the slider)
controls = java.ui(CustomView("Controls")).getComposite("subRightBottomRight")
java.ui(controls).setLayout(java.org.eclipse.swt.layout.RowLayout(SWT.VERTICAL))
caption = java.ui(widgets.Label)(controls, SWT.NONE)
java.ui(caption).setText("Mean of a new group: 10")
slider = java.ui(widgets.Scale)(controls, SWT.HORIZONTAL)
java.ui(slider).setMinimum(0)
java.ui(slider).setMaximum(30)
java.ui(slider).setSelection(10)
button = java.ui(widgets.Button)(controls, SWT.PUSH)
java.ui(button).setText("Add a group")
java.ui(controls).layout(True)


def slider_moved(event):
    java.ui(caption).setText("Mean of a new group: %d" % event["selection"])


def add_group(event):
    mean = int(java.ui(slider).getSelection())
    name = "Group %d" % (len(groups) + 1)
    groups[name] = rng.normal(mean, 3, 40)
    print("Added", name, "with the mean", mean)
    show_statistics()
    show_report()


java.listen(slider, "Selection", slider_moved)
java.listen(button, "Selection", add_group)

print("The Custom perspective is filled: move the slider and add groups with the button.")
print("Close the perspective (right click on 'My Analysis' > Close) to reset it.")
