# Texture features in R: the gray level co-occurrence matrix (GLCM) of tiles of an
# image and the features of Haralick (contrast, homogeneity, energy, entropy,
# correlation) as maps; the tiles are segmented by their texture with k-means.
#
#   img <- bio7_image()                        # the image as matrix (height x width)
#   bio7_show_image(maps, "Maps", range = "auto")   # an array (slices, height, width): a stack
#
# The GLCM counts how often the gray levels i and j are neighbors (right and below,
# both directions). Without an open 8-bit or 16-bit image a test image with four
# textures is created.

tile <- 16                  # the size of the tiles (pixels)
gray_levels <- 16           # the image is reduced to 16 gray levels
k <- 4                      # the number of texture classes

# A test image: four textures (smooth, fine noise, stripes, a checker board) in the quadrants
test_textures <- function(n = 256) {
  set.seed(9)
  xx <- matrix(rep(1:n, each = n), n); yy <- matrix(rep(1:n, n), n)
  smooth <- 120 + 60 * sin(xx / 25) * cos(yy / 20)
  fine <- matrix(runif(n * n, 40, 210), n)
  stripes <- 125 + 90 * sin(2 * pi * (xx + yy) / 10)
  checker <- 60 + 130 * ((xx %/% 6 + yy %/% 6) %% 2)
  img <- smooth
  h <- n / 2
  img[1:h, (h + 1):n] <- fine[1:h, (h + 1):n]
  img[(h + 1):n, 1:h] <- stripes[(h + 1):n, 1:h]
  img[(h + 1):n, (h + 1):n] <- checker[(h + 1):n, (h + 1):n]
  img[] <- pmin(255, pmax(0, img + rnorm(n * n, 0, 8)))
  img
}

if (as.integer(bio7_ij_macro('return "" + nImages;')) == 0 ||
    as.integer(bio7_ij_macro('return "" + bitDepth();')) == 24) {
  bio7_show_image(test_textures(), "Textures (test)", range = c(0, 255))
}
img <- bio7_image()

# The gray levels 1..16 (the range of the image divided into equal parts)
q <- matrix(pmin(gray_levels, floor((img - min(img)) / (diff(range(img)) + 1e-9) * gray_levels) + 1), nrow(img))

# The GLCM of a tile (symmetric, normalized) and its features
glcm_features <- function(m) {
  pairs <- c((m[, -ncol(m)] - 1) * gray_levels + m[, -1],         # right neighbors
             (m[-nrow(m), ] - 1) * gray_levels + m[-1, ])          # neighbors below
  p <- matrix(tabulate(pairs, gray_levels^2), gray_levels, byrow = TRUE)
  p <- p + t(p); p <- p / sum(p)
  i <- row(p); j <- col(p)
  mu_i <- sum(i * p); mu_j <- sum(j * p)
  s_i <- sqrt(sum((i - mu_i)^2 * p)); s_j <- sqrt(sum((j - mu_j)^2 * p))
  c(contrast = sum((i - j)^2 * p),
    homogeneity = sum(p / (1 + abs(i - j))),
    energy = sum(p^2),
    entropy = -sum(p[p > 0] * log2(p[p > 0])),
    correlation = if (s_i * s_j > 0) sum((i - mu_i) * (j - mu_j) * p) / (s_i * s_j) else 1)
}

ty <- nrow(q) %/% tile; tx <- ncol(q) %/% tile
features <- array(0, c(ty, tx, 5))
for (a in seq_len(ty)) for (b in seq_len(tx)) {
  features[a, b, ] <- glcm_features(q[(a - 1) * tile + 1:tile, (b - 1) * tile + 1:tile])
}
names_f <- names(glcm_features(q[1:tile, 1:tile]))

# The feature maps as stack (each tile enlarged to its pixels)
enlarge <- function(m) kronecker(m, matrix(1, tile, tile))
maps <- array(0, c(5, ty * tile, tx * tile))
for (f in 1:5) maps[f, , ] <- enlarge(features[, , f])
bio7_show_image(maps, "GLCM features: contrast, homogeneity, energy, entropy, correlation", range = "auto")

# The texture classes: k-means of the scaled features of the tiles
x <- scale(matrix(features, ncol = 5, dimnames = list(NULL, names_f)))
x[!is.finite(x)] <- 0
set.seed(3)
km <- kmeans(x, centers = k, nstart = 20)
classes <- matrix(km$cluster, ty, tx)
bio7_show_image(enlarge(classes), "Texture classes (k-means)", range = c(0, k))
print(round(aggregate(as.data.frame(matrix(features, ncol = 5, dimnames = list(NULL, names_f))),
                      list(class = km$cluster), mean), 3))

# The tiles in the feature space
pairs(x, col = c("#e53935", "#1e88e5", "#43a047", "#fb8c00")[km$cluster], pch = 16, cex = 0.7,
      main = "Texture features of the tiles (scaled)")
