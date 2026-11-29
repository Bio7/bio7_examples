# Touching objects separated: a binary image of overlapping cells made in R, its
# distance map computed in R (two passes of a chamfer distance) and by ImageJ
# (Distance Map), the cells separated by the watershed of ImageJ and counted
# before and after.
#
#   bio7_show_image(mask * 255, "Mask")             # a binary image (0 and 255)
#   bio7_ij_run("Distance Map"); edm <- bio7_image()
#   bio7_ij_run("Watershed")                         # cuts touching objects
#   n <- as.integer(bio7_ij_macro('run("Analyze Particles...", "size=20-Infinity clear"); return "" + nResults;'))
#
# The ImageJ commands run on binary images (black background).

# Overlapping discs: clusters of 2 to 4 cells
set.seed(12)
w <- 300; h <- 240
xx <- matrix(rep(1:w, each = h), h); yy <- matrix(rep(1:h, w), h)
mask <- matrix(FALSE, h, w)
cells <- 0
for (cluster in 1:12) {
  cx <- runif(1, 30, w - 30); cy <- runif(1, 30, h - 30)
  for (i in seq_len(sample(1:4, 1))) {
    r <- runif(1, 9, 14)
    mask <- mask | ((xx - cx - runif(1, -14, 14))^2 + (yy - cy - runif(1, -14, 14))^2 < r^2)
    cells <- cells + 1
  }
}
cat("Discs drawn:", cells, "\n")

# The distance map in R: the chamfer distance (3-4, divided by 3) in a forward and a backward pass
chamfer <- function(mask) {
  big <- 1e6
  d <- ifelse(mask, big, 0)
  h <- nrow(d); w <- ncol(d)
  d <- rbind(0, cbind(0, d, 0), 0)                  # a border of background
  for (i in 2:(h + 1)) for (j in 2:(w + 1)) if (d[i, j] > 0)
    d[i, j] <- min(d[i, j], d[i - 1, j] + 3, d[i, j - 1] + 3, d[i - 1, j - 1] + 4, d[i - 1, j + 1] + 4)
  for (i in (h + 1):2) for (j in (w + 1):2) if (d[i, j] > 0)
    d[i, j] <- min(d[i, j], d[i + 1, j] + 3, d[i, j + 1] + 3, d[i + 1, j + 1] + 4, d[i + 1, j - 1] + 4)
  d[2:(h + 1), 2:(w + 1)] / 3
}
edm_r <- chamfer(mask)
bio7_show_image(edm_r, "Distance map (R, chamfer)", range = "auto")

# The mask in ImageJ as binary image
bio7_ij_macro('setOption("BlackBackground", true);')
binary <- function(title) {
  bio7_show_image(mask * 255, title, range = c(0, 255))
  bio7_ij_macro('run("8-bit"); setThreshold(128, 255); run("Convert to Mask");')
}
count <- function() as.integer(bio7_ij_macro('run("Analyze Particles...", "size=20-Infinity clear"); return "" + nResults;'))

# The distance map of ImageJ (Euclidean)
binary("Mask for the distance map")
bio7_ij_run("Distance Map")
edm_ij <- bio7_image()
cat(sprintf("Correlation of the distance maps R / ImageJ: %.3f\n", cor(as.vector(edm_r), as.vector(edm_ij))))

# The objects before and after the watershed
binary("Mask (touching cells)")
before <- count()
binary("Watershed")
bio7_ij_run("Watershed")
after <- count()
separated <- bio7_image() > 0
cat("Objects before the watershed:", before, " after:", after, " (discs drawn:", cells, ")\n")

# The cut lines: pixels of the mask which the watershed removed
bio7_show_image((mask & !separated) * 255, "Watershed lines", range = c(0, 255))

op <- par(mfrow = c(1, 2))
hist(edm_r[mask], breaks = 30, col = "steelblue", main = "Distances inside the cells (R)", xlab = "Distance to the background (pixels)")
barplot(c(Drawn = cells, Before = before, After = after), col = c("grey", "#fb8c00", "#43a047"), main = "Objects", ylab = "Count")
par(op)
