# Widgets which call R: a histogram explorer in the Custom perspective. The
# controls (a combo, a slider, a spinner, a check box, a text and buttons) call
# R functions with bio7_java_listen; a browser widget shows the histogram (SVG),
# a list logs the events, a canvas shows the mouse clicks and the keys.
#
#   id <- bio7_java_listen(widget, "Selection", function(e) ...)   # fun(e) for an event of the widget
#   bio7_java_unlisten(id)                                         # removes the listener
#
# The event is a list: type, widget, x, y, button, count, character, keyCode,
# stateMask, detail and the state of the widget when the event happened: text (a
# text, a button, a combo), selection (a check box: TRUE or FALSE, a slider or a
# spinner: the value), index (a combo or a list: the item, from 0). The events are
# the names of the event constants of SWT:
#
#   Selection         a button pressed, a check box changed, a slider moved, a combo or list item chosen
#   DefaultSelection  Enter in a text, a double click in a list
#   Modify            the text of a text field changed
#   MouseDown, MouseUp, MouseDoubleClick, MouseWheel   the mouse (x, y, button)
#   KeyDown, KeyUp    a key (character, keyCode)
#   FocusIn, FocusOut, Resize, Dispose
#
# The functions run when R is free (not in the UI thread): the widgets are changed
# with bio7_java_ui(). They are called also after the script has finished, until
# the widgets are closed or bio7_java_unlisten() is called. The state of the
# explorer is an environment (the functions change it).
#
# Start R in Bio7 and run the script in the R editor or with source().

Work <- J("com.eco.bio7.collection.Work")
CustomView <- J("com.eco.bio7.collection.CustomView")
SWT <- J("org.eclipse.swt.SWT")
ui_new <- function(class, ...) bio7_java_ui(J(class))$new(...)
ui <- bio7_java_ui

CUSTOM <- "com.eco.bio7.CustomPerspective"
Work$openPerspective(CUSTOM)
Work$setPerspectiveLabel(CUSTOM, "Histogram Explorer")

# ---------------------------------------------------------------- the state of the explorer

set.seed(42)
state <- new.env()
state$distribution <- "Normal"
state$n <- 200
state$bins <- 20
state$mean <- TRUE
state$title <- "A sample"

new_sample <- function() {
  state$sample <- switch(state$distribution,
    Normal = rnorm(state$n, 10, 2),
    Exponential = rexp(state$n, 0.5),
    runif(state$n, 0, 20))
}

# ---------------------------------------------------------------- the panels

panel <- function(location, title, lay) {
  composite <- bio7_java_ui(CustomView$new(title))$getComposite(location)
  ui(composite)$setLayout(lay)
  composite
}

# A label and a widget in the two columns of the grid
labeled <- function(parent, text, class, style) {
  label <- ui_new("org.eclipse.swt.widgets.Label", parent, SWT$NONE)
  ui(label)$setText(text)
  widget <- ui_new(class, parent, as.integer(style))
  ui(widget)$setLayoutData(J("org.eclipse.swt.layout.GridData")$new(SWT$FILL, SWT$CENTER, TRUE, FALSE))
  widget
}

# The controls (subLeftTop)
controls <- panel("subLeftTop", "Controls", J("org.eclipse.swt.layout.GridLayout")$new(2L, FALSE))
combo <- labeled(controls, "Distribution", "org.eclipse.swt.widgets.Combo", SWT$READ_ONLY)
for (item in c("Normal", "Exponential", "Uniform")) ui(combo)$add(item)
ui(combo)$select(0L)
scale <- labeled(controls, "Sample size", "org.eclipse.swt.widgets.Scale", SWT$HORIZONTAL)
ui(scale)$setMinimum(10L)
ui(scale)$setMaximum(2000L)
ui(scale)$setSelection(as.integer(state$n))
spinner <- labeled(controls, "Bins", "org.eclipse.swt.widgets.Spinner", SWT$BORDER)
ui(spinner)$setValues(as.integer(state$bins), 3L, 60L, 0L, 1L, 5L)
check <- labeled(controls, "", "org.eclipse.swt.widgets.Button", SWT$CHECK)
ui(check)$setText("Show the mean")
ui(check)$setSelection(TRUE)
title <- labeled(controls, "Title (Enter: log it)", "org.eclipse.swt.widgets.Text", SWT$BORDER)
ui(title)$setText(state$title)
again <- labeled(controls, "", "org.eclipse.swt.widgets.Button", SWT$PUSH)
ui(again)$setText("New sample")
stop_button <- labeled(controls, "", "org.eclipse.swt.widgets.Button", SWT$PUSH)
ui(stop_button)$setText("Stop listening")
ui(controls)$layout(TRUE)

# The histogram in a browser widget (subRightTop)
view <- panel("subRightTop", "Histogram", J("org.eclipse.swt.layout.FillLayout")$new())
browser <- ui_new("org.eclipse.swt.browser.Browser", view, SWT$NONE)
ui(view)$layout(TRUE)

