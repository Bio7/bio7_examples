# Widgets which call Python: a histogram explorer in the Custom perspective. The
# controls (a combo, a slider, a spinner, a check box, a text and buttons) call
# Python functions with java.listen; a browser widget shows the histogram (SVG),
# a list logs the events, a canvas shows the mouse clicks and the keys.
#
#   from bio7 import java
#   lid = java.listen(widget, "Selection", function)   # function(event) for an event of the widget
#   java.unlisten(lid)                                 # removes the listener
#
# The event is a dict: "type", "widget", "x", "y", "button", "count", "character",
# "keyCode", "stateMask", "detail" and the state of the widget when the event
# happened: "text" (a text, a button, a combo), "selection" (a check box: True or
# False, a slider or a spinner: the value), "index" (a combo or a list: the item,
# from 0). The events are the names of the event constants of SWT:
#
#   Selection         a button pressed, a check box changed, a slider moved, a combo or list item chosen
#   DefaultSelection  Enter in a text, a double click in a list
#   Modify            the text of a text field changed
#   MouseDown, MouseUp, MouseDoubleClick, MouseWheel   the mouse (x, y, button)
#   KeyDown, KeyUp    a key (character, keyCode)
#   FocusIn, FocusOut, Resize, Dispose
#
# The functions run in a thread of Python (not in the UI thread): the widgets are
# changed with java.ui(...). They are called also after the script has finished,
# until the widgets are closed or java.unlisten is called.
#
# Run the script in Bio7 (the Python editor or the Python-Shell).
#
# Requires: numpy

import numpy as np
from bio7 import java

Work = java.com.eco.bio7.collection.Work
CustomView = java.com.eco.bio7.collection.CustomView
SWT = java.org.eclipse.swt.SWT
w = java.org.eclipse.swt.widgets
layout = java.org.eclipse.swt.layout
Browser = java.org.eclipse.swt.browser.Browser

CUSTOM = "com.eco.bio7.CustomPerspective"
Work.openPerspective(CUSTOM)
Work.setPerspectiveLabel(CUSTOM, "Histogram Explorer")

# ---------------------------------------------------------------- the state of the explorer

rng = np.random.default_rng(42)
state = {"distribution": "Normal", "n": 200, "bins": 20, "mean": True, "title": "A sample"}
sample = None


def new_sample():
    global sample
    n, d = state["n"], state["distribution"]
    if d == "Normal":
        sample = rng.normal(10, 2, n)
    elif d == "Exponential":
        sample = rng.exponential(2, n)
    else:
        sample = rng.uniform(0, 20, n)


# ---------------------------------------------------------------- the panels

def panel(location, title, lay):
    composite = java.ui(CustomView(title)).getComposite(location)
    java.ui(composite).setLayout(lay)
    return composite


def labeled(parent, text, cls, style):
    """A label and a widget in the two columns of the grid."""
    label = java.ui(w.Label)(parent, SWT.NONE)
    java.ui(label).setText(text)
    widget = java.ui(cls)(parent, style)
    java.ui(widget).setLayoutData(layout.GridData(SWT.FILL, SWT.CENTER, True, False))
    return widget


# The controls (subLeftTop)
controls = panel("subLeftTop", "Controls", layout.GridLayout(2, False))
combo = labeled(controls, "Distribution", w.Combo, SWT.READ_ONLY)
for item in ("Normal", "Exponential", "Uniform"):
    java.ui(combo).add(item)
java.ui(combo).select(0)
scale = labeled(controls, "Sample size", w.Scale, SWT.HORIZONTAL)
java.ui(scale).setMinimum(10)
java.ui(scale).setMaximum(2000)
java.ui(scale).setSelection(state["n"])
spinner = labeled(controls, "Bins", w.Spinner, SWT.BORDER)
java.ui(spinner).setValues(state["bins"], 3, 60, 0, 1, 5)
check = labeled(controls, "", w.Button, SWT.CHECK)
java.ui(check).setText("Show the mean")
java.ui(check).setSelection(True)
title = labeled(controls, "Title (Enter: log it)", w.Text, SWT.BORDER)
java.ui(title).setText(state["title"])
again = labeled(controls, "", w.Button, SWT.PUSH)
java.ui(again).setText("New sample")
stop = labeled(controls, "", w.Button, SWT.PUSH)
java.ui(stop).setText("Stop listening")
java.ui(controls).layout(True)

# The histogram in a browser widget (subRightTop)
view = panel("subRightTop", "Histogram", layout.FillLayout())
browser = java.ui(Browser)(view, SWT.NONE)
java.ui(view).layout(True)

