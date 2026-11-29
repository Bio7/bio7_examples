# Views and perspectives of Bio7 from R with the Java API: open, activate and
# close views, switch perspectives, rename the Custom perspective and fill its
# panels with SWT widgets (text, a label updated by the script, an HTML report,
# a slider and a button which call R) and with an image of ImageJ in its
# own view.
#
#   Work <- J("com.eco.bio7.collection.Work")
#   Work$openPerspective("com.eco.bio7.CustomPerspective")    # a perspective by its id
#   Work$openView("com.eco.bio7.browser.Browser")             # a view by its id
#   panel <- bio7_java_ui(J("com.eco.bio7.collection.CustomView")$new("Tab"))$getComposite("subLeftTop")
#   label <- bio7_java_ui(J("org.eclipse.swt.widgets.Label"))$new(panel, SWT$NONE)  # in the UI thread
#   bio7_java_ui(label)$setText("Hello")                       # methods of widgets in the UI thread
#
#   bio7_java_listen(button, "Selection", function(e) print(e$text))  # a click calls R
#
# SWT widgets must be created and changed in the UI thread: bio7_java_ui(cls)$new(...)
# creates an object in the UI thread, bio7_java_ui(obj)$method(...) calls a method
# there. bio7_java_listen(widget, event, fun) calls an R function for an event of a
# widget (a click of a button, a moved slider, a typed text); the function runs when
# R is free, after the script too.
#
# Start R in Bio7 and run the script in the R editor or with source().

Work <- J("com.eco.bio7.collection.Work")
CustomView <- J("com.eco.bio7.collection.CustomView")
SWT <- J("org.eclipse.swt.SWT")
Text <- J("org.eclipse.swt.widgets.Text")
Label <- J("org.eclipse.swt.widgets.Label")
Browser <- J("org.eclipse.swt.browser.Browser")
FillLayout <- J("org.eclipse.swt.layout.FillLayout")

# ---------------------------------------------------------------- the ids

# The perspectives of Bio7 (the ids, the labels of the perspective bar)
PERSPECTIVES <- c(
  "Resource"       = "com.eco.bio7.bio7resource",
  "R"              = "com.eco.bio7.rbridge.RPerspective",
  "Python"         = "com.eco.bio7.pybridge.PythonPerspective",
  "Image Analysis" = "com.eco.bio7.rbridge.RImagePerspective",
  "ImageJ Edit"    = "com.eco.bio7.ijmacro.editor.perspectives.ImageJEditPerspective",
  "Document"       = "com.eco.bio7.document.DocumentPerspective",
  "3d"             = "com.eco.bio7.perspective_3d",
  "WorldWind"      = "com.eco.bio7.WorldWind.3dglobe",
  "Web"            = "com.eco.bio7.browser.HtmlEditorPerspective",
  "Custom"         = "com.eco.bio7.CustomPerspective")

# Some views of Bio7 (Window > Show View lists all of them)
VIEWS <- c(
  "ImageJ-Canvas"  = "com.eco.bio7.imagej",
  "ImageJ-Toolbar" = "com.eco.bio7.ijtoolbar",
  "Thumbnails"     = "com.eco.bio7.thumbnails",
  "Browser"        = "com.eco.bio7.browser.Browser",
  "R-Shell"        = "com.eco.bio7.RShell",
  "Python-Shell"   = "com.eco.bio7.PythonShell",
  "Table"          = "com.eco.bio7.rbridge.RTable",
  "Space (3D)"     = "com.eco.bio7.spatial",
  "Options Space"  = "com.eco.bio7.discrete3d.Options3d",
  "WorldWind"      = "com.eco.bio7.worldwind.WorldWindView",
  "Console"        = "org.eclipse.ui.console.ConsoleView")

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
Work$openPerspective(PERSPECTIVES[["Image Analysis"]])
Work$openView(VIEWS[["Thumbnails"]])
Work$activateView(VIEWS[["ImageJ-Canvas"]])
cat("Opened the perspective", Work$getPerspectiveLabel(PERSPECTIVES[["Image Analysis"]]), "\n")
Sys.sleep(1.5)
# Close the view again
Work$closeView(VIEWS[["Thumbnails"]])

# ---------------------------------------------------------------- the Custom perspective

custom <- PERSPECTIVES[["Custom"]]
Work$openPerspective(custom)
# The label and the icon of the Custom perspective in the perspective bar
# (setPerspectiveLabel(custom, NULL) and setPerspectiveIcon(custom, NULL): the original)
Work$setPerspectiveLabel(custom, "My Analysis")
Work$setPerspectiveIcon(custom, "platform:/plugin/com.eco.bio7/icons/perspective/simulationpersp.svg")

# Some data for the panels
set.seed(1)
groups <- list(Meadow = rnorm(40, 12, 3), Forest = rnorm(40, 8, 2), Wetland = rnorm(40, 15, 4))

# An empty panel of the Custom perspective (a custom view with a tab) with a FillLayout
panel <- function(location, title) {
  composite <- bio7_java_ui(CustomView$new(title))$getComposite(location)
  bio7_java_ui(composite)$setLayout(FillLayout$new())
  composite
}

