# A custom view for beginners: step by step a view with the widgets of SWT in a
# grid, and R functions which react when you use a widget.
#
# The idea in three lines:
#   1. A custom view is an empty area (a "composite") in Bio7.
#   2. Widgets (buttons, texts, sliders, ...) are put into it.
#   3. bio7_java_listen(widget, "Selection", my_function) calls my_function when
#      the widget is used. R then reacts (here: it prints and shows a message).
#
# One rule: SWT widgets may only be created and changed in the user interface
# thread of Bio7. Therefore every widget call is wrapped in ui(...):
#   ui(button)$setText("OK")        instead of   button$setText("OK")
#
# Start R in Bio7, run the script (R editor or source()), then click, type and
# move the widgets in the view "My View" of the Custom perspective.
# The same example in Python: Bio7_Python_Examples/Bio7_API/34_Custom_View_for_Beginners.py

# The Java classes we need (J() gives a Java class)
Work <- J("com.eco.bio7.collection.Work")          # opens perspectives and views
CustomView <- J("com.eco.bio7.collection.CustomView")
SWT <- J("org.eclipse.swt.SWT")                    # the constants (styles) of SWT
GridLayout <- J("org.eclipse.swt.layout.GridLayout")
GridData <- J("org.eclipse.swt.layout.GridData")
ui <- bio7_java_ui                                 # short name: "in the UI thread"

# A new widget, e.g. new_widget("Button", parent, SWT$PUSH): the class from
# org.eclipse.swt.widgets, created in the UI thread
new_widget <- function(class, parent, style) {
  ui(J(paste0("org.eclipse.swt.widgets.", class)))$new(parent, as.integer(style))
}

# Several styles together, e.g. styles(SWT$BORDER, SWT$V_SCROLL) (in Java: SWT.BORDER | SWT.V_SCROLL)
styles <- function(...) Reduce(bitwOr, list(...))


# ---------------------------------------------------------------- 1. the custom view

# Open the Custom perspective (it has empty panels for our views)
Work$openPerspective("com.eco.bio7.CustomPerspective")

# A new view with the title "My View" in the upper left panel.
# getComposite returns the empty area of the view: the parent of our widgets.
view <- ui(CustomView$new("My View"))$getComposite("subLeftTop")

# A grid layout with 4 columns: label, widget (left half), label, widget (right half).
# The grid fills the cells row by row from left to right: so the widgets we add
# alternate between the left and the right half of the view.
ui(view)$setLayout(GridLayout$new(4L, FALSE))


# ---------------------------------------------------------------- 2. the widgets

# Adds a label with the name and then the widget (the next two cells of the grid).
# height: the height in pixels for tall widgets (0: the normal height).
# Returns the widget, so we can change it and listen to it.
add <- function(name, class, style, height = 0) {
  label <- new_widget("Label", view, SWT$NONE)
  ui(label)$setText(name)
  widget <- new_widget(class, view, style)
  # The widget fills the width of its column
  data <- GridData$new(SWT$FILL, if (height > 0) SWT$FILL else SWT$CENTER, TRUE, FALSE)
  if (height > 0) data$heightHint <- as.integer(height)   # a field of the Java object GridData
  ui(widget)$setLayoutData(data)
  widget
}

# Each block below is one row: a widget on the left, a widget on the right.

# A text field                                    | a password field (shows dots)
text <- add("Text", "Text", SWT$BORDER)
ui(text)$setText("Type here and press Enter")
password <- add("Password", "Text", styles(SWT$BORDER, SWT$PASSWORD))

# A push button                                   | an arrow button
button <- add("Button", "Button", SWT$PUSH)
ui(button)$setText("Click me")
arrow <- add("Arrow button", "Button", styles(SWT$ARROW, SWT$UP))

# A check box (a Button with the style CHECK)     | a toggle button (stays pressed)
check <- add("Check box", "Button", SWT$CHECK)
ui(check)$setText("Yes or no")
toggle <- add("Toggle button", "Button", SWT$TOGGLE)
ui(toggle)$setText("On / Off")

# Two radio buttons (only one of them can be selected)
radio_a <- add("Radio button", "Button", SWT$RADIO)
ui(radio_a)$setText("Option A")
ui(radio_a)$setSelection(TRUE)
radio_b <- add("Radio button", "Button", SWT$RADIO)
ui(radio_b)$setText("Option B")

