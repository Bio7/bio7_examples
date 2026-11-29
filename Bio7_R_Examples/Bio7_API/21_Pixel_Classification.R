# A pixel classification in R: features of each pixel (the value, Gaussian blurs,
# the difference of Gaussians, the gradient and the local variance) and a logistic
# regression (glm) trained with labeled pixels predict the probability of each
# pixel to belong to the objects. The result is compared with a simple threshold.
#
#   bio7_show_image(probability, "Probability", range = c(0, 1))
#
# The test image has a known truth (the objects) under an uneven illumination and
# noise: a global threshold fails where the background is bright, the classifier
# uses the local features. For an own image, label pixels as objects and as
# background (e.g., from two selections with bio7_roi()) instead of the truth.

set.seed(17)
w <- 256; h <- 256
xx <- matrix(rep(1:w, each = h), h); yy <- matrix(rep(1:h, w), h)

# The truth: blobs; the image: blobs, a gradient of the illumination and noise
truth <- matrix(FALSE, h, w)
for (k in 1:40) {
  cx <- runif(1, 10, w - 10); cy <- runif(1, 10, h - 10); r <- runif(1, 5, 10)
  truth <- truth | ((xx - cx)^2 + (yy - cy)^2 < r^2)
}
illumination <- 40 + 120 * xx / w
img <- illumination + 70 * truth
img[] <- img + rnorm(w * h, 0, 18)
bio7_show_image(img, "Uneven illumination (test)", range = "auto")

# The filters (the convolution as a sum of shifted matrices, see 11_Filters_and_Edges.R)
shift <- function(m, dy, dx) m[pmin(pmax(seq_len(nrow(m)) + dy, 1), nrow(m)), pmin(pmax(seq_len(ncol(m)) + dx, 1), ncol(m)), drop = FALSE]
convolve2 <- function(m, k) {
  ry <- (nrow(k) - 1) / 2; rx <- (ncol(k) - 1) / 2
  out <- m * 0
  for (i in -ry:ry) for (j in -rx:rx) out <- out + k[i + ry + 1, j + rx + 1] * shift(m, i, j)
  out
}
gaussian <- function(m, sigma) {
  r <- ceiling(3 * sigma); g <- exp(-(-r:r)^2 / (2 * sigma^2)); g <- g / sum(g)
  convolve2(convolve2(m, matrix(g, nrow = 1)), matrix(g, ncol = 1))
}

# The features of each pixel (columns of a data frame)
g1 <- gaussian(img, 1); g2 <- gaussian(img, 2); g4 <- gaussian(img, 4); g16 <- gaussian(img, 16)
gx <- convolve2(g2, matrix(c(-1, 0, 1), nrow = 1)); gy <- convolve2(g2, matrix(c(-1, 0, 1), ncol = 1))
features <- data.frame(
  value = as.vector(img), g1 = as.vector(g1), g2 = as.vector(g2), g4 = as.vector(g4),
  dog = as.vector(g2 - g16),                       # the difference to the local background
  gradient = as.vector(sqrt(gx^2 + gy^2)),
  variance = as.vector(gaussian(img^2, 2) - g2^2))
bio7_show_image(g2 - g16, "Feature: difference of Gaussians", range = "auto")

# Training: 3000 labeled pixels (here from the truth), the logistic regression
train <- sample(nrow(features), 3000)
data <- cbind(features[train, ], object = as.vector(truth)[train])
# (well separated classes give probabilities of 0 or 1: the warning of glm is suppressed)
model <- suppressWarnings(glm(object ~ ., data = data, family = binomial))
print(round(summary(model)$coefficients, 4))

# The prediction for all pixels: the probability and the classes
probability <- matrix(predict(model, newdata = features, type = "response"), h, w)
bio7_show_image(probability, "Probability of the objects (glm)", range = c(0, 1))
classified <- probability > 0.5
bio7_show_image(classified * 255, "Classified (glm)", range = c(0, 255))

# The comparison with a global threshold (the mean of the two class means of the training data)
threshold <- mean(tapply(data$value, data$object, mean))
global <- img > threshold
bio7_show_image(global * 255, "Global threshold", range = c(0, 255))
accuracy <- function(pred) mean(pred == truth)
cat(sprintf("Accuracy: classifier %.3f, global threshold %.3f\n", accuracy(classified), accuracy(global)))
print(table(truth = as.vector(truth), classifier = as.vector(classified)))

# The errors along the illumination: the global threshold fails on the bright side
columns <- cut(col(img), 8)
op <- par(mfrow = c(1, 2))
barplot(rbind(tapply(classified != truth, columns, mean), tapply(global != truth, columns, mean)) * 100,
        beside = TRUE, col = c("#43a047", "#e53935"), names.arg = 1:8, xlab = "Part of the image (left to right)",
        ylab = "% wrong pixels", main = "Errors", legend.text = c("Classifier", "Threshold"), args.legend = list(bty = "n"))
importance <- abs(coef(model)[-1]) * apply(features, 2, sd)
barplot(sort(importance), horiz = TRUE, las = 1, col = "steelblue", main = "Influence of the features", xlab = "|coefficient| x sd")
par(op)
