# Fourier filtering in R: the 2D Fourier transform of an image (fft of a matrix),
# the power spectrum, a low-pass, a high-pass and a band-pass filter (Gaussian
# masks in the frequency domain), a notch filter which removes a periodic
# pattern, and the radial power spectrum.
#
#   spectrum <- fft(img)                  # the 2D transform of a matrix
#   back <- Re(fft(spectrum, inverse = TRUE)) / length(img)
#
# (not F <- fft(...): F is FALSE in R, Bio7 runs the scripts with source(echo = F))
#
# Without an open 8-bit or 16-bit image a test image (blobs with a periodic
# stripe pattern) is created.

test_image <- function(w = 256, h = 256) {
  set.seed(5)
  xx <- matrix(rep(1:w, each = h), h); yy <- matrix(rep(1:h, w), h)
  img <- matrix(40, h, w)
  for (k in 1:30) {
    cx <- runif(1, 10, w - 10); cy <- runif(1, 10, h - 10); r <- runif(1, 4, 10)
    img <- img + 150 * exp(-((xx - cx)^2 + (yy - cy)^2) / (2 * r^2))
  }
  img + 30 * sin(2 * pi * (xx + 0.5 * yy) / 8) + rnorm(w * h, 0, 8)   # stripes and noise
}

n <- as.integer(bio7_ij_macro('return "" + nImages;'))
if (n == 0 || as.integer(bio7_ij_macro('return "" + bitDepth();')) == 24) {
  bio7_show_image(test_image(), "Fourier test image", range = "auto")
}
img <- bio7_image()
h <- nrow(img); w <- ncol(img)

# The frequencies of the rows and columns (0 at the corner, as fft returns them)
freq <- function(n) ifelse(seq_len(n) - 1 < n / 2, seq_len(n) - 1, seq_len(n) - 1 - n) / n
fy <- matrix(freq(h), h, w); fx <- matrix(freq(w), h, w, byrow = TRUE)
radius <- sqrt(fx^2 + fy^2)                  # cycles per pixel, 0 to about 0.7

# The centered power spectrum (log scale): the zero frequency in the middle
center <- function(m) m[c((h %/% 2 + 1):h, 1:(h %/% 2)), c((w %/% 2 + 1):w, 1:(w %/% 2))]
spectrum <- fft(img - mean(img))
power <- Mod(spectrum)^2
bio7_show_image(center(log1p(power)), "Power spectrum (log, centered)", range = "auto")

# A filter: the transform multiplied with a mask, transformed back
apply_filter <- function(mask) Re(fft(spectrum * mask, inverse = TRUE)) / length(img) + mean(img)
low <- exp(-radius^2 / (2 * 0.04^2))
high <- 1 - exp(-radius^2 / (2 * 0.02^2))
band <- exp(-(radius - 0.1)^2 / (2 * 0.03^2))
bio7_show_image(apply_filter(low), "Low-pass (R)", range = "auto")
bio7_show_image(apply_filter(high), "High-pass (R)", range = "auto")
bio7_show_image(apply_filter(band), "Band-pass (R)", range = "auto")

# A notch filter: the strongest peaks away from the center (a periodic pattern) are removed
peaks <- power * (radius > 0.05)
threshold <- quantile(peaks, 0.9995)
notch <- matrix(1, h, w)
for (p in which(peaks >= threshold)) {
  notch <- notch * (1 - exp(-((fx - fx[p])^2 + (fy - fy[p])^2) / (2 * 0.01^2)))
}
cat("Removed peaks:", sum(peaks >= threshold), "\n")
bio7_show_image(center(notch), "Notch mask (centered)", range = c(0, 1))
bio7_show_image(apply_filter(notch), "Without the periodic pattern (R)", range = "auto")

# The radial power spectrum: the mean power in rings of the frequency (log-log)
rings <- cut(radius, breaks = seq(0, 0.5, by = 0.01))
radial <- tapply(power, rings, mean)
f <- seq(0.005, 0.495, by = 0.01)
plot(f, radial, log = "xy", type = "b", pch = 16, col = "steelblue",
     xlab = "Frequency (cycles per pixel)", ylab = "Mean power", main = "Radial power spectrum")
ok <- is.finite(log(radial)) & f > 0.02
fit <- lm(log(radial[ok]) ~ log(f[ok]))
abline(fit, col = "red", lty = 2)
legend("bottomleft", sprintf("slope %.2f", coef(fit)[2]), bty = "n", text.col = "red")
