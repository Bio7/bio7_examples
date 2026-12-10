# SWT widgets and listeners in a custom view: many widgets of SWT on three tabs
# in the Custom perspective, each calls a Python function (java.listen) which
# writes into an event log and changes other widgets.
#
#   Input:    Text, multi-line Text, Combo, Spinner, DateTime, push buttons
#   Choices:  check box, radio buttons in a Group, toggle button, List, Scale, Slider, ProgressBar
#   Data:     Table with columns, Tree, Link
#
#   from bio7 import java
#   view = java.ui(CustomView("Title")).getComposite("subLeftTop")   # a new tab, its composite
#   button = java.ui(Button)(view, SWT.PUSH)                         # a widget (in the UI thread)
#   java.ui(button).setText("Press")                                 # widget methods in the UI thread
#   java.listen(button, "Selection", function)                       # function(event) for an event
#
# The event is a dict: "type", "x", "y", "button", "character", "keyCode", ... and
# the state of the widget: "text", "selection" (a check box: True/False, a scale,
# slider or spinner: the value) and "index" (a combo, a list, a table: from 0).
# The (same) R example: Bio7_R_Examples/Bio7_API/25_SWT_Widgets_and_Listeners.R
#
# Run the script in Bio7 (the Python editor or the Python-Shell).

from bio7 import java

Work = java.com.eco.bio7.collection.Work
CustomView = java.com.eco.bio7.collection.CustomView
SWT = java.org.eclipse.swt.SWT
w = java.org.eclipse.swt.widgets
layout = java.org.eclipse.swt.layout
ui = java.ui

Work.openPerspective("com.eco.bio7.CustomPerspective")


def fill(horizontal_span=1, grab_vertical=False):
    """Layout data: the widget fills its cell (spans columns, grows in height)."""
    return layout.GridData(SWT.FILL, SWT.FILL if grab_vertical else SWT.CENTER, True, grab_vertical,
                           horizontal_span, 1)


def page(folder, title):
    """A tab of the tab folder with a grid of two columns (labels, widgets)."""
    composite = ui(w.Composite)(folder, SWT.NONE)
    ui(composite).setLayout(layout.GridLayout(2, False))
    item = ui(w.TabItem)(folder, SWT.NONE)
    ui(item).setText(title)
    ui(item).setControl(composite)
    return composite


def widget(parent, cls, style, label=""):
    """A label in the left column and a widget in the right one."""
    lbl = ui(w.Label)(parent, SWT.NONE)
    ui(lbl).setText(label)
    wd = ui(cls)(parent, style)
    ui(wd).setLayoutData(fill())
    return wd


# ---------------------------------------------------------------- the event log (lower left panel)

events = ui(CustomView("Events")).getComposite("subLeftBottom")
ui(events).setLayout(layout.GridLayout(1, False))
status = ui(w.Label)(events, SWT.NONE)
ui(status).setLayoutData(fill())
log = ui(w.List)(events, SWT.BORDER | SWT.V_SCROLL)
ui(log).setLayoutData(fill(grab_vertical=True))
ui(events).layout(True)


def note(text):
    """A line at the top of the log and in the status label."""
    ui(log).add(text, 0)
    ui(status).setText(text)


# ---------------------------------------------------------------- the widgets (upper left panel)

view = ui(CustomView("Widgets")).getComposite("subLeftTop")
ui(view).setLayout(layout.FillLayout())
folder = ui(w.TabFolder)(view, SWT.TOP)