# The log of the events (subLeftBottom) and a canvas for the mouse and the keys (subRightBottomLeft)
events = panel("subLeftBottom", "Events", layout.FillLayout())
log = java.ui(w.List)(events, SWT.V_SCROLL | SWT.BORDER)
java.ui(events).layout(True)
pad = panel("subRightBottomLeft", "Mouse and keys", layout.FillLayout())
canvas = java.ui(w.Canvas)(pad, SWT.BORDER)
info = java.ui(w.Label)(canvas, SWT.NONE)
java.ui(info).setText("Click here, then type")
java.ui(info).setBounds(10, 10, 400, 40)
java.ui(pad).layout(True)


def note(text):
    """A line at the top of the event log (at most 200 lines)."""
    java.ui(log).add(text, 0)
    if java.ui(log).getItemCount() > 200:
        java.ui(log).remove(200)


def draw():
    """The histogram as SVG in the browser widget."""
    counts, edges = np.histogram(sample, bins=state["bins"])
    width, height, top = 520, 260, max(1, counts.max())
    bw = width / len(counts)
    bars = "".join('<rect x="%.1f" y="%.1f" width="%.1f" height="%.1f" fill="#4a90a4" stroke="#f4f6f8"/>'
                   % (40 + i * bw, 20 + height * (1 - c / top), bw, height * c / top) for i, c in enumerate(counts))
    axis = '<text x="40" y="%d">%.1f</text><text x="%d" y="%d" text-anchor="end">%.1f</text>' % (
        height + 40, edges[0], 40 + width, height + 40, edges[-1])
    mean = ""
    if state["mean"]:
        mx = 40 + width * (sample.mean() - edges[0]) / (edges[-1] - edges[0])
        mean = ('<line x1="%.1f" y1="15" x2="%.1f" y2="%d" stroke="#e53935" stroke-width="2"/>'
                '<text x="%.1f" y="12" fill="#e53935" text-anchor="middle">mean %.2f</text>' % (mx, mx, height + 20, mx, sample.mean()))
    java.ui(browser).setText("""<html><body style="font-family: sans-serif; background: #f4f6f8; color: #223; margin: 12px">
<h3>%s</h3><p>%s distribution, n = %d, sd = %.2f</p>
<svg width="%d" height="%d" style="font-size: 12px">%s%s%s</svg></body></html>"""
                             % (state["title"], state["distribution"], len(sample), sample.std(ddof=1), width + 60, height + 50, bars, axis, mean))


# ---------------------------------------------------------------- the listeners

def distribution_chosen(event):
    # a combo: "text" is the chosen item, "index" its position
    state["distribution"] = str(event["text"])
    note("Combo: %s (index %d)" % (event["text"], event["index"]))
    new_sample()
    draw()


def size_changed(event):
    # a slider: "selection" is its value
    state["n"] = int(event["selection"])
    new_sample()
    draw()


def bins_changed(event):
    state["bins"] = int(event["selection"])
    note("Spinner: %d bins" % state["bins"])
    draw()


def mean_toggled(event):
    # a check box: "selection" is True or False
    state["mean"] = bool(event["selection"])
    note("Check box: %s" % state["mean"])
    draw()


def title_typed(event):
    # Modify: each change of the text
    state["title"] = str(event["text"])
    draw()


def title_entered(event):
    # DefaultSelection: Enter in the text
    note("Enter in the text: %r" % str(event["text"]))


def sample_again(event):
    note("Button: a new sample")
    new_sample()
    draw()


def mouse_down(event):
    java.ui(canvas).setFocus()
    java.ui(info).setText("Mouse button %d at x = %d, y = %d" % (event["button"], event["x"], event["y"]))
    note("Mouse: button %d at (%d, %d)" % (event["button"], event["x"], event["y"]))


def key_down(event):
    key = str(event["character"]) or "keyCode %d" % event["keyCode"]
    java.ui(info).setText("Key: %s" % key)
    note("Key: %s" % key)


listeners = [
    java.listen(combo, "Selection", distribution_chosen),
    java.listen(scale, "Selection", size_changed),
    java.listen(spinner, "Selection", bins_changed),
    java.listen(check, "Selection", mean_toggled),
    java.listen(title, "Modify", title_typed),
    java.listen(title, "DefaultSelection", title_entered),
    java.listen(again, "Selection", sample_again),
    java.listen(canvas, "MouseDown", mouse_down),
    java.listen(canvas, "KeyDown", key_down),
]


def stop_listening(event):
    # java.unlisten: the widgets stay, they don't call Python anymore
    for lid in listeners:
        java.unlisten(lid)
    java.unlisten(stop_id)
    note("All listeners removed")
    java.ui(stop).setEnabled(False)


stop_id = java.listen(stop, "Selection", stop_listening)

new_sample()
draw()
note("Ready: change the controls")
print("The Histogram Explorer is in the Custom perspective: change the controls, click and type in the canvas.")