# The log of the events (subLeftBottom) and a canvas for the mouse and the keys (subRightBottomLeft)
events <- panel("subLeftBottom", "Events", J("org.eclipse.swt.layout.FillLayout")$new())
log_list <- ui_new("org.eclipse.swt.widgets.List", events, bitwOr(as.integer(SWT$V_SCROLL), as.integer(SWT$BORDER)))
ui(events)$layout(TRUE)
pad <- panel("subRightBottomLeft", "Mouse and keys", J("org.eclipse.swt.layout.FillLayout")$new())
canvas <- ui_new("org.eclipse.swt.widgets.Canvas", pad, SWT$BORDER)
info <- ui_new("org.eclipse.swt.widgets.Label", canvas, SWT$NONE)
ui(info)$setText("Click here, then type")
ui(info)$setBounds(10L, 10L, 400L, 40L)
ui(pad)$layout(TRUE)

# A line at the top of the event log (at most 200 lines)
note <- function(text) {
  ui(log_list)$add(text, 0L)
  if (ui(log_list)$getItemCount() > 200) ui(log_list)$remove(200L)
}

# The histogram as SVG in the browser widget
draw <- function() {
  x <- state$sample
  h <- hist(x, breaks = seq(min(x), max(x), length.out = state$bins + 1), plot = FALSE)
  counts <- h$counts; edges <- h$breaks
  width <- 520; height <- 260; top <- max(1, counts)
  bw <- width / length(counts)
  i <- seq_along(counts) - 1
  bars <- paste(sprintf('<rect x="%.1f" y="%.1f" width="%.1f" height="%.1f" fill="#4a90a4" stroke="#f4f6f8"/>',
                        40 + i * bw, 20 + height * (1 - counts / top), bw, height * counts / top), collapse = "")
  axis <- sprintf('<text x="40" y="%d">%.1f</text><text x="%d" y="%d" text-anchor="end">%.1f</text>',
                  height + 40, edges[1], 40 + width, height + 40, edges[length(edges)])
  mean_line <- ""
  if (state$mean) {
    mx <- 40 + width * (mean(x) - edges[1]) / (edges[length(edges)] - edges[1])
    mean_line <- sprintf(paste0('<line x1="%.1f" y1="15" x2="%.1f" y2="%d" stroke="#e53935" stroke-width="2"/>',
                                '<text x="%.1f" y="12" fill="#e53935" text-anchor="middle">mean %.2f</text>'), mx, mx, height + 20, mx, mean(x))
  }
  ui(browser)$setText(sprintf(paste0(
    '<html><body style="font-family: sans-serif; background: #f4f6f8; color: #223; margin: 12px">',
    '<h3>%s</h3><p>%s distribution, n = %d, sd = %.2f</p>',
    '<svg width="%d" height="%d" style="font-size: 12px">%s%s%s</svg></body></html>'),
    state$title, state$distribution, length(x), sd(x), width + 60, height + 50, bars, axis, mean_line))
}

# ---------------------------------------------------------------- the listeners

listeners <- c(
  # a combo: e$text is the chosen item, e$index its position
  bio7_java_listen(combo, "Selection", function(e) {
    state$distribution <- e$text
    note(sprintf("Combo: %s (index %d)", e$text, as.integer(e$index)))
    new_sample(); draw()
  }),
  # a slider: e$selection is its value
  bio7_java_listen(scale, "Selection", function(e) {
    state$n <- as.integer(e$selection)
    new_sample(); draw()
  }),
  bio7_java_listen(spinner, "Selection", function(e) {
    state$bins <- as.integer(e$selection)
    note(sprintf("Spinner: %d bins", state$bins))
    draw()
  }),
  # a check box: e$selection is TRUE or FALSE
  bio7_java_listen(check, "Selection", function(e) {
    state$mean <- isTRUE(e$selection)
    note(sprintf("Check box: %s", state$mean))
    draw()
  }),
  # Modify: each change of the text
  bio7_java_listen(title, "Modify", function(e) {
    state$title <- e$text
    draw()
  }),
  # DefaultSelection: Enter in the text
  bio7_java_listen(title, "DefaultSelection", function(e) note(sprintf("Enter in the text: \"%s\"", e$text))),
  bio7_java_listen(again, "Selection", function(e) {
    note("Button: a new sample")
    new_sample(); draw()
  }),
  bio7_java_listen(canvas, "MouseDown", function(e) {
    ui(canvas)$setFocus()
    ui(info)$setText(sprintf("Mouse button %d at x = %d, y = %d", as.integer(e$button), as.integer(e$x), as.integer(e$y)))
    note(sprintf("Mouse: button %d at (%d, %d)", as.integer(e$button), as.integer(e$x), as.integer(e$y)))
  }),
  bio7_java_listen(canvas, "KeyDown", function(e) {
    key <- if (nzchar(e$character)) e$character else sprintf("keyCode %d", as.integer(e$keyCode))
    ui(info)$setText(paste("Key:", key))
    note(paste("Key:", key))
  }))

# bio7_java_unlisten: the widgets stay, they don't call R anymore
stop_id <- bio7_java_listen(stop_button, "Selection", function(e) {
  for (id in c(listeners, stop_id)) bio7_java_unlisten(id)
  note("All listeners removed")
  ui(stop_button)$setEnabled(FALSE)
})

new_sample()
draw()
note("Ready: change the controls")
cat("The Histogram Explorer is in the Custom perspective: change the controls, click and type in the canvas.\n")
