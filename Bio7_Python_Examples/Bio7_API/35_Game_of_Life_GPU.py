# The Game of Life on the GPU with PyTorch, shown live in SWTImageJ (the ImageJ of Bio7).
#
# The rules (J. H. Conway): a dead cell with 3 living neighbors is born, a living
# cell with 2 or 3 living neighbors survives, all other cells die or stay dead.
#
# On the GPU the living neighbors of ALL cells are counted at once with a
# convolution: a 3 x 3 kernel of ones (the center 0) slides over the grid.
# "circular" padding connects the borders (a torus world). The grid stays on the
# GPU; only the frames which are shown are copied to SWTImageJ. SWTImageJ draws
# large images with its viewport: only the visible region is converted for the
# screen, not all 16.8 million pixels of each frame.
#
#   Apple Silicon: the GPU with Metal ("mps"); NVIDIA: CUDA; else the CPU.
#
# Measured on an M1 Max (one step, the same result as numpy):
#   1024 x 1024: numpy 4.9 ms, GPU 0.5 ms (9x) | 4096 x 4096: 65 ms, 2.1 ms (31x)
#   8192 x 8192: 348 ms, 7.2 ms (48x)
#
# Stop the simulation with the stop button of its job (status bar or Progress view).
#
# Requires: torch (pip install torch), numpy

import time

import bio7
import numpy as np
from bio7 import java
import torch
import torch.nn.functional as F

SIZE = 4096               # the grid: SIZE x SIZE cells (16.8 million)
DENSITY = 0.3             # the part of the living cells at the start
STEPS = 3000              # the number of generations
STEPS_PER_FRAME = 1       # show every n-th generation (more: faster, the GPU runs alone)
TITLE = "Game of Life (GPU)"

# ---------------------------------------------------------------- the device

if torch.backends.mps.is_available():
    device, dtype = "mps", torch.float16          # Apple GPU (Metal); 0..8 fits into float16
elif torch.cuda.is_available():
    device, dtype = "cuda", torch.float16         # NVIDIA GPU
else:
    device, dtype = "cpu", torch.float32          # no GPU: the same code on the CPU
print("Device:", device, "| grid: %d x %d" % (SIZE, SIZE))

# The kernel which counts the 8 neighbors (the cell itself is 0)
kernel = torch.ones(1, 1, 3, 3, device=device, dtype=dtype)
kernel[0, 0, 1, 1] = 0


def step(grid):
    """One generation for all cells (grid: 0 dead, 1 alive)."""
    # conv2d needs the shape (batch, channel, height, width): grid[None, None]
    padded = F.pad(grid[None, None], (1, 1, 1, 1), mode="circular")   # torus: the borders wrap
    neighbors = F.conv2d(padded, kernel)[0, 0]
    born = neighbors == 3
    survives = (grid == 1) & (neighbors == 2)
    return (born | survives).to(dtype)


# ---------------------------------------------------------------- SWTImageJ

ImagePlus = java.ij.ImagePlus
ByteProcessor = java.ij.process.ByteProcessor
ImageCanvas = java.ij.gui.ImageCanvas


def frame_of(grid):
    """The grid from the GPU as 8-bit pixels for ImageJ (0 black, 255 white), row by row."""
    return grid.to(torch.uint8).mul_(255).cpu().numpy().ravel()


def show(grid):
    """The next frame in the same SWTImageJ window: a new processor with the pixels
    (numpy uint8 -> byte[]), then the window draws it."""
    imp.setProcessor(ByteProcessor(SIZE, SIZE, frame_of(grid)))
    imp.updateAndDraw()


# The viewport of SWTImageJ from 4 megapixels (a setting of the preferences: restored at the end)
viewport_before = ImageCanvas.getViewportMegapixels()
java.ui(ImageCanvas).setViewportMegapixels(4.0)


def sync():
    """Waits until the GPU has finished (the GPU works asynchronously: needed for timing)."""
    if device == "mps":
        torch.mps.synchronize()
    elif device == "cuda":
        torch.cuda.synchronize()


# ---------------------------------------------------------------- the simulation

# A random start on the GPU, shown in a new SWTImageJ window (created in the UI thread)
grid = (torch.rand(SIZE, SIZE, device=device) < DENSITY).to(dtype)
imp = ImagePlus(TITLE, ByteProcessor(SIZE, SIZE, frame_of(grid)))
java.ui(imp).show()

start = time.perf_counter()
compute = 0.0
try:
    for generation in range(1, STEPS + 1):
        t = time.perf_counter()
        grid = step(grid)
        if generation % STEPS_PER_FRAME == 0:
            sync()
            compute += time.perf_counter() - t
            show(grid)
            bio7.progress(generation, STEPS, "Game of Life on the GPU: generation %d" % generation)
    sync()
finally:
    # Also when the job is stopped: the viewport setting as before
    java.ui(ImageCanvas).setViewportMegapixels(float(viewport_before))
total = time.perf_counter() - start

alive = int(grid.sum(dtype=torch.int64).item())          # int64: float16 can't hold the sum
print("%d generations in %.1f s: %.1f generations/s (%.1f ms GPU per generation, the rest: showing the frames)"
      % (STEPS, total, STEPS / total, 1000 * compute / STEPS))
print("Living cells at the end: %d (%.1f %%)" % (alive, 100 * alive / SIZE ** 2))

# ---------------------------------------------------------------- the same step with numpy (CPU)


def step_numpy(g):
    n = sum(np.roll(np.roll(g, dy, 0), dx, 1) for dy in (-1, 0, 1) for dx in (-1, 0, 1) if dy or dx)
    return ((n == 3) | ((g == 1) & (n == 2))).astype(np.uint8)


cells = grid.to(torch.uint8).cpu().numpy()
t = time.perf_counter()
for _ in range(5):
    cells_next = step_numpy(cells)
cpu_ms = (time.perf_counter() - t) / 5 * 1000
sync()
t = time.perf_counter()
for _ in range(50):
    gpu_next = step(grid)
sync()
gpu_ms = (time.perf_counter() - t) / 50 * 1000
same = np.array_equal(step_numpy(cells), step(grid).to(torch.uint8).cpu().numpy())
print("One generation: numpy (CPU) %.1f ms, PyTorch (%s) %.2f ms: %.0fx faster | the same result: %s"
      % (cpu_ms, device, gpu_ms, cpu_ms / gpu_ms, same))
