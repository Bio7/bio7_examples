# A panel designed with the WindowBuilder and controlled by R: the Java class
# SamplePanel (Bio7_Java_Examples/src/gui/windowbuilder/SamplePanel.java) has only the
# widgets; R compiles it with bio7_java_source, creates it in the Custom
# perspective and listens to the events of its widgets (bio7_java_listen): a
# histogram explorer with the chart as SVG in the browser of the panel.
#
#   Panel <- bio7_java_source("SamplePanel.java")                # the class of a Java file (compiled by Bio7)
#   panel <- bio7_java_ui(Panel)$new(composite, SWT$NONE)        # the widget in the UI thread
#   bio7_java_listen(bio7_java_ui(panel)$getNewSample(), "Selection", function(e) ...)
#
# Change the design: open SamplePanel.java with the WindowBuilder (right click >
# Open With > WindowBuilder Editor, the Design tab), add a widget, expose it
# (right click > Expose component...) and run this script again (the file is
# compiled again).
#
# Start R in Bio7 and run the script in the R editor or with source().

Work <- J("com.eco.bio7.collection.Work")
CustomView <- J("com.eco.bio7.collection.CustomView")
SWT <- J("org.eclipse.swt.SWT")
ui <- bio7_java_ui

# The project Bio7_Java_Examples where it is (also imported from another folder, e.g., a git repository)
java_examples <- J("org.eclipse.core.resources.ResourcesPlugin")$getWorkspace()$getRoot()$getProject("Bio7_Java_Examples")$getLocation()$toOSString()
source_file <- file.path(java_examples, "src", "gui", "windowbuilder", "SamplePanel.java")
SamplePanel <- bio7_java_source(source_file)
cat("Compiled:", source_file, "\n")

# The panel in the Custom perspective
CUSTOM <- "com.eco.bio7.CustomPerspective"
Work$openPerspective(CUSTOM)
Work$setPerspectiveLabel(CUSTOM, "WindowBuilder Panel")
composite <- ui(CustomView$new("Histogram Explorer"))$getComposite("subRightTop")
ui(composite)$setLayout(J("org.eclipse.swt.layout.FillLayout")$new())
panel <- ui(SamplePanel)$new(composite, SWT$NONE)
ui(composite)$layout(TRUE)

# The widgets of the panel (its getters)
w <- list(distribution = ui(panel)$getDistribution(), size = ui(panel)$getSampleSize(), size_value = ui(panel)$getSizeValue(),
          bins = ui(panel)$getBins(), mean = ui(panel)$getShowMean(), title = ui(panel)$getTitle(),
          new_sample = ui(panel)$getNewSample(), status = ui(panel)$getStatus(), chart = ui(panel)$getChart())

# ---------------------------------------------------------------- the state and the chart

set.seed(1)
state <- new.env()
state$distribution <- "Normal"; state$n <- 300; state$bins <- 20; state$mean <- TRUE; state$title <- "A sample"

draw_sample <- function() {
  n <- state$n
  state$sample <- switch(state$distribution,
    Normal = rnorm(n, 10, 2),
    Exponential = rexp(n, 0.5),
    Uniform = runif(n, 0, 20),
    c(rnorm(n %/% 2, 6, 1.5), rnorm(n - n %/% 2, 14, 2)))
}

# The histogram as SVG in the browser of the panel
show <- function() {
  x <- state$sample
  h <- hist(x, breaks = seq(min(x), max(x), length.out = state$bins + 1), plot = FALSE)
  counts <- h$counts; edges <- h$breaks
  width <- 480; height <- 260; top <- max(1, counts); bw <- width / length(counts)
  px <- function(v) 40 + width * (v - edges[1]) / (edges[length(edges)] - edges[1])
  i <- seq_along(counts) - 1
  bars <- paste(sprintf('<rect x="%.1f" y="%.1f" width="%.1f" height="%.1f" fill="#4a90a4" stroke="#f4f6f8"/>',
                        40 + i * bw, 20 + height * (1 - counts / top), bw, height * counts / top), collapse = "")
  lines <- ""
  if (state$mean) {
    lines <- paste0(
      sprintf('<line x1="%.1f" y1="15" x2="%.1f" y2="%d" stroke="#e53935" stroke-width="2"/><text x="%.1f" y="12" fill="#e53935" text-anchor="middle">mean %.2f</text>',
              px(mean(x)), px(mean(x)), height + 20, px(mean(x)), mean(x)),
      sprintf('<line x1="%.1f" y1="15" x2="%.1f" y2="%d" stroke="#fb8c00" stroke-width="2"/><text x="%.1f" y="%d" fill="#fb8c00" text-anchor="middle">median %.2f</text>',
              px(median(x)), px(median(x)), height + 20, px(median(x)), height + 36, median(x)))
  }
  ui(w$chart)$setText(sprintf(paste0(
    '<html><body style="font-family: sans-serif; background: #f4f6f8; color: #223; margin: 10px">',
    '<h3 style="margin: 4px 0">%s</h3><div>%s, n = %d, sd = %.2f</div>',
    '<svg width="%d" height="%d" style="font-size: 12px">%s%s</svg></body></html>'),
    state$title, state$distribution, length(x), sd(x), width + 60, height + 50, bars, lines))
}

note <- function(text) ui(w$status)$setText(text)

# ---------------------------------------------------------------- the events of the widgets

bio7_java_listen(w$distribution, "Selection", function(e) {
  state$distribution <- e$text
  note(paste("Distribution:", e$text))
  draw_sample(); show()
})
bio7_java_listen(w$size, "Selection", function(e) {
  state$n <- as.integer(e$selection)
  ui(w$size_value)$setText(as.character(state$n))
  draw_sample(); show()
})
bio7_java_listen(w$bins, "Selection", function(e) {
  state$bins <- as.integer(e$selection)
  note(sprintf("Bins: %d", state$bins))
  show()
})
bio7_java_listen(w$mean, "Selection", function(e) {
  state$mean <- isTRUE(e$selection)
  show()
})
bio7_java_listen(w$title, "Modify", function(e) {
  state$title <- e$text
  show()
})
bio7_java_listen(w$new_sample, "Selection", function(e) {
  draw_sample()
  note(sprintf("A new sample of %d values", state$n))
  show()
})

draw_sample()
show()
cat("The panel is in the Custom perspective: change the controls.\n")
