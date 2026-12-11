# A custom view for beginners: step by step a view with the widgets of SWT in a
# grid, and Python functions which react when you use a widget.
#
# The idea in three lines:
#   1. A custom view is an empty area (a "composite") in Bio7.
#   2. Widgets (buttons, texts, sliders, ...) are put into it.
#   3. java.listen(widget, "Selection", my_function) calls my_function when the
#      widget is used. Python then reacts (here: it prints and shows a message).
#
# One rule: SWT widgets may only be created and changed in the user interface
# thread of Bio7. Therefore every widget call is wrapped in java.ui(...):
#   java.ui(button).setText("OK")        instead of   button.setText("OK")
#
# Run the script in Bio7 (Python editor or Python-Shell), then click, type and
# move the widgets in the view "My View" of the Custom perspective.
# The same example in R: Bio7_R_Examples/Bio7_API/26_Custom_View_for_Beginners.R

from bio7 import java

# The Java classes we need (like an import in Java)
Work = java.com.eco.bio7.collection.Work          # opens perspectives and views
CustomView = java.com.eco.bio7.collection.CustomView
SWT = java.org.eclipse.swt.SWT                    # the constants (styles) of SWT
widgets = java.org.eclipse.swt.widgets            # Button, Text, Label, ...
layout = java.org.eclipse.swt.layout              # GridLayout, GridData
ui = java.ui                                      # short name: "in the UI thread"


# ---------------------------------------------------------------- 1. the custom view

# Open the Custom perspective (it has empty panels for our views)
Work.openPerspective("com.eco.bio7.CustomPerspective")

# A new view with the title "My View" in the upper left panel.
# getComposite returns the empty area of the view: the parent of our widgets.
view = ui(CustomView("My View")).getComposite("subLeftTop")

# A grid layout with 4 columns: label, widget (left half), label, widget (right half).
# The grid fills the cells row by row from left to right: so the widgets we add
# alternate between the left and the right half of the view.
ui(view).setLayout(layout.GridLayout(4, False))


# ---------------------------------------------------------------- 2. the widgets

def add(name, widget_class, style, height=0):
    """Adds a label with the name and then the widget (the next two cells of the
    grid). height: the height in pixels for tall widgets (0: the normal height).
    Returns the widget, so we can change it and listen to it."""
    label = ui(widgets.Label)(view, SWT.NONE)         # a new Label in the view
    ui(label).setText(name)
    widget = ui(widget_class)(view, style)            # a new widget in the view
    # The widget fills the width of its column
    data = layout.GridData(SWT.FILL, SWT.FILL if height else SWT.CENTER, True, False)
    if height:
        data.heightHint = height                      # a field of the Java object GridData
    ui(widget).setLayoutData(data)
    return widget


# Each block below is one row: a widget on the left, a widget on the right.

# A text field                                    | a password field (shows dots)
text = add("Text", widgets.Text, SWT.BORDER)
ui(text).setText("Type here and press Enter")
password = add("Password", widgets.Text, SWT.BORDER | SWT.PASSWORD)

# A push button                                   | an arrow button
button = add("Button", widgets.Button, SWT.PUSH)
ui(button).setText("Click me")
arrow = add("Arrow button", widgets.Button, SWT.ARROW | SWT.UP)

# A check box (a Button with the style CHECK)     | a toggle button (stays pressed)
check = add("Check box", widgets.Button, SWT.CHECK)
ui(check).setText("Yes or no")
toggle = add("Toggle button", widgets.Button, SWT.TOGGLE)
ui(toggle).setText("On / Off")

# Two radio buttons (only one of them can be selected)
radio_a = add("Radio button", widgets.Button, SWT.RADIO)
ui(radio_a).setText("Option A")
ui(radio_a).setSelection(True)
radio_b = add("Radio button", widgets.Button, SWT.RADIO)
ui(radio_b).setText("Option B")

# A combo box (a drop-down list)                  | a combo you can also type into
combo = add("Combo", widgets.Combo, SWT.READ_ONLY)
ui(combo).setItems(["Apple", "Banana", "Cherry"])
ui(combo).select(0)
editable = add("Editable combo", widgets.Combo, SWT.DROP_DOWN)
ui(editable).setItems(["Mouse", "Rat"])
ui(editable).setText("Type a name, press Enter")

