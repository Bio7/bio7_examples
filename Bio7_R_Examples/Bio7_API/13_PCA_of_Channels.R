# A principal component analysis of the channels of an image in R: the R, G and B
# values of each pixel are the variables of prcomp; the principal components are
# shown as an ImageJ stack (PC1 is often the brightness, PC2 and PC3 the color
# contrasts), the loadings and the explained variance are plotted. A decorrelation
# stretch enhances the colors.
#
#   rgb <- bio7_image()                    # an RGB image: array (height, width, 3)
#   bio7_show_image(pcs, "PCs")            # an array (slices, height, width): a stack
#   bio7_show_image(as_rgb(a), "RGB")      # a raw array (height, width, 3): an RGB image
#
# Open an RGB image (e.g., File > Open Samples > Clown or Leaf); without one the
# sample Clown is loaded (internet) or a test image is created.

# An RGB image for ImageJ: a raw array (height, width, 3) with the values 0 - 255
as_rgb <- function(a) array(as.raw(round(pmin(255, pmax(0, a)))), dim(a))

test_rgb <- function(w = 256, h = 200) {
  set.seed(11)
  xx <- matrix(rep(1:w, each = h), h); yy <- matrix(rep(1:h, w), h)
  light <- 120 + 80 * sin(xx / 40) * cos(yy / 30)                  # the brightness
  hue <- (xx + yy) / (w + h)                                         # a color gradient
  r <- light + 60 * hue; g <- light + 30 * sin(yy / 15); b <- light - 60 * hue
  noise <- function(m) { m[] <- pmin(255, pmax(0, m + rnorm(length(m), 0, 6))); m }
  array(c(noise(r), noise(g), noise(b)), c(h, w, 3))
}

if (as.integer(bio7_ij_macro('return "" + nImages;')) == 0 ||
    as.integer(bio7_ij_macro('return "" + bitDepth();')) != 24) {
  bio7_ij_macro('run("Clown (14K)");')
  if (as.integer(bio7_ij_macro('return "" + bitDepth();')) != 24) bio7_show_image(as_rgb(test_rgb()), "Colors (test)")
}
rgb <- bio7_image()
h <- dim(rgb)[1]; w <- dim(rgb)[2]

# The pixels as rows: the variables R, G, B
x <- matrix(as.numeric(rgb), ncol = 3, dimnames = list(NULL, c("R", "G", "B")))
cat("Correlation of the channels:\n"); print(round(cor(x), 3))

pca <- prcomp(x, center = TRUE, scale. = FALSE)
print(summary(pca))
cat("Loadings:\n"); print(round(pca$rotation, 3))

# The principal components as a stack (one slice per component)
pcs <- array(0, c(3, h, w))
for (i in 1:3) pcs[i, , ] <- matrix(pca$x[, i], h, w)
bio7_show_image(pcs, "Principal components (stack)", range = "auto")

# A decorrelation stretch: the components scaled to the same variance and back to RGB
scaled <- sweep(pca$x, 2, pca$sdev, "/") * mean(pca$sdev)
stretched <- scaled %*% t(pca$rotation)
stretched <- sweep(stretched, 2, pca$center, "+")
bio7_show_image(as_rgb(array(stretched, c(h, w, 3))), "Decorrelation stretch (RGB)")

# The explained variance and the loadings
op <- par(mfrow = c(1, 2))
variance <- pca$sdev^2 / sum(pca$sdev^2) * 100
barplot(variance, names.arg = paste0("PC", 1:3), col = "steelblue", ylab = "% of the variance", main = "Explained variance")
barplot(t(pca$rotation), beside = TRUE, col = c("#e53935", "#43a047", "#1e88e5"), legend.text = c("R", "G", "B"),
        args.legend = list(x = "bottomleft", bty = "n"), main = "Loadings", names.arg = paste0("PC", 1:3))
abline(h = 0)
par(op)
