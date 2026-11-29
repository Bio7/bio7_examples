# The objects of an image clustered in R: the particle analyzer of ImageJ measures
# the shape and the brightness of the objects, R groups them with a principal
# component analysis, k-means and a hierarchical clustering, and the outlines of
# the objects are colored by their cluster in an overlay of the image (Java API).
#
#   df <- bio7_results_table()                              # the measurements as data frame
#   rois <- J("ij.plugin.frame.RoiManager")$getInstance()$getRoisAsArray()
#   overlay <- J("ij.gui.Overlay")$new(); overlay$add(roi); imp$setOverlay(overlay)
#
# Without an open 8-bit image a test image with round and elongated objects is
# created.

k <- 3
palette <- c("#e53935", "#1e88e5", "#43a047", "#fb8c00", "#8e24aa")

# A test image: round cells, elongated cells and small bright spots
test_cells <- function(w = 300, h = 260) {
  set.seed(4)
  xx <- matrix(rep(1:w, each = h), h); yy <- matrix(rep(1:h, w), h)
  img <- matrix(20, h, w)
  add <- function(cx, cy, a, b, angle, value) {
    dx <- xx - cx; dy <- yy - cy
    u <- dx * cos(angle) + dy * sin(angle); v <- -dx * sin(angle) + dy * cos(angle)
    img <<- img + value * ((u / a)^2 + (v / b)^2 < 1)
  }
  for (i in 1:14) add(runif(1, 20, w - 20), runif(1, 20, h - 20), 9, 9, 0, 120)               # round
  for (i in 1:12) add(runif(1, 25, w - 25), runif(1, 25, h - 25), 16, 5, runif(1, 0, pi), 140)  # elongated
  for (i in 1:16) add(runif(1, 10, w - 10), runif(1, 10, h - 10), 3, 3, 0, 220)               # small, bright
  img[] <- round(pmin(255, pmax(0, img + rnorm(w * h, 0, 6))))
  img
}

if (as.integer(bio7_ij_macro('return "" + nImages;')) == 0 ||
    as.integer(bio7_ij_macro('return "" + bitDepth();')) != 8) {
  bio7_show_image(test_cells(), "Cells (test)", range = c(0, 255))
  bio7_ij_run("8-bit")
}
title <- bio7_ij_macro('return getTitle();')

# The particle analyzer: the measurements of the objects (rows) and their outlines (ROI Manager)
bio7_ij_run("Set Measurements...", "area mean perimeter shape feret's redirect=None decimal=3")
bio7_ij_macro(paste0('
  selectImage("', title, '");
  run("Duplicate...", "title=mask");
  setAutoThreshold("Otsu dark");
  run("Convert to Mask");
  roiManager("reset");
  run("Analyze Particles...", "size=5-Infinity display clear add");
  close("mask");
  selectImage("', title, '");
'))
df <- bio7_results_table()
features <- intersect(c("Area", "Mean", "Perim.", "Circ.", "Feret", "AR", "Round", "Solidity"), names(df))
cat("Objects:", nrow(df), " features:", paste(features, collapse = ", "), "\n")

# The features scaled (mean 0, sd 1), a PCA, k-means and a hierarchical clustering
x <- scale(df[, features])
pca <- prcomp(x)
set.seed(2)
km <- kmeans(x, centers = k, nstart = 20)
hc <- hclust(dist(x), method = "ward.D2")
print(table(kmeans = km$cluster, hclust = cutree(hc, k)))
print(round(aggregate(df[, features], list(cluster = km$cluster), mean), 2))

# The outlines colored by the k-means cluster in an overlay of the image (Java API)
rois <- J("ij.plugin.frame.RoiManager")$getInstance()$getRoisAsArray()
Color <- J("java.awt.Color")
overlay <- J("ij.gui.Overlay")$new()
for (i in seq_along(rois)) {
  roi <- rois[[i]]
  roi$setStrokeColor(Color$decode(palette[km$cluster[i]]))
  roi$setStrokeWidth(2)
  overlay$add(roi)
}
imp <- J("ij.WindowManager")$getImage(title)
imp$setOverlay(overlay)
imp$updateAndDraw()
J("ij.plugin.frame.RoiManager")$getInstance()$reset()

# The clusters in the plane of the first two components and the dendrogram
op <- par(mfrow = c(1, 2))
plot(pca$x[, 1:2], pch = 21, bg = palette[km$cluster], cex = 1.4, main = "Objects (PCA, k-means)",
     xlab = sprintf("PC1 (%.0f %%)", 100 * summary(pca)$importance[2, 1]),
     ylab = sprintf("PC2 (%.0f %%)", 100 * summary(pca)$importance[2, 2]))
arrows(0, 0, pca$rotation[, 1] * 3, pca$rotation[, 2] * 3, length = 0.08, col = "grey40")
text(pca$rotation[, 1] * 3.4, pca$rotation[, 2] * 3.4, features, cex = 0.7, col = "grey20")
plot(hc, labels = FALSE, main = "Hierarchical clustering (Ward)", xlab = "", sub = "")
rect.hclust(hc, k = k, border = palette[seq_len(k)])
par(op)
