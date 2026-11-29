# Filters and edges in R: a Gaussian blur, the Sobel gradient (magnitude and
# direction) and the Laplacian of Gaussian computed with matrix operations, shown
# in ImageJ and compared with the filters of ImageJ (Gaussian Blur, Find Edges).
#
#   img <- bio7_image()                       # the current image as matrix (height x width)
#   bio7_show_image(m, "Title", range = "auto")
#   bio7_ij_run("Gaussian Blur...", "sigma=2")   # an ImageJ command on the current image
#
# The convolution is a sum of shifted matrices (fast in R, no loops over the
# pixels). Without an open 8-bit or 16-bit image a test image is created.

# The value at (row + dy, column + dx) for all pixels (the border is repeated)
shift <- function(m, dy, dx) {
  h <- nrow(m); w <- ncol(m)
  m[pmin(pmax(seq_len(h) + dy, 1), h), pmin(pmax(seq_len(w) + dx, 1), w), drop = FALSE]
}

# The convolution with a kernel (odd numbers of rows and columns)
convolve2 <- function(m, k) {
  ry <- (nrow(k) - 1) / 2; rx <- (ncol(k) - 1) / 2
  out <- m * 0
  for (i in -ry:ry) for (j in -rx:rx) out <- out + k[i + ry + 1, j + rx + 1] * shift(m, i, j)
  out
}

# The Gaussian blur: two 1D kernels (rows, then columns)
gaussian <- function(m, sigma) {
  r <- ceiling(3 * sigma)
  g <- exp(-(-r:r)^2 / (2 * sigma^2)); g <- g / sum(g)
  convolve2(convolve2(m, matrix(g, nrow = 1)), matrix(g, ncol = 1))
}

# A test image: blobs and a square with noise
test_image <- function(w = 256, h = 256) {
  set.seed(3)
  xx <- matrix(rep(1:w, each = h), h); yy <- matrix(rep(1:h, w), h)
  img <- matrix(30, h, w)
  for (k in 1:25) {
    cx <- runif(1, 15, w - 15); cy <- runif(1, 15, h - 15); r <- runif(1, 5, 12)
    img <- img + 180 * exp(-((xx - cx)^2 + (yy - cy)^2) / (2 * r^2))
  }
  img[60:120, 150:210] <- img[60:120, 150:210] + 80
  img[] <- pmin(255, pmax(0, img + rnorm(w * h, 0, 10)))
  img
}

n <- as.integer(bio7_ij_macro('return "" + nImages;'))
bits <- if (n > 0) as.integer(bio7_ij_macro('return "" + bitDepth();')) else 0
if (n == 0 || bits == 24) {
  bio7_show_image(test_image(), "Edges test image")
}
img <- bio7_image()
cat("Image:", nrow(img), "x", ncol(img), "\n")

# The filters of R
blur <- gaussian(img, 2)
sobel_x <- matrix(c(-1, 0, 1, -2, 0, 2, -1, 0, 1), 3, byrow = TRUE)
gx <- convolve2(blur, sobel_x)
gy <- convolve2(blur, t(sobel_x))
magnitude <- sqrt(gx^2 + gy^2)
direction <- atan2(gy, gx) * 180 / pi          # degrees, -180 to 180
laplace <- matrix(c(0, 1, 0, 1, -4, 1, 0, 1, 0), 3, byrow = TRUE)
log_img <- convolve2(gaussian(img, 3), laplace) # Laplacian of Gaussian (blobs: negative centers)

bio7_show_image(blur, "Gaussian blur sigma 2 (R)")
bio7_show_image(magnitude, "Sobel magnitude (R)", range = "auto")
bio7_show_image(direction, "Gradient direction (R)", range = c(-180, 180))
bio7_show_image(log_img, "Laplacian of Gaussian (R)", range = "auto")

# The same with ImageJ: a copy of the image, blurred and Find Edges (Sobel)
bio7_show_image(img, "Copy for ImageJ")
bio7_ij_run("32-bit")
bio7_ij_run("Gaussian Blur...", "sigma=2")
ij_blur <- bio7_image()
bio7_ij_run("Find Edges")
ij_edges <- bio7_image()
inner <- function(m) m[5:(nrow(m) - 4), 5:(ncol(m) - 4)]   # without the borders
cat(sprintf("Correlation R / ImageJ: blur %.4f, edges %.4f\n",
            cor(as.vector(inner(blur)), as.vector(inner(ij_blur))),
            cor(as.vector(inner(magnitude)), as.vector(inner(ij_edges)))))

# The strong edges: a threshold of the magnitude (the 90 % quantile)
edges <- magnitude > quantile(magnitude, 0.9)
bio7_show_image(edges * 255, "Strong edges (R)")

# The distribution of the gradient directions of the strong edges (a rose of 36 sectors)
op <- par(mfrow = c(1, 2))
hist(magnitude, breaks = 60, col = "grey", main = "Gradient magnitude", xlab = "Magnitude")
abline(v = quantile(magnitude, 0.9), col = "red", lwd = 2)
counts <- table(cut(direction[edges], breaks = seq(-180, 180, by = 10)))
barplot(counts, col = "steelblue", border = NA, las = 2, cex.names = 0.6,
        main = "Directions of the strong edges", ylab = "Pixels")
par(op)