# SWT styles are bit flags: combined with bitwOr
style <- function(...) Reduce(bitwOr, lapply(list(...), as.integer))

# 1. A text field with the statistics (subLeftTop)
notes <- panel("subLeftTop", "Statistics")
text <- bio7_java_ui(Text)$new(notes, style(SWT$MULTI, SWT$V_SCROLL, SWT$READ_ONLY, SWT$WRAP))
show_statistics <- function() {
  lines <- c("Group      n    mean    sd", strrep("-", 28),
             sprintf("%-9s %3d  %6.2f  %5.2f", names(groups), lengths(groups), sapply(groups, mean), sapply(groups, sd)))
  bio7_java_ui(text)$setText(paste(lines, collapse = "\n"))
}
show_statistics()
bio7_java_ui(notes)$layout(TRUE)

# 2. An HTML report with a bar chart (SVG) in a browser widget (subRightTop)
report <- panel("subRightTop", "Report")
browser <- bio7_java_ui(Browser)$new(report, SWT$NONE)
show_report <- function() {
  means <- sapply(groups, mean)
  h <- 150 * means / max(means)
  x <- 40 + (seq_along(means) - 1) * 100
  bars <- paste0(sprintf('<rect x="%d" y="%.1f" width="60" height="%.1f" fill="#4a90a4"/>', x, 175 - h, h),
                 sprintf('<text x="%d" y="195" text-anchor="middle">%s</text>', x + 30, names(means)),
                 sprintf('<text x="%d" y="%.1f" text-anchor="middle">%.1f</text>', x + 30, 168 - h, means), collapse = "")
  bio7_java_ui(browser)$setText(paste0(
    '<html><body style="font-family: sans-serif; background: #f4f6f8; color: #223">',
    '<h2>Report from R</h2><p>The mean of each group (40 values each).</p>',
    '<svg width="', 60 + 100 * length(means), '" height="210" style="font-size: 13px">', bars, '</svg></body></html>'))
}
show_report()
bio7_java_ui(report)$layout(TRUE)

# 3. An image of the script in a panel: Work$showImageInPanel shows an ImageJ
# image in its own view (the "Image" view of ImageJ) at the place of a panel; the
# view keeps working (closing the view closes the image). Other open views are
# moved with Work$moveViewToCustomPanel(view id, secondary id or NULL, panel).
xy <- expand.grid(x = 0:299, y = 0:199)
z <- sin(xy$x / 15) * cos(xy$y / 12) * 100
imp <- J("ij.ImagePlus")$new("Waves (R)", J("ij.process.FloatProcessor")$new(300L, 200L, z))
Work$showImageInPanel(imp, "subRightBottomLeft")

# 4. A label which the script updates: the progress of a calculation (subLeftBottom)
status <- panel("subLeftBottom", "Status")
label <- bio7_java_ui(Label)$new(status, SWT$WRAP)
bio7_java_ui(status)$layout(TRUE)
total <- 0
for (step in 1:20) {
  total <- total + sd(rnorm(100000))
  bio7_java_ui(label)$setText(sprintf("Step %d of 20\nThe mean sd so far: %.5f", step, total / step))
  Sys.sleep(0.15)
}
bio7_java_ui(label)$setText(sprintf("Done: the mean sd of 20 samples is %.5f", total / 20))

# 5. Controls which call R (subRightBottomRight): a slider for the mean of a new
# group and a button which adds the group (bio7_java_listen: the event is a list
# with the state of the widget, e.g., e$selection of the slider)
controls <- bio7_java_ui(CustomView$new("Controls"))$getComposite("subRightBottomRight")
bio7_java_ui(controls)$setLayout(J("org.eclipse.swt.layout.RowLayout")$new(SWT$VERTICAL))
caption <- bio7_java_ui(Label)$new(controls, SWT$NONE)
bio7_java_ui(caption)$setText("Mean of a new group: 10")
slider <- bio7_java_ui(J("org.eclipse.swt.widgets.Scale"))$new(controls, SWT$HORIZONTAL)
bio7_java_ui(slider)$setMinimum(0L)
bio7_java_ui(slider)$setMaximum(30L)
bio7_java_ui(slider)$setSelection(10L)
button <- bio7_java_ui(J("org.eclipse.swt.widgets.Button"))$new(controls, SWT$PUSH)
bio7_java_ui(button)$setText("Add a group")
bio7_java_ui(controls)$layout(TRUE)

bio7_java_listen(slider, "Selection", function(e) {
  bio7_java_ui(caption)$setText(sprintf("Mean of a new group: %d", as.integer(e$selection)))
})

bio7_java_listen(button, "Selection", function(e) {
  m <- bio7_java_ui(slider)$getSelection()
  name <- sprintf("Group %d", length(groups) + 1)
  # <<-: the groups of the script (the global environment)
  groups[[name]] <<- rnorm(40, m, 3)
  cat("Added", name, "with the mean", m, "\n")
  show_statistics()
  show_report()
})

cat("The Custom perspective is filled: move the slider and add groups with the button.\n")
cat("Close the perspective (right click on 'My Analysis' > Close) to reset it.\n")
