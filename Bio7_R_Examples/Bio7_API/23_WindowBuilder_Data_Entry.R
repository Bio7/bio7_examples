# A window designed with the WindowBuilder for the entry of data, controlled by R:
# the Java class DataEntryShell (Bio7_Java_Examples/src/gui/windowbuilder/DataEntryShell.java)
# is a window with a form, buttons and a table; R compiles it with
# bio7_java_source, opens it and keeps the observations in a data frame. The
# buttons, the Enter key, the selection of a table row and the closing of the
# window call R; the summary is a table and a bar plot in R.
#
#   Shell <- bio7_java_source("DataEntryShell.java")
#   shell <- bio7_java_ui(Shell)$new()              # a window: created in the UI thread
#   bio7_java_listen(bio7_java_ui(shell)$getAdd(), "Selection", function(e) ...)
#   bio7_java_ui(shell)$open()
#
# Change the design with the WindowBuilder (right click on DataEntryShell.java >
# Open With > WindowBuilder Editor) and run the script again.
#
# Start R in Bio7 and run the script in the R editor or with source().

ui <- bio7_java_ui
# The project Bio7_Java_Examples where it is (also imported from another folder, e.g., a git repository)
java_examples <- J("org.eclipse.core.resources.ResourcesPlugin")$getWorkspace()$getRoot()$getProject("Bio7_Java_Examples")$getLocation()$toOSString()
DataEntryShell <- bio7_java_source(file.path(java_examples, "src", "gui", "windowbuilder", "DataEntryShell.java"))

shell <- ui(DataEntryShell)$new()
w <- list(species = ui(shell)$getSpecies(), habitat = ui(shell)$getHabitat(), count = ui(shell)$getCount(),
          notes = ui(shell)$getNotes(), add = ui(shell)$getAdd(), remove = ui(shell)$getRemove(),
          clear = ui(shell)$getClear(), summary = ui(shell)$getSummary(), table = ui(shell)$getTable(),
          status = ui(shell)$getStatus())

# The observations: a data frame in the global environment (the rows of the table in the same order)
observations <- data.frame(species = character(), habitat = character(), count = integer(), notes = character())

update_status <- function(text = NULL) {
  if (is.null(text)) {
    text <- sprintf("%d observations, %d individuals of %d species", nrow(observations),
                    sum(observations$count), length(unique(observations$species)))
  }
  ui(w$status)$setText(text)
}

add_row <- function(species, habitat, count, notes) {
  observations[nrow(observations) + 1, ] <<- list(species, habitat, as.integer(count), notes)
  ui(shell)$addRow(species, habitat, as.integer(count), notes)
}

# ---------------------------------------------------------------- the events

# The Add button and Enter in the species field
add <- function(e) {
  species <- trimws(ui(w$species)$getText())
  if (!nzchar(species)) return(update_status("Please enter a species"))
  add_row(species, ui(w$habitat)$getText(), ui(w$count)$getSelection(), ui(w$notes)$getText())
  ui(w$species)$setText("")
  ui(w$notes)$setText("")
  ui(w$species)$setFocus()
  update_status()
}
bio7_java_listen(w$add, "Selection", add)
bio7_java_listen(w$species, "DefaultSelection", add)

# A row of the table selected: its values in the form (e$index: the row from 0)
bio7_java_listen(w$table, "Selection", function(e) {
  i <- as.integer(e$index) + 1
  if (i >= 1 && i <= nrow(observations)) {
    ui(w$species)$setText(observations$species[i])
    ui(w$habitat)$setText(observations$habitat[i])
    ui(w$count)$setSelection(observations$count[i])
    ui(w$notes)$setText(observations$notes[i])
  }
})

bio7_java_listen(w$remove, "Selection", function(e) {
  i <- ui(w$table)$getSelectionIndex()
  if (i < 0) return(update_status("Please select a row"))
  removed <- observations$species[i + 1]
  observations <<- observations[-(i + 1), , drop = FALSE]
  ui(shell)$removeRow(as.integer(i))
  update_status(paste("Removed:", removed))
})

bio7_java_listen(w$clear, "Selection", function(e) {
  observations <<- observations[0, ]
  ui(w$table)$removeAll()
  update_status()
})

# The summary: a cross table, a bar plot of the individuals per habitat and the data as CSV file
bio7_java_listen(w$summary, "Selection", function(e) {
  if (nrow(observations) == 0) return(update_status("No observations"))
  print(xtabs(count ~ species + habitat, data = observations))
  per_habitat <- sort(tapply(observations$count, observations$habitat, sum), decreasing = TRUE)
  barplot(per_habitat, col = "#4a90a4", border = NA, main = "Individuals per habitat", ylab = "Individuals")
  file <- file.path(tempdir(), "observations.csv")
  write.csv(observations, file, row.names = FALSE)
  update_status(paste("Summary printed and plotted, saved:", file))
})

bio7_java_listen(shell, "Close", function(e) {
  cat("The window was closed with", nrow(observations), "observations (the data frame 'observations').\n")
})

# Some observations to start with
add_row("Calluna vulgaris", "Heath", 120, "flowering")
add_row("Corynephorus canescens", "Dune", 35, "")
add_row("Genista anglica", "Heath", 8, "rare")
add_row("Drosera rotundifolia", "Wetland", 14, "")
update_status()
ui(shell)$open()
cat("The window is open: add, select and remove observations, press 'Summary and plot'.\n")