# A spinner (a number with up and down arrows)    | a search field
spinner = add("Spinner", widgets.Spinner, SWT.BORDER)
ui(spinner).setMinimum(0)
ui(spinner).setMaximum(100)
ui(spinner).setSelection(5)
search = add("Search", widgets.Text, SWT.SEARCH | SWT.ICON_SEARCH | SWT.ICON_CANCEL)
ui(search).setMessage("Search and press Enter")   # a grey hint in the empty field

# A scale (a slider with a range from 0 to 100)   | a slider (like a scroll bar)
scale = add("Scale", widgets.Scale, SWT.HORIZONTAL)
ui(scale).setMaximum(100)
slider = add("Slider", widgets.Slider, SWT.HORIZONTAL)

# A progress bar (the scale moves it)             | a time field
progress = add("Progress bar", widgets.ProgressBar, SWT.SMOOTH)
time = add("Time", widgets.DateTime, SWT.TIME | SWT.SHORT)

# A date field                                    | a link (the part between <a> and </a> is clickable)
date = add("Date", widgets.DateTime, SWT.DATE | SWT.DROP_DOWN)
link = add("Link", widgets.Link, SWT.NONE)
ui(link).setText("Click <a>this link</a>")

# A list (several lines to choose from)           | a text with several lines
items = add("List", widgets.List, SWT.BORDER | SWT.V_SCROLL, 80)
ui(items).setItems(["Red", "Green", "Blue", "Yellow"])
notes = add("Notes", widgets.Text, SWT.BORDER | SWT.MULTI | SWT.WRAP | SWT.V_SCROLL, 80)
ui(notes).setText("Several lines\nof text")

# A table with two columns and three rows         | a tree (items with sub-items)
table = add("Table", widgets.Table, SWT.BORDER | SWT.FULL_SELECTION, 100)
ui(table).setHeaderVisible(True)
for title in ["Animal", "Count"]:
    column = ui(widgets.TableColumn)(table, SWT.NONE)
    ui(column).setText(title)
    ui(column).setWidth(100)
for row in [["Fox", "3"], ["Hare", "12"], ["Owl", "5"]]:
    table_item = ui(widgets.TableItem)(table, SWT.NONE)
    ui(table_item).setText(row)
tree = add("Tree", widgets.Tree, SWT.BORDER, 100)
plants = ui(widgets.TreeItem)(tree, SWT.NONE)
ui(plants).setText("Plants")
for name in ["Oak", "Fern"]:
    tree_item = ui(widgets.TreeItem)(plants, SWT.NONE)
    ui(tree_item).setText(name)
ui(plants).setExpanded(True)

# A canvas (an area for the mouse and drawing)    | a calendar
canvas = add("Canvas (click)", widgets.Canvas, SWT.BORDER, 150)
calendar = add("Calendar", widgets.DateTime, SWT.CALENDAR, 150)

# The last row: a label which spans the 3 cells after its name (the whole width).
# Python writes the last event into it.
status = add("Status", widgets.Label, SWT.NONE)
ui(status).setLayoutData(layout.GridData(SWT.FILL, SWT.CENTER, True, False, 3, 1))
ui(status).setText("Use a widget above")

# Arrange the widgets (needed after adding widgets to a visible view)
ui(view).layout(True)


# ---------------------------------------------------------------- 3. the listeners

# A listener is a normal Python function with one argument: the event.
# The event is a dict. The most useful entries:
#   event["text"]       the text of the widget (a text field, a button, a combo)
#   event["selection"]  True/False (check box, radio, toggle) or the number (spinner, scale, slider)
#   event["index"]      the selected item (combo, list, table), counted from 0
#   event["x"], event["y"], event["button"]   the mouse (a canvas)

def show(text):
    """Prints the text in the console and shows it in the label 'Status'."""
    print(text)
    ui(status).setText(text)


def on_text_enter(event):
    show("You pressed Enter in the text: " + event["text"])