# Input
p = page(folder, "Input")
name = widget(p, w.Text, SWT.BORDER, "Name")
ui(name).setText("Bio7")
ui(name).setMessage("Your name")                              # a hint in an empty text
notes = widget(p, w.Text, SWT.BORDER | SWT.MULTI | SWT.WRAP | SWT.V_SCROLL, "Notes")
data = fill(grab_vertical=True)
data.heightHint = 60                                          # a public field of the Java object
ui(notes).setLayoutData(data)
species = widget(p, w.Combo, SWT.DROP_DOWN, "Species")        # editable: Enter adds the text
ui(species).setItems(["Fox", "Hare", "Lynx", "Owl"])          # a Python list as String[]
ui(species).select(0)
count = widget(p, w.Spinner, SWT.BORDER, "Weight (kg)")
ui(count).setValues(42, 0, 1000, 1, 1, 10)                    # 4.2: value, min, max, digits, step, page
date = widget(p, w.DateTime, SWT.DATE | SWT.DROP_DOWN, "Date")
greet = widget(p, w.Button, SWT.PUSH)
ui(greet).setText("Say hello")
record = widget(p, w.Button, SWT.PUSH)
ui(record).setText("Add a record to the table")

# Choices
p = page(folder, "Choices")
check = widget(p, w.Button, SWT.CHECK)
ui(check).setText("Show details")
group = ui(w.Group)(p, SWT.NONE)
ui(group).setText("Habitat")
ui(group).setLayout(layout.RowLayout(SWT.HORIZONTAL))
ui(group).setLayoutData(fill(2))
radios = []
for text in ("Forest", "Meadow", "Wetland"):
    radio = ui(w.Button)(group, SWT.RADIO)
    ui(radio).setText(text)
    radios.append(radio)
ui(radios[0]).setSelection(True)
toggle = widget(p, w.Button, SWT.TOGGLE)
ui(toggle).setText("Night mode (toggle)")
choices = widget(p, w.List, SWT.BORDER | SWT.MULTI | SWT.V_SCROLL, "Traits")
ui(choices).setItems(["Nocturnal", "Herbivore", "Carnivore", "Migratory", "Endangered"])
data = fill(grab_vertical=True)
data.heightHint = 70
ui(choices).setLayoutData(data)
scale = widget(p, w.Scale, SWT.HORIZONTAL, "Scale")
ui(scale).setMaximum(100)
ui(scale).setSelection(30)
slider = widget(p, w.Slider, SWT.HORIZONTAL, "Slider")
ui(slider).setValues(30, 0, 110, 10, 1, 10)                   # value, min, max, thumb, step, page
progress = widget(p, w.ProgressBar, SWT.SMOOTH, "Progress")
ui(progress).setSelection(30)

# Data
p = page(folder, "Data")
table = ui(w.Table)(p, SWT.BORDER | SWT.FULL_SELECTION | SWT.V_SCROLL)
ui(table).setHeaderVisible(True)
ui(table).setLinesVisible(True)
ui(table).setLayoutData(fill(2, True))
for text in ("Species", "Weight", "Date", "Habitat"):
    column = ui(w.TableColumn)(table, SWT.NONE)
    ui(column).setText(text)
    ui(column).setWidth(90)
for row in (["Fox", "6.5", "2026-05-02", "Forest"], ["Hare", "3.8", "2026-05-03", "Meadow"]):
    ui(ui(w.TableItem)(table, SWT.NONE)).setText(row)          # TableItem.setText(String[])
tree = ui(w.Tree)(p, SWT.BORDER)
ui(tree).setLayoutData(fill(2, True))
for group_name, members in (("Mammals", ["Fox", "Hare", "Lynx"]), ("Birds", ["Owl", "Crane"])):
    parent = ui(w.TreeItem)(tree, SWT.NONE)
    ui(parent).setText(group_name)
    for member in members:
        ui(ui(w.TreeItem)(parent, SWT.NONE)).setText(member)
    ui(parent).setExpanded(True)
link = ui(w.Link)(p, SWT.NONE)
ui(link).setText('The widgets of SWT: <a href="https://www.eclipse.org/swt/widgets/">eclipse.org/swt/widgets</a>')
ui(link).setLayoutData(fill(2))

ui(folder).setSelection(0)
ui(view).layout(True)


# ---------------------------------------------------------------- the listeners

def habitat():
    return next(str(ui(r).getText()) for r in radios if ui(r).getSelection())


def on_greet(event):
    note("Hello, %s!" % ui(name).getText())


