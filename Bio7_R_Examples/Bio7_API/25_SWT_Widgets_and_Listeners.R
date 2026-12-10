# SWT widgets and listeners in a custom view: many widgets of SWT on three tabs
# in the Custom perspective, each calls an R function (bio7_java_listen) which
# writes into an event log and changes other widgets.
#
#   Input:    Text, multi-line Text, Combo, Spinner, DateTime, push buttons
#   Choices:  check box, radio buttons in a Group, toggle button, List, Scale, Slider, ProgressBar
#   Data:     Table with columns, Tree, Link
#
#   view <- bio7_java_ui(CustomView$new("Title"))$getComposite("subLeftTop")   # a new tab, its composite
#   button <- bio7_java_ui(J("org.eclipse.swt.widgets.Button"))$new(view, SWT$PUSH)   # a widget (UI thread)
#   bio7_java_ui(button)$setText("Press")                                      # widget methods in the UI thread
#   bio7_java_listen(button, "Selection", function(e) ...)                     # fun(e) for an event
#
# The event is a list: type, x, y, button, character, keyCode, ... and the state
# of the widget: text, selection (a check box: TRUE/FALSE, a scale, slider or
# spinner: the value) and index (a combo, a list, a table: from 0).
# The (same) Python example: Bio7_Python_Examples/Bio7_API/33_SWT_Widgets_and_Listeners.py
#
# Start R in Bio7 and run the script in the R editor or with source().

Work <- J("com.eco.bio7.collection.Work")
CustomView <- J("com.eco.bio7.collection.CustomView")
SWT <- J("org.eclipse.swt.SWT")
GridData <- J("org.eclipse.swt.layout.GridData")
ui <- bio7_java_ui
# A new widget of org.eclipse.swt.widgets in the UI thread, e.g. widget_new("Button", parent, SWT$PUSH)
widget_new <- function(class, ...) ui(J(paste0("org.eclipse.swt.widgets.", class)))$new(...)

Work$openPerspective("com.eco.bio7.CustomPerspective")

# Layout data: the widget fills its cell (spans columns, grows in height)
fill <- function(span = 1L, grow = FALSE, height = 0L) {
  d <- GridData$new(SWT$FILL, if (grow) SWT$FILL else SWT$CENTER, TRUE, grow, as.integer(span), 1L)
  if (height > 0) d$heightHint <- as.integer(height)   # a public field of the Java object
  d
}

# A tab of the tab folder with a grid of two columns (labels, widgets)
page <- function(folder, title) {
  composite <- widget_new("Composite", folder, SWT$NONE)
  ui(composite)$setLayout(J("org.eclipse.swt.layout.GridLayout")$new(2L, FALSE))
  item <- widget_new("TabItem", folder, SWT$NONE)
  ui(item)$setText(title)
  ui(item)$setControl(composite)
  composite
}

# A label in the left column and a widget in the right one
widget <- function(parent, class, style, label = "") {
  lbl <- widget_new("Label", parent, SWT$NONE)
  ui(lbl)$setText(label)
  wd <- widget_new(class, parent, as.integer(style))
  ui(wd)$setLayoutData(fill())
  wd
}

# ---------------------------------------------------------------- the event log (lower left panel)

events <- ui(CustomView$new("Events"))$getComposite("subLeftBottom")
ui(events)$setLayout(J("org.eclipse.swt.layout.GridLayout")$new(1L, FALSE))
status <- widget_new("Label", events, SWT$NONE)
ui(status)$setLayoutData(fill())
log <- widget_new("List", events, bitwOr(SWT$BORDER, SWT$V_SCROLL))
ui(log)$setLayoutData(fill(grow = TRUE))
ui(events)$layout(TRUE)

# A line at the top of the log and in the status label
note <- function(text) {
  ui(log)$add(text, 0L)
  ui(status)$setText(text)
}

# ---------------------------------------------------------------- the widgets (upper left panel)

view <- ui(CustomView$new("Widgets"))$getComposite("subLeftTop")
ui(view)$setLayout(J("org.eclipse.swt.layout.FillLayout")$new())
folder <- widget_new("TabFolder", view, SWT$TOP)

