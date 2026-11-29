# Batch processing of image files with R and ImageJ: 15 test images of three
# treatments are written as TIFF files, then each file is opened, segmented and
# measured with ImageJ (the progress in the status bar and the Progress view,
# stop with its button), the results are collected in a data frame and compared
# with an analysis of variance and Tukey's test.
#
#   for (i in seq_along(files)) {
#     bio7_progress(i, length(files), basename(files[i]))
#     bio7_ij_macro(sprintf('open("%s");', files[i]))
#     ...
#   }
#   bio7_progress_end()
#
# Replace the folder with your own images (e.g., folder <- "/path/to/images").

folder <- file.path(tempdir(), "bio7_batch")
dir.create(folder, showWarnings = FALSE)

# The test images: the treatments differ in the number and the size of the cells
treatments <- list(control = c(n = 25, r = 6), dry = c(n = 15, r = 5), fertilized = c(n = 35, r = 7))
make_image <- function(n, r, w = 256, h = 256) {
  xx <- matrix(rep(1:w, each = h), h); yy <- matrix(rep(1:h, w), h)
  img <- matrix(20, h, w)
  for (k in seq_len(rpois(1, n))) {
    cx <- runif(1, 10, w - 10); cy <- runif(1, 10, h - 10); s <- r * runif(1, 0.7, 1.3)
    img <- img + 200 * exp(-((xx - cx)^2 + (yy - cy)^2) / (2 * s^2))
  }
  img[] <- pmin(255, pmax(0, img + rnorm(w * h, 0, 8)))
  img
}
set.seed(14)
for (t in names(treatments)) for (rep in 1:5) {
  file <- normalizePath(file.path(folder, sprintf("%s_%02d.tif", t, rep)), winslash = "/", mustWork = FALSE)
  bio7_show_image(make_image(treatments[[t]][["n"]], treatments[[t]][["r"]]), basename(file), range = c(0, 255))
  bio7_ij_macro(sprintf('run("8-bit"); saveAs("Tiff", "%s"); close();', file))
}
files <- list.files(folder, pattern = "\\.tif$", full.names = TRUE)
cat(length(files), "images in", folder, "\n")

# Each file: open, threshold (Otsu), particle analyzer, the measurements of the objects
bio7_ij_run("Set Measurements...", "area mean redirect=None decimal=3")
results <- list()
for (i in seq_along(files)) {
  f <- normalizePath(files[i], winslash = "/")
  bio7_progress(i, length(files), basename(f))
  bio7_ij_macro(sprintf('
    open("%s");
    setAutoThreshold("Otsu dark");
    run("Analyze Particles...", "size=10-Infinity display clear");
    close();', f))
  objects <- bio7_results_table()
  if (is.null(objects) || nrow(objects) == 0) objects <- data.frame(Area = numeric(), Mean = numeric())
  results[[i]] <- data.frame(file = basename(f), treatment = sub("_.*", "", basename(f)),
                             cells = nrow(objects), mean_area = mean(objects$Area), mean_value = mean(objects$Mean))
}
bio7_progress_end()
df <- do.call(rbind, results)
df$treatment <- factor(df$treatment, levels = names(treatments))
print(df)

# The comparison of the treatments: an analysis of variance and Tukey's test
fit <- aov(cells ~ treatment, data = df)
print(summary(fit))
print(TukeyHSD(fit))
write.csv(df, file.path(folder, "results.csv"), row.names = FALSE)
cat("Results written to", file.path(folder, "results.csv"), "\n")

op <- par(mfrow = c(1, 2))
cols <- c("#90a4ae", "#e65100", "#43a047")
boxplot(cells ~ treatment, data = df, col = cols, main = "Cells per image", ylab = "Cells", xlab = "")
stripchart(cells ~ treatment, data = df, vertical = TRUE, add = TRUE, pch = 16, method = "jitter")
boxplot(mean_area ~ treatment, data = df, col = cols, main = "Mean cell area", ylab = "Area (pixels)", xlab = "")
par(op)
