# A color segmentation with k-means in R: the pixels of an RGB image are
# clustered by their color (in the Lab-like space of R's convertColor), the
# clusters are shown as a label image and as masks in an ImageJ stack, their
# colors and areas are plotted.
#
#   rgb <- bio7_image()                       # an RGB image: array (height, width, 3)
#   bio7_show_image(labels, "Labels", range = "auto")
#   bio7_show_image(masks, "Masks")           # an array (slices, height, width): a stack
#   bio7_show_image(as_rgb(a), "RGB")         # a raw array (height, width, 3): an RGB image
#
# Open an RGB image (e.g., File > Open Samples > Leaf); without one the sample
# Leaf is loaded (internet) or a test image is created.

k <- 4                      # the number of clusters

# An RGB image for ImageJ: a raw array (height, width, 3) with the values 0 - 255
as_rgb <- function(a) array(as.raw(round(pmin(255, pmax(0, a)))), dim(a))

# A test image: three colored regions with noise
test_rgb <- function(w = 240, h = 200) {
  set.seed(7)
  xx <- matrix(rep(1:w, each = h), h); yy <- matrix(rep(1:h, w), h)
  r <- matrix(235, h, w); g <- matrix(230, h, w); b <- matrix(215, h, w)          # paper
  leaf <- ((xx - 110)^2 / 80^2 + (yy - 100)^2 / 55^2) < 1
  r[leaf] <- 90; g[leaf] <- 150; b[leaf] <- 60                                       # leaf
  spots <- leaf & (sin(xx / 9) * cos(yy / 7) > 0.6)
  r[spots] <- 190; g[spots] <- 180; b[spots] <- 70                                   # spots
  stem <- abs(yy - 100 - (xx - 190) * 0.2) < 3 & xx > 185 & xx < 235
  r[stem] <- 120; g[stem] <- 90; b[stem] <- 50                                       # stem
  noise <- function(m) { m[] <- pmin(255, pmax(0, m + rnorm(length(m), 0, 8))); m }
  array(c(noise(r), noise(g), noise(b)), c(h, w, 3))
}

if (as.integer(bio7_ij_macro('return "" + nImages;')) == 0 ||
    as.integer(bio7_ij_macro('return "" + bitDepth();')) != 24) {
  bio7_ij_macro('run("Leaf (36K)");')
  if (as.integer(bio7_ij_macro('return "" + bitDepth();')) != 24) bio7_show_image(as_rgb(test_rgb()), "Leaf (test)")
}
rgb <- bio7_image()
h <- dim(rgb)[1]; w <- dim(rgb)[2]
cat("RGB image:", h, "x", w, "\n")

# The pixels as rows of a matrix (R, G, B), converted to the perceptual Lab space
pixels <- matrix(as.numeric(rgb), ncol = 3) / 255
lab <- convertColor(pixels, from = "sRGB", to = "Lab")

# k-means on a sample of the pixels (fast), then each pixel to the nearest center
set.seed(1)
sample_rows <- sample(nrow(lab), min(20000, nrow(lab)))
km <- kmeans(lab[sample_rows, ], centers = k, nstart = 5, iter.max = 50)
distances <- sapply(seq_len(k), function(i) rowSums(sweep(lab, 2, km$centers[i, ])^2))
cluster <- max.col(-distances)

# The clusters ordered by their lightness (L), the label image 1..k
order_l <- order(km$centers[, 1])
cluster <- match(cluster, order_l)
labels <- matrix(cluster, h, w)
bio7_show_image(labels, "Clusters (R k-means)", range = c(0, k))

# A mask of each cluster as slice of a stack (255 inside)
masks <- array(0, c(k, h, w))
for (i in seq_len(k)) masks[i, , ] <- (labels == i) * 255
bio7_show_image(masks, "Cluster masks (stack)")

# The mean color and the area of each cluster
mean_rgb <- t(sapply(seq_len(k), function(i) colMeans(pixels[cluster == i, , drop = FALSE])))
colors <- rgb(mean_rgb[, 1], mean_rgb[, 2], mean_rgb[, 3])
area <- tabulate(cluster, k) / length(cluster) * 100
print(data.frame(cluster = seq_len(k), color = colors, area_percent = round(area, 1)))

# The image with the mean color of its cluster (a posterized image)
bio7_show_image(as_rgb(array(mean_rgb[cluster, ] * 255, c(h, w, 3))), "Cluster colors (RGB)")

op <- par(mfrow = c(1, 2))
barplot(area, col = colors, names.arg = seq_len(k), main = "Area of the clusters", ylab = "% of the image", xlab = "Cluster")
# The colors of a sample in the a*-b* plane (the color plane of Lab)
s <- sample(nrow(lab), 3000)
plot(lab[s, 2], lab[s, 3], col = colors[cluster[s]], pch = 16, cex = 0.5,
     xlab = "a* (green - red)", ylab = "b* (blue - yellow)", main = "Pixels in the color plane")
points(km$centers[order_l, 2], km$centers[order_l, 3], pch = 21, bg = colors, cex = 2.5, lwd = 2)
par(op)