def on_text_change(event):
    print("The text is now:", event["text"])        # only in the console (each key)


def on_password(event):
    show("The password has %d characters" % len(event["text"]))


def on_button(event):
    show("The button was clicked")


def on_arrow(event):
    # Python changes another widget: the arrow counts the spinner up
    ui(spinner).setSelection(ui(spinner).getSelection() + 1)
    show("Arrow button: the spinner is now %d" % ui(spinner).getSelection())


def on_check(event):
    show("Check box selected: %s" % event["selection"])


def on_toggle(event):
    show("Toggle button pressed: %s" % event["selection"])


def on_radio(event):
    # A radio button sends an event when it is selected AND when it is deselected
    if event["selection"]:
        show("Radio button: " + event["text"])


def on_combo(event):
    show("Combo: %s (item %d)" % (event["text"], event["index"]))


def on_editable_enter(event):
    # Enter in the editable combo: the typed name becomes a new item
    ui(editable).add(event["text"])
    show("New item in the combo: " + event["text"])


def on_spinner(event):
    show("Spinner: %d" % event["selection"])


def on_search(event):
    show("Search for: " + event["text"])


def on_scale(event):
    show("Scale: %d" % event["selection"])
    ui(progress).setSelection(event["selection"])     # Python changes another widget


def on_slider(event):
    show("Slider: %d" % event["selection"])


def on_time(event):
    show("Time: %02d:%02d" % (ui(time).getHours(), ui(time).getMinutes()))


def on_date(event):
    show("Date: %d-%02d-%02d" % (ui(date).getYear(), ui(date).getMonth() + 1, ui(date).getDay()))


def on_link(event):
    show("The link was clicked")


def on_list(event):
    show("List: item %d" % event["index"])


def on_double_click(event):
    show("Double click in the list on item %d" % event["index"])


def on_notes(event):
    show("Notes: %d characters" % len(event["text"]))


def on_table(event):
    row = ui(table).getItem(event["index"])           # the selected row
    show("Table: %s, %s" % (ui(row).getText(0), ui(row).getText(1)))


def on_tree(event):
    selected = ui(tree).getSelection()                # a list of the selected items
    show("Tree: " + ui(selected[0]).getText())


def on_canvas_click(event):
    show("Canvas: mouse button %d at x = %d, y = %d" % (event["button"], event["x"], event["y"]))


def on_calendar(event):
    show("Calendar: %d-%02d-%02d" % (ui(calendar).getYear(), ui(calendar).getMonth() + 1, ui(calendar).getDay()))


# Connect each widget with its function: java.listen(widget, event name, function)
# The event names are the names of SWT: "Selection" (clicked, chosen, moved),
# "DefaultSelection" (Enter or double click), "Modify" (the text changed),
# "MouseDown" (a mouse button pressed), ...
java.listen(text, "DefaultSelection", on_text_enter)
java.listen(text, "Modify", on_text_change)
java.listen(password, "Modify", on_password)
java.listen(button, "Selection", on_button)
java.listen(arrow, "Selection", on_arrow)
java.listen(check, "Selection", on_check)
java.listen(toggle, "Selection", on_toggle)
java.listen(radio_a, "Selection", on_radio)
java.listen(radio_b, "Selection", on_radio)
java.listen(combo, "Selection", on_combo)
java.listen(editable, "DefaultSelection", on_editable_enter)
java.listen(spinner, "Selection", on_spinner)
java.listen(search, "DefaultSelection", on_search)
java.listen(scale, "Selection", on_scale)
java.listen(slider, "Selection", on_slider)
java.listen(time, "Selection", on_time)
java.listen(date, "Selection", on_date)
java.listen(link, "Selection", on_link)
java.listen(items, "Selection", on_list)
java.listen(items, "DefaultSelection", on_double_click)
java.listen(notes, "Modify", on_notes)
java.listen(table, "Selection", on_table)
java.listen(tree, "Selection", on_tree)
java.listen(canvas, "MouseDown", on_canvas_click)
java.listen(calendar, "Selection", on_calendar)

print("Ready: use the widgets in the view 'My View'.")
# The listeners keep working after the script has finished, until the view is closed.
