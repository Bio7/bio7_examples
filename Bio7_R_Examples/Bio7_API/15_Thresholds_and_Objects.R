# Thresholds in R and the objects of ImageJ: the methods of Otsu, of the triangle
# and of the mean computed in R from the histogram, compared with the automatic
# thresholds of ImageJ; the objects of the mask are labeled by the particle
# analyzer of ImageJ (a count mask: each object has its number) and measured in R.
#
#   bio7_ij_macro('setAutoThreshold("Otsu dark"); getThreshold(lower, upper); return "" + lower;')
#   bio7_ij_run("Analyze Particles...", "size=10-Infinity show=[Count Masks] clear")
#   labels <- bio7_image()                 # the count mask: 0 background, 1..n the objects
#
# Without an open 8-bit image a test image with blobs is created.

test_blobs <- function(w = 256, h = 256, n = 45) {
  set.seed(21)
  xx <- matrix(rep(1:w, each = h), h); yy <- matrix(rep(1:h, w), h)
  img <- matrix(25, h, w)
  for (k in seq_len(n)) {
    cx <- runif(1, 8, w - 8); cy <- runif(1, 8, h - 8); r <- runif(1, 4, 10)
    img <- img + 190 * exp(-((xx - cx)^2 + (yy - cy)^2) / (2 * r^2))
  }
  img[] <- round(pmin(255, pmax(0, img + rnorm(w * h, 0, 10))))
  img
}

if (as.integer(bio7_ij_macro('return "" + nImages;')) == 0 ||
    as.integer(bio7_ij_macro('return "" + bitDepth();')) != 8) {
  bio7_show_image(test_blobs(), "Blobs (test)", range = c(0, 255))
  bio7_ij_run("8-bit")
}
img <- bio7_image()
title <- bio7_ij_macro('return getTitle();')

# The histogram of the 8-bit values 0..255
counts <- tabulate(as.integer(round(img)) + 1, 256)
levels <- 0:255

# Otsu: the threshold with the largest variance between the two classes
otsu <- function(counts) {
  p <- counts / sum(counts)
  w0 <- cumsum(p); mu <- cumsum(p * levels); mu_t <- mu[256]
  between <- (mu_t * w0 - mu)^2 / (w0 * (1 - w0))
  levels[which.max(replace(between, !is.finite(between), -1))]
}

# Triangle: the largest distance of the histogram to the line from its peak to its end
triangle <- function(counts) {
  peak <- which.max(counts); last <- max(which(counts > 0))
  i <- peak:last
  d <- abs((counts[last] - counts[peak]) * i - (last - peak) * counts[i] + last * counts[peak] - counts[last] * peak)
  levels[i[which.max(d)]]
}

thresholds <- c(Otsu = otsu(counts), Triangle = triangle(counts), Mean = round(mean(img)))

# The same methods of ImageJ (for bright objects on a dark background: "dark")
ij_threshold <- function(method) {
  as.numeric(bio7_ij_macro(paste0('selectImage("', title, '"); setAutoThreshold("', method,
                                  ' dark"); getThreshold(lower, upper); resetThreshold(); return "" + lower;')))
}
ij <- sapply(names(thresholds), ij_threshold)
print(data.frame(method = names(thresholds), R = thresholds, ImageJ = ij, row.names = NULL))

# The histogram with the thresholds
plot(levels, counts, type = "h", col = "grey40", log = "y", main = "Histogram and thresholds",
     xlab = "Value", ylab = "Pixels (log)")
abline(v = thresholds, col = c("#e53935", "#1e88e5", "#43a047"), lwd = 2)
legend("topright", paste(names(thresholds), thresholds), col = c("#e53935", "#1e88e5", "#43a047"), lwd = 2, bty = "n")

# The mask of the Otsu threshold, labeled by ImageJ (Count Masks)
mask <- (img > thresholds[["Otsu"]]) * 255
bio7_show_image(mask, "Mask (Otsu, R)", range = c(0, 255))
bio7_ij_run("8-bit")
bio7_ij_macro('setThreshold(128, 255); run("Convert to Mask");')
bio7_ij_run("Analyze Particles...", "size=5-Infinity show=[Count Masks] clear")
labels <- bio7_image()

# The measurements in R: the area, the centroid and the mean value of each object
inside <- labels > 0
id <- labels[inside]
objects <- data.frame(
  id = as.integer(names(table(id))),
  area = as.vector(table(id)),
  x = as.vector(tapply(col(labels)[inside], id, mean)),
  y = as.vector(tapply(row(labels)[inside], id, mean)),
  mean = as.vector(tapply(img[inside], id, mean)))
cat("Objects:", nrow(objects), "\n")
print(head(objects[order(-objects$area), ], 10))
op <- par(mfrow = c(1, 2))
hist(objects$area, breaks = 20, col = "steelblue", main = "Object areas", xlab = "Area (pixels)")
plot(objects$area, objects$mean, pch = 16, col = "#e65100", xlab = "Area", ylab = "Mean value", main = "Area and brightness")
par(op)
