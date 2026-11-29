# Stacks in R: a time series of images made in R (two moving cells which fade)
# shown as ImageJ stack; the projections (maximum, mean, standard deviation, time
# of the maximum), the profile of a pixel over the slices, a line profile of
# ImageJ (getProfile) and a kymograph along the line.
#
#   stack <- bio7_image()                    # a stack: array (slices, height, width)
#   bio7_show_image(stack, "Stack")          # an array (slices, height, width) as stack
#   p <- bio7_ij_macro('makeLine(...); return String.join(getProfile());')
#
# A stack of the current image is used if it has more than one slice.

# A test stack: two cells move on curves and fade, a static blob, noise
test_stack <- function(n = 40, w = 200, h = 160) {
  set.seed(8)
  xx <- matrix(rep(1:w, each = h), h); yy <- matrix(rep(1:h, w), h)
  stack <- array(0, c(n, h, w))
  for (t in seq_len(n)) {
    a <- t / n
    c1 <- c(20 + 160 * a, 80 + 40 * sin(2 * pi * a))
    c2 <- c(180 - 120 * a, 30 + 100 * a)
    img <- 20 + 200 * (1 - 0.5 * a) * exp(-((xx - c1[1])^2 + (yy - c1[2])^2) / 50) +
      150 * exp(-((xx - c2[1])^2 + (yy - c2[2])^2) / 80) +
      100 * exp(-((xx - 100)^2 + (yy - 130)^2) / 30)
    stack[t, , ] <- img + rnorm(w * h, 0, 8)
  }
  stack
}

slices <- if (as.integer(bio7_ij_macro('return "" + nImages;')) > 0) as.integer(bio7_ij_macro('return "" + nSlices;')) else 0
if (slices < 2) {
  bio7_show_image(test_stack(), "Moving cells (test stack)", range = "auto")
}
stack <- bio7_image()
n <- dim(stack)[1]; h <- dim(stack)[2]; w <- dim(stack)[3]
cat("Stack:", n, "slices of", h, "x", w, "\n")

# The projections over the slices (apply over the pixel dimensions 2 and 3)
max_p <- apply(stack, c(2, 3), max)
mean_p <- apply(stack, c(2, 3), mean)
sd_p <- apply(stack, c(2, 3), sd)
time_p <- apply(stack, c(2, 3), which.max)       # the slice of the maximum: where moved what when
bio7_show_image(max_p, "Maximum projection (R)", range = "auto")
bio7_show_image(mean_p, "Mean projection (R)", range = "auto")
bio7_show_image(sd_p, "Standard deviation projection (R)", range = "auto")
bio7_show_image(time_p * (max_p > quantile(max_p, 0.8)), "Time of the maximum (R)", range = c(0, n))

# The profile of the brightest pixel of the maximum projection over the slices
brightest <- arrayInd(which.max(sd_p), dim(sd_p))
z_profile <- stack[, brightest[1], brightest[2]]

# A line profile of ImageJ on the maximum projection: makeLine and getProfile
bio7_ij_macro(sprintf('selectImage("Maximum projection (R)"); makeLine(%d, %d, %d, %d);', 10, round(h / 2), w - 10, round(h / 2)))
line <- as.numeric(strsplit(bio7_ij_macro('p = getProfile(); s = ""; for (i = 0; i < p.length; i++) s = s + p[i] + " "; return s;'), " ")[[1]])

# A kymograph: the values along the same line in all slices (time down, position across)
row_line <- round(h / 2)
kymograph <- stack[, row_line, 10:(w - 10)]
bio7_show_image(kymograph, "Kymograph (R)", range = "auto")

op <- par(mfrow = c(1, 2))
plot(z_profile, type = "b", pch = 16, col = "steelblue", xlab = "Slice", ylab = "Value",
     main = sprintf("Pixel (%d, %d) over the slices", brightest[2], brightest[1]))
if (length(line) > 1) {
  plot(line, type = "l", col = "#e65100", lwd = 2, xlab = "Position on the line", ylab = "Value",
       main = "Line profile (ImageJ)")
} else {
  plot(max_p[row_line, ], type = "l", col = "#e65100", lwd = 2, xlab = "Column", ylab = "Value", main = "Line profile (R)")
}
par(op)