# A combo box (a drop-down list)                  | a combo you can also type into
combo <- add("Combo", "Combo", SWT$READ_ONLY)
ui(combo)$setItems(c("Apple", "Banana", "Cherry"))
ui(combo)$select(0L)
editable <- add("Editable combo", "Combo", SWT$DROP_DOWN)
ui(editable)$setItems(c("Mouse", "Rat"))
ui(editable)$setText("Type a name, press Enter")

# A spinner (a number with up and down arrows)    | a search field
spinner <- add("Spinner", "Spinner", SWT$BORDER)
ui(spinner)$setMinimum(0L)
ui(spinner)$setMaximum(100L)
ui(spinner)$setSelection(5L)
search <- add("Search", "Text", styles(SWT$SEARCH, SWT$ICON_SEARCH, SWT$ICON_CANCEL))
ui(search)$setMessage("Search and press Enter")   # a grey hint in the empty field

# A scale (a slider with a range from 0 to 100)   | a slider (like a scroll bar)
scale <- add("Scale", "Scale", SWT$HORIZONTAL)
ui(scale)$setMaximum(100L)
slider <- add("Slider", "Slider", SWT$HORIZONTAL)

# A progress bar (the scale moves it)             | a time field
progress <- add("Progress bar", "ProgressBar", SWT$SMOOTH)
time <- add("Time", "DateTime", styles(SWT$TIME, SWT$SHORT))

# A date field                                    | a link (the part between <a> and </a> is clickable)
date <- add("Date", "DateTime", styles(SWT$DATE, SWT$DROP_DOWN))
link <- add("Link", "Link", SWT$NONE)
ui(link)$setText("Click <a>this link</a>")

# A list (several lines to choose from)           | a text with several lines
items <- add("List", "List", styles(SWT$BORDER, SWT$V_SCROLL), 80)
ui(items)$setItems(c("Red", "Green", "Blue", "Yellow"))
notes <- add("Notes", "Text", styles(SWT$BORDER, SWT$MULTI, SWT$WRAP, SWT$V_SCROLL), 80)
ui(notes)$setText("Several lines\nof text")

# A table with two columns and three rows         | a tree (items with sub-items)
table <- add("Table", "Table", styles(SWT$BORDER, SWT$FULL_SELECTION), 100)
ui(table)$setHeaderVisible(TRUE)
for (title in c("Animal", "Count")) {
  column <- new_widget("TableColumn", table, SWT$NONE)
  ui(column)$setText(title)
  ui(column)$setWidth(100L)
}
rows <- list(c("Fox", "3"), c("Hare", "12"), c("Owl", "5"))
for (row in rows) {
  table_item <- new_widget("TableItem", table, SWT$NONE)
  ui(table_item)$setText(row)
}
tree <- add("Tree", "Tree", SWT$BORDER, 100)
plants <- new_widget("TreeItem", tree, SWT$NONE)
ui(plants)$setText("Plants")
for (name in c("Oak", "Fern")) {
  tree_item <- new_widget("TreeItem", plants, SWT$NONE)
  ui(tree_item)$setText(name)
}
ui(plants)$setExpanded(TRUE)

# A canvas (an area for the mouse and drawing)    | a calendar
canvas <- add("Canvas (click)", "Canvas", SWT$BORDER, 150)
calendar <- add("Calendar", "DateTime", SWT$CALENDAR, 150)

# The last row: a label which spans the 3 cells after its name (the whole width).
# R writes the last event into it.
status <- add("Status", "Label", SWT$NONE)
ui(status)$setLayoutData(GridData$new(SWT$FILL, SWT$CENTER, TRUE, FALSE, 3L, 1L))
ui(status)$setText("Use a widget above")

# Arrange the widgets (needed after adding widgets to a visible view)
ui(view)$layout(TRUE)


# ---------------------------------------------------------------- 3. the listeners

# A listener is a normal R function with one argument: the event.
# The event is a list. The most useful entries:
#   e$text       the text of the widget (a text field, a button, a combo)
#   e$selection  TRUE/FALSE (check box, radio, toggle) or the number (spinner, scale, slider)
#   e$index      the selected item (combo, list, table), counted from 0
#   e$x, e$y, e$button   the mouse (a canvas)

# Prints the text in the console and shows it in the label "Status"
show <- function(text) {
  cat(text, "\n")
  ui(status)$setText(text)
}