# Input
p <- page(folder, "Input")
name <- widget(p, "Text", SWT$BORDER, "Name")
ui(name)$setText("Bio7")
ui(name)$setMessage("Your name")                             # a hint in an empty text
notes <- widget(p, "Text", bitwOr(bitwOr(SWT$BORDER, SWT$MULTI), bitwOr(SWT$WRAP, SWT$V_SCROLL)), "Notes")
ui(notes)$setLayoutData(fill(grow = TRUE, height = 60))
species <- widget(p, "Combo", SWT$DROP_DOWN, "Species")      # editable: Enter adds the text
ui(species)$setItems(c("Fox", "Hare", "Lynx", "Owl"))        # a character vector as String[]
ui(species)$select(0L)
weight <- widget(p, "Spinner", SWT$BORDER, "Weight (kg)")
ui(weight)$setValues(42L, 0L, 1000L, 1L, 1L, 10L)            # 4.2: value, min, max, digits, step, page
date <- widget(p, "DateTime", bitwOr(SWT$DATE, SWT$DROP_DOWN), "Date")
greet <- widget(p, "Button", SWT$PUSH)
ui(greet)$setText("Say hello")
record <- widget(p, "Button", SWT$PUSH)
ui(record)$setText("Add a record to the table")

# Choices
p <- page(folder, "Choices")
check <- widget(p, "Button", SWT$CHECK)
ui(check)$setText("Show details")
group <- widget_new("Group", p, SWT$NONE)
ui(group)$setText("Habitat")
ui(group)$setLayout(J("org.eclipse.swt.layout.RowLayout")$new(SWT$HORIZONTAL))
ui(group)$setLayoutData(fill(2L))
radios <- lapply(c("Forest", "Meadow", "Wetland"), function(text) {
  radio <- widget_new("Button", group, SWT$RADIO)
  ui(radio)$setText(text)
  radio
})
ui(radios[[1]])$setSelection(TRUE)
toggle <- widget(p, "Button", SWT$TOGGLE)
ui(toggle)$setText("Night mode (toggle)")
traits <- widget(p, "List", bitwOr(bitwOr(SWT$BORDER, SWT$MULTI), SWT$V_SCROLL), "Traits")
ui(traits)$setItems(c("Nocturnal", "Herbivore", "Carnivore", "Migratory", "Endangered"))
ui(traits)$setLayoutData(fill(grow = TRUE, height = 70))
scale <- widget(p, "Scale", SWT$HORIZONTAL, "Scale")
ui(scale)$setMaximum(100L)
ui(scale)$setSelection(30L)
slider <- widget(p, "Slider", SWT$HORIZONTAL, "Slider")
ui(slider)$setValues(30L, 0L, 110L, 10L, 1L, 10L)            # value, min, max, thumb, step, page
progress <- widget(p, "ProgressBar", SWT$SMOOTH, "Progress")
ui(progress)$setSelection(30L)

# Data
p <- page(folder, "Data")
table <- widget_new("Table", p, bitwOr(bitwOr(SWT$BORDER, SWT$FULL_SELECTION), SWT$V_SCROLL))
ui(table)$setHeaderVisible(TRUE)
ui(table)$setLinesVisible(TRUE)
ui(table)$setLayoutData(fill(2L, TRUE))
for (text in c("Species", "Weight", "Date", "Habitat")) {
  column <- widget_new("TableColumn", table, SWT$NONE)
  ui(column)$setText(text)
  ui(column)$setWidth(90L)
}
add_row <- function(row) ui(widget_new("TableItem", table, SWT$NONE))$setText(row)   # setText(String[])
add_row(c("Fox", "6.5", "2026-05-02", "Forest"))
add_row(c("Hare", "3.8", "2026-05-03", "Meadow"))
tree <- widget_new("Tree", p, SWT$BORDER)
ui(tree)$setLayoutData(fill(2L, TRUE))
groups <- list(Mammals = c("Fox", "Hare", "Lynx"), Birds = c("Owl", "Crane"))
for (g in names(groups)) {
  parent <- widget_new("TreeItem", tree, SWT$NONE)
  ui(parent)$setText(g)
  for (member in groups[[g]]) ui(widget_new("TreeItem", parent, SWT$NONE))$setText(member)
  ui(parent)$setExpanded(TRUE)
}
link <- widget_new("Link", p, SWT$NONE)
ui(link)$setText('The widgets of SWT: <a href="https://www.eclipse.org/swt/widgets/">eclipse.org/swt/widgets</a>')
ui(link)$setLayoutData(fill(2L))