def on_name_enter(event):
    # DefaultSelection: Enter in a single-line text
    note("Enter in the name: %s" % event["text"])


def on_notes(event):
    # Modify: each change of the text
    ui(status).setText("Notes: %d characters" % len(event["text"]))


def on_species(event):
    note("Species: %s (index %d)" % (event["text"], event["index"]))


def on_species_enter(event):
    # Enter in the editable combo: a new item
    text = str(event["text"]).strip()
    if text and text not in list(ui(species).getItems()):
        ui(species).add(text)
        note("New species: %s" % text)


def on_weight(event):
    note("Weight: %.1f kg" % (event["selection"] / 10))


def on_date(event):
    note("Date: %04d-%02d-%02d" % (ui(date).getYear(), ui(date).getMonth() + 1, ui(date).getDay()))


def on_record(event):
    row = [str(ui(species).getText()), "%.1f" % (ui(count).getSelection() / 10),
           "%04d-%02d-%02d" % (ui(date).getYear(), ui(date).getMonth() + 1, ui(date).getDay()), habitat()]
    ui(ui(w.TableItem)(table, SWT.NONE)).setText(row)
    ui(folder).setSelection(2)
    note("Record added: %s" % ", ".join(row))


def on_check(event):
    note("Show details: %s" % event["selection"])


def on_radio(event):
    # Selection of a radio button: for the deselected and the selected one
    if event["selection"]:
        note("Habitat: %s" % event["text"])


def on_toggle(event):
    note("Night mode: %s" % ("on" if event["selection"] else "off"))


def on_traits(event):
    selected = [str(s) for s in ui(choices).getSelection()]  # String[]: all selected items
    note("Traits: %s" % (", ".join(selected) or "none"))


def on_scale(event):
    # The scale moves the slider and the progress bar
    ui(slider).setSelection(event["selection"])
    ui(progress).setSelection(event["selection"])
    ui(status).setText("Scale: %d" % event["selection"])


def on_slider(event):
    ui(scale).setSelection(event["selection"])
    ui(progress).setSelection(event["selection"])
    ui(status).setText("Slider: %d" % event["selection"])


def on_table(event):
    item = ui(table).getItem(event["index"])
    note("Table row %d: %s, %s kg" % (event["index"] + 1, ui(item).getText(0), ui(item).getText(1)))


def on_table_double(event):
    # DefaultSelection: a double click (or Enter) removes the row
    ui(table).remove(event["index"])
    note("Table row %d removed" % (event["index"] + 1))


def on_tree(event):
    items = ui(tree).getSelection()                            # TreeItem[]: a list of proxies
    if items:
        item = items[0]
        parent = ui(item).getParentItem()
        note("Tree: %s%s" % (ui(item).getText(), "" if parent is None else " (" + ui(parent).getText() + ")"))


def on_link(event):
    ui(java.org.eclipse.swt.program.Program).launch("https://www.eclipse.org/swt/widgets/")
    note("Link: opened in the web browser")


def on_tab(event):
    ui(status).setText("Tab: %s" % ui(ui(folder).getItem(event["index"])).getText())


for widget_, event_, function in (
        (greet, "Selection", on_greet), (name, "DefaultSelection", on_name_enter), (notes, "Modify", on_notes),
        (species, "Selection", on_species), (species, "DefaultSelection", on_species_enter),
        (count, "Selection", on_weight), (date, "Selection", on_date), (record, "Selection", on_record),
        (check, "Selection", on_check), (toggle, "Selection", on_toggle), (choices, "Selection", on_traits),
        (scale, "Selection", on_scale), (slider, "Selection", on_slider),
        (table, "Selection", on_table), (table, "DefaultSelection", on_table_double),
        (tree, "Selection", on_tree), (link, "Selection", on_link), (folder, "Selection", on_tab)):
    java.listen(widget_, event_, function)
for radio in radios:
    java.listen(radio, "Selection", on_radio)

note("Ready: the widgets are in the tab 'Widgets', the events in 'Events'")