on_text_enter <- function(e) show(paste("You pressed Enter in the text:", e$text))
on_text_change <- function(e) cat("The text is now:", e$text, "\n")   # only in the console (each key)
on_password <- function(e) show(paste("The password has", nchar(e$text), "characters"))
on_button <- function(e) show("The button was clicked")
on_arrow <- function(e) {
  # R changes another widget: the arrow counts the spinner up
  ui(spinner)$setSelection(as.integer(ui(spinner)$getSelection() + 1))
  show(paste("Arrow button: the spinner is now", ui(spinner)$getSelection()))
}
on_check <- function(e) show(paste("Check box selected:", e$selection))
on_toggle <- function(e) show(paste("Toggle button pressed:", e$selection))
# A radio button sends an event when it is selected AND when it is deselected
on_radio <- function(e) if (isTRUE(e$selection)) show(paste("Radio button:", e$text))
on_combo <- function(e) show(paste0("Combo: ", e$text, " (item ", e$index, ")"))
# Enter in the editable combo: the typed name becomes a new item
on_editable_enter <- function(e) {
  ui(editable)$add(e$text)
  show(paste("New item in the combo:", e$text))
}
on_spinner <- function(e) show(paste("Spinner:", e$selection))
on_search <- function(e) show(paste("Search for:", e$text))
on_scale <- function(e) {
  show(paste("Scale:", e$selection))
  ui(progress)$setSelection(as.integer(e$selection))   # R changes another widget
}
on_slider <- function(e) show(paste("Slider:", e$selection))
on_time <- function(e) show(sprintf("Time: %02d:%02d", ui(time)$getHours(), ui(time)$getMinutes()))
on_date <- function(e) {
  show(sprintf("Date: %d-%02d-%02d", ui(date)$getYear(), ui(date)$getMonth() + 1L, ui(date)$getDay()))
}
on_link <- function(e) show("The link was clicked")
on_list <- function(e) show(paste("List: item", e$index))
on_double_click <- function(e) show(paste("Double click in the list on item", e$index))
on_notes <- function(e) show(paste("Notes:", nchar(e$text), "characters"))
on_table <- function(e) {
  row <- ui(table)$getItem(as.integer(e$index))       # the selected row
  show(paste0("Table: ", ui(row)$getText(0L), ", ", ui(row)$getText(1L)))
}
on_tree <- function(e) {
  selected <- ui(tree)$getSelection()                  # a list of the selected items
  show(paste("Tree:", ui(selected[[1]])$getText()))
}
on_canvas_click <- function(e) {
  show(sprintf("Canvas: mouse button %d at x = %d, y = %d", e$button, e$x, e$y))
}
on_calendar <- function(e) {
  show(sprintf("Calendar: %d-%02d-%02d", ui(calendar)$getYear(), ui(calendar)$getMonth() + 1L, ui(calendar)$getDay()))
}

# Connect each widget with its function: bio7_java_listen(widget, event name, function)
# The event names are the names of SWT: "Selection" (clicked, chosen, moved),
# "DefaultSelection" (Enter or double click), "Modify" (the text changed),
# "MouseDown" (a mouse button pressed), ...
bio7_java_listen(text, "DefaultSelection", on_text_enter)
bio7_java_listen(text, "Modify", on_text_change)
bio7_java_listen(password, "Modify", on_password)
bio7_java_listen(button, "Selection", on_button)
bio7_java_listen(arrow, "Selection", on_arrow)
bio7_java_listen(check, "Selection", on_check)
bio7_java_listen(toggle, "Selection", on_toggle)
bio7_java_listen(radio_a, "Selection", on_radio)
bio7_java_listen(radio_b, "Selection", on_radio)
bio7_java_listen(combo, "Selection", on_combo)
bio7_java_listen(editable, "DefaultSelection", on_editable_enter)
bio7_java_listen(spinner, "Selection", on_spinner)
bio7_java_listen(search, "DefaultSelection", on_search)
bio7_java_listen(scale, "Selection", on_scale)
bio7_java_listen(slider, "Selection", on_slider)
bio7_java_listen(time, "Selection", on_time)
bio7_java_listen(date, "Selection", on_date)
bio7_java_listen(link, "Selection", on_link)
bio7_java_listen(items, "Selection", on_list)
bio7_java_listen(items, "DefaultSelection", on_double_click)
bio7_java_listen(notes, "Modify", on_notes)
bio7_java_listen(table, "Selection", on_table)
bio7_java_listen(tree, "Selection", on_tree)
bio7_java_listen(canvas, "MouseDown", on_canvas_click)
bio7_java_listen(calendar, "Selection", on_calendar)

cat("Ready: use the widgets in the view 'My View'.\n")
# The listeners keep working after the script has finished, until the view is closed.