ui(folder)$setSelection(0L)
ui(view)$layout(TRUE)

# ---------------------------------------------------------------- the listeners

habitat <- function() {
  for (r in radios) if (isTRUE(ui(r)$getSelection())) return(ui(r)$getText())
  ""
}
date_text <- function() sprintf("%04d-%02d-%02d", ui(date)$getYear(), ui(date)$getMonth() + 1L, ui(date)$getDay())

listeners <- list(
  list(greet, "Selection", function(e) note(paste0("Hello, ", ui(name)$getText(), "!"))),
  # DefaultSelection: Enter in a single-line text
  list(name, "DefaultSelection", function(e) note(paste("Enter in the name:", e$text))),
  # Modify: each change of the text
  list(notes, "Modify", function(e) ui(status)$setText(sprintf("Notes: %d characters", nchar(e$text)))),
  list(species, "Selection", function(e) note(sprintf("Species: %s (index %d)", e$text, e$index))),
  # Enter in the editable combo: a new item
  list(species, "DefaultSelection", function(e) {
    text <- trimws(e$text)
    if (nzchar(text) && !(text %in% ui(species)$getItems())) {
      ui(species)$add(text)
      note(paste("New species:", text))
    }
  }),
  list(weight, "Selection", function(e) note(sprintf("Weight: %.1f kg", e$selection / 10))),
  list(date, "Selection", function(e) note(paste("Date:", date_text()))),
  list(record, "Selection", function(e) {
    row <- c(ui(species)$getText(), sprintf("%.1f", ui(weight)$getSelection() / 10), date_text(), habitat())
    add_row(row)
    ui(folder)$setSelection(2L)
    note(paste("Record added:", paste(row, collapse = ", ")))
  }),
  list(check, "Selection", function(e) note(paste("Show details:", e$selection))),
  list(toggle, "Selection", function(e) note(paste("Night mode:", if (isTRUE(e$selection)) "on" else "off"))),
  # String[]: all selected items
  list(traits, "Selection", function(e) {
    selected <- ui(traits)$getSelection()
    note(paste("Traits:", if (length(selected)) paste(selected, collapse = ", ") else "none"))
  }),
  # The scale moves the slider and the progress bar (and the slider the scale)
  list(scale, "Selection", function(e) {
    ui(slider)$setSelection(as.integer(e$selection))
    ui(progress)$setSelection(as.integer(e$selection))
    ui(status)$setText(paste("Scale:", e$selection))
  }),
  list(slider, "Selection", function(e) {
    ui(scale)$setSelection(as.integer(e$selection))
    ui(progress)$setSelection(as.integer(e$selection))
    ui(status)$setText(paste("Slider:", e$selection))
  }),
  list(table, "Selection", function(e) {
    item <- ui(table)$getItem(as.integer(e$index))
    note(sprintf("Table row %d: %s, %s kg", e$index + 1, ui(item)$getText(0L), ui(item)$getText(1L)))
  }),
  # DefaultSelection: a double click (or Enter) removes the row
  list(table, "DefaultSelection", function(e) {
    ui(table)$remove(as.integer(e$index))
    note(sprintf("Table row %d removed", e$index + 1))
  }),
  # TreeItem[]: a list of proxies
  list(tree, "Selection", function(e) {
    items <- ui(tree)$getSelection()
    if (length(items)) {
      item <- items[[1]]
      parent <- ui(item)$getParentItem()
      note(paste0("Tree: ", ui(item)$getText(), if (is.null(parent)) "" else paste0(" (", ui(parent)$getText(), ")")))
    }
  }),
  list(link, "Selection", function(e) {
    ui(J("org.eclipse.swt.program.Program"))$launch("https://www.eclipse.org/swt/widgets/")
    note("Link: opened in the web browser")
  }),
  list(folder, "Selection", function(e) ui(status)$setText(paste("Tab:", ui(ui(folder)$getItem(as.integer(e$index)))$getText())))
)
for (l in listeners) bio7_java_listen(l[[1]], l[[2]], l[[3]])
# Selection of a radio button: for the deselected and the selected one
for (r in radios) bio7_java_listen(r, "Selection", function(e) if (isTRUE(e$selection)) note(paste("Habitat:", e$text)))

note("Ready: the widgets are in the tab 'Widgets', the events in 'Events'")
