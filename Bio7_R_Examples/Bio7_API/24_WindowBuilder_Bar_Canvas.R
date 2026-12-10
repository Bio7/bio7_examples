# A custom widget which paints in Java, with the data and the events in R:
# BarChartPanel (designed with the WindowBuilder) contains BarCanvas, a bar chart
# which paints itself in Java (Bio7_Java_Examples/src/gui/windowbuilder). R
# computes the data and gives it to the canvas (setValues, setLabels, setTitle);
# a click on a bar selects it (getBarAt gives the bar under the mouse), the arrow
# keys move the selection, "Animate" sends 120 new data sets in a row.
#
#   Panel <- bio7_java_source("BarChartPanel.java")       # compiles the panel and BarCanvas
#   canvas <- bio7_java_ui(panel)$getCanvas()
#   bio7_java_ui(canvas)$setValues(as.numeric(counts))    # a numeric vector as double[]: the canvas repaints itself
#   bio7_java_listen(canvas, "MouseDown", function(e) bio7_java_ui(canvas)$setSelected(bio7_java_ui(canvas)$getBarAt(e$x)))
#
# Painting in Java is fast (the canvas repaints itself when resized or covered);
# R only sends new data. Change the canvas (e.g., the colors in paint) or the
# panel with the WindowBuilder and run the script again.
#
# Start R in Bio7 and run the script in the R editor or with source().

Work <- J("com.eco.bio7.collection.Work")
CustomView <- J("com.eco.bio7.collection.CustomView")
SWT <- J("org.eclipse.swt.SWT")
ui <- bio7_java_ui

# The project Bio7_Java_Examples where it is (also imported from another folder, e.g., a git repository)
java_examples <- J("org.eclipse.core.resources.ResourcesPlugin")$getWorkspace()$getRoot()$getProject("Bio7_Java_Examples")$getLocation()$toOSString()
BarChartPanel <- bio7_java_source(file.path(java_examples, "src", "gui", "windowbuilder", "BarChartPanel.java"))

CUSTOM <- "com.eco.bio7.CustomPerspective"
Work$openPerspective(CUSTOM)
Work$setPerspectiveLabel(CUSTOM, "Bar Canvas")
composite <- ui(CustomView$new("Bar Chart"))$getComposite("subRightTop")
ui(composite)$setLayout(J("org.eclipse.swt.layout.FillLayout")$new())
panel <- ui(BarChartPanel)$new(composite, SWT$NONE)
ui(composite)$layout(TRUE)

w <- list(data = ui(panel)$getDataSet(), bins = ui(panel)$getBins(), new_data = ui(panel)$getNewData(),
          animate = ui(panel)$getAnimate(), canvas = ui(panel)$getCanvas(), status = ui(panel)$getStatus())
draw <- ui(w$canvas)

# ---------------------------------------------------------------- the data

set.seed(3)
state <- new.env()
state$data <- "Histogram of a sample"
state$bins <- 24
state$sample <- rnorm(1000, 10, 2.5)
species <- c("Calluna", "Erica", "Genista", "Molinia", "Nardus", "Festuca", "Carex", "Juncus", "Drosera", "Sphagnum")

# The values, the labels and the title of the chosen data
compute <- function() {
  if (state$data == "Histogram of a sample") {
    x <- state$sample
    h <- hist(x, breaks = seq(min(x), max(x), length.out = state$bins + 1), plot = FALSE)
    state$values <- as.numeric(h$counts)
    state$labels <- sprintf("%.1f", h$mids)
    sprintf("Histogram of %d values (%d bins)", length(x), state$bins)
  } else if (state$data == "Monthly rainfall") {
    season <- 60 + 35 * cos((0:11 - 6.5) / 12 * 2 * pi)
    state$values <- round(season * rgamma(12, 8, 8), 1)
    state$labels <- month.abb
    sprintf("Monthly rainfall (mm), total %.0f mm", sum(state$values))
  } else {
    state$values <- as.numeric(rpois(length(species), runif(length(species), 5, 80)))
    state$labels <- species
    sprintf("Species counts of a plot, %d individuals", sum(state$values))
  }
}

show <- function() {
  title <- compute()
  draw$setTitle(title)
  draw$setLabels(state$labels)
  draw$setValues(state$values)
}

select <- function(index) {
  draw$setSelected(as.integer(index))
  if (index >= 0 && index < length(state$values)) {
    ui(w$status)$setText(sprintf("%s: %s", state$labels[index + 1], format(state$values[index + 1])))
  } else {
    ui(w$status)$setText("Click on a bar (the arrow keys move the selection)")
  }
}

# ---------------------------------------------------------------- the events

bio7_java_listen(w$data, "Selection", function(e) {
  state$data <- e$text
  ui(w$bins)$setEnabled(state$data == "Histogram of a sample")
  show()
  select(-1)
})

bio7_java_listen(w$bins, "Selection", function(e) {
  state$bins <- as.integer(e$selection)
  show()
})

bio7_java_listen(w$new_data, "Selection", function(e) {
  state$sample <- rnorm(1000, runif(1, 6, 14), runif(1, 1.5, 3.5))
  show()
})

# A click on the canvas: the bar under the mouse (computed by the canvas)
bio7_java_listen(w$canvas, "MouseDown", function(e) {
  draw$setFocus()
  select(draw$getBarAt(as.integer(e$x)))
})

# The arrow keys move the selection
bio7_java_listen(w$canvas, "KeyDown", function(e) {
  current <- draw$getSelected()
  if (e$keyCode == SWT$ARROW_RIGHT) select(min(length(state$values) - 1, current + 1))
  if (e$keyCode == SWT$ARROW_LEFT) select(max(0, current - 1))
})

# 120 data sets in a row: a distribution which moves and widens (Java paints each frame)
bio7_java_listen(w$animate, "Selection", function(e) {
  ui(w$animate)$setEnabled(FALSE)
  state$data <- "Histogram of a sample"
  ui(w$data)$select(0L)
  base <- rnorm(1000)
  for (frame in 0:119) {
    a <- frame / 119
    state$sample <- 6 + 8 * a + (1.5 + 2 * sin(pi * a)) * base
    show()
    Sys.sleep(0.03)
  }
  ui(w$animate)$setEnabled(TRUE)
  ui(w$status)$setText("120 frames painted by the canvas")
})

show()
cat("The bar canvas is in the Custom perspective: click on the bars, change the data, press 'Animate'.\n")
