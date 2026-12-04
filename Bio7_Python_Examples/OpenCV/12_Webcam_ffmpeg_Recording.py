# Records the camera (webcam) with ffmpeg: ffmpeg reads the camera and writes
# the video file itself, no frame passes through Python. The fastest way for
# large sizes at high frame rates (4K at 30 frames/s and more), limited only by
# the camera and the disk. The recording is opened in ImageJ afterwards.
#
#   CONTAINER = "avi"  Motion JPEG in an AVI file, opened directly in ImageJ as
#                      virtual stack (only the frame shown is loaded).
#                      Windows, Linux: the MJPEG frames of the camera are stored
#                      as they are (no decoding, no encoding: almost no CPU).
#                      macOS: the frames come decoded from macOS and are
#                      encoded as MJPEG (CPU; QUALITY).
#   CONTAINER = "mp4"  H.265 (HEVC) / H.264: much smaller files. macOS: the
#                      hardware encoder (VideoToolbox, almost no CPU), Windows,
#                      Linux: libx264 (CPU). Open it with
#                      03_Video_to_ImageJ_Stack.py (VIRTUAL = True for long ones).
#
# ffmpeg (FFMPEG): "auto" uses the first which can read cameras: the ffmpeg of
# the Python package imageio-ffmpeg (Python Packages: pip install
# imageio-ffmpeg), else an ffmpeg installed on the system (Homebrew, winget,
# the package manager of Linux); "imageio" or "system" use only that one, or
# give the path of an ffmpeg executable. macOS: the ffmpeg of imageio-ffmpeg
# has no camera input (avfoundation): install ffmpeg with Homebrew
# (brew install ffmpeg).
#
# The camera: the first camera (CAMERA = None, on macOS not the screens) or
# the one of CAMERA. Its modes (sizes and frame rates) are read first: the
# requested WIDTH, HEIGHT and FPS are recorded if the camera supports them,
# else the nearest mode below them (PREFER: the size or the frame rate first;
# the modes are printed). Windows, Linux: the MJPEG modes are preferred.
# LIST_ONLY = True: lists the cameras and their modes, records nothing.
#
# The stop button of the job (Progress view) ends the recording early: ffmpeg
# closes the file correctly (it gets "q"), the recording so far is opened.
# macOS: Bio7 needs the permission for the camera (System Settings > Privacy &
# Security > Camera); ffmpeg is started by Bio7 and uses its permission.

import os
import subprocess
import sys
import threading
import time

import bio7

for _m in ("cv_samples", "ffmpeg_capture"):     # the modules of this folder, imported again after changes
    sys.modules.pop(_m, None)
import cv_samples  # noqa: E402
import ffmpeg_capture as ff  # noqa: E402

FFMPEG = "auto"             # "auto", "imageio", "system" or the path of ffmpeg
CAMERA = None               # None: the first camera; macOS: its number ("0", "1", ...),
                            # Windows: its name (LIST_ONLY), Linux: the device ("/dev/video0")
WIDTH, HEIGHT = 3840, 2160  # the size requested from the camera
FPS = 30                    # the frame rate requested from the camera
PREFER = "size"             # if the camera can't do both: "size" (the size, a lower frame rate)
                            # or "rate" (the frame rate, a smaller size)
SECONDS = 60                # the length of the recording
CONTAINER = "avi"           # "avi" (MJPEG, opens directly in ImageJ) or "mp4" (HEVC/H.264, small)
QUALITY = 3                 # the MJPEG quality if encoded (macOS, avi): 2 (best) - 31
BITRATE = "60M"             # the bit rate of mp4 (4K: 40M - 100M)
FOLDER = None               # None: the directory dialog of Bio7
LIST_ONLY = True           # True: list the cameras, no recording

skipped = []
ffmpeg = ff.find_ffmpeg(FFMPEG, skipped)
for path in skipped:
    print("Skipped (no camera input):", path)
print("ffmpeg:", ffmpeg)
found = ff.cameras(ffmpeg)
if LIST_ONLY:
    if not found:
        print("No camera found" + (" (" + ff.PERMISSION + ")" if ff.SYSTEM == "Darwin" else ""))
    for camera, name in found:
        print("Camera %s%s:" % (camera, "" if camera == name else " (%s)" % name))
        print(ff.format_modes(ff.camera_modes(ffmpeg, camera)))
    print("CAMERA: the first value (None: the first camera)")
    raise SystemExit

if CAMERA is not None:
    camera = str(CAMERA)
elif found:
    camera = found[0][0]
else:
    raise RuntimeError("No camera found" + (" (" + ff.PERMISSION + ")" if ff.SYSTEM == "Darwin" else ""))
name = dict(found).get(camera, camera)
modes = ff.camera_modes(ffmpeg, camera)
mode = ff.choose_mode(modes, WIDTH, HEIGHT, FPS, PREFER)
if mode is None:
    print("The modes of the camera are unknown: the requested %d x %d at %d frames/s is used" % (WIDTH, HEIGHT, FPS))
    mode = ("mjpeg" if ff.SYSTEM != "Darwin" else "raw", WIDTH, HEIGHT, str(FPS))
elif (mode[1], mode[2]) != (WIDTH, HEIGHT) or float(mode[3]) < FPS - 0.5:
    print("The camera doesn't support %d x %d at %d frames/s; its modes:" % (WIDTH, HEIGHT, FPS))
    print(ff.format_modes(modes))
print("Camera %s: %d x %d at %.0f frames/s (%s)" % (name, mode[1], mode[2], float(mode[3]), mode[0]))

base = FOLDER or cv_samples.choose_folder("Select the folder for the recording") or cv_samples.folder()
path = os.path.join(base, time.strftime("camera_%Y%m%d_%H%M%S.") + CONTAINER)
command = ff.command(ffmpeg, camera, mode, SECONDS, CONTAINER, path, QUALITY, BITRATE)
print("Recording:", path)
print(" ".join('"%s"' % a if " " in a else a for a in command))

# ffmpeg: the progress on stdout (key=value lines), the messages on stderr (read in a thread)
proc = subprocess.Popen(command, stdin=subprocess.PIPE, stdout=subprocess.PIPE, stderr=subprocess.PIPE,
                        creationflags=ff.NO_WINDOW)
messages = []
reader = threading.Thread(target=lambda: messages.extend(proc.stderr.read().decode("utf-8", "replace").splitlines()),
                          daemon=True)
reader.start()
frames, rate, stopped = 0, 0.0, False
try:
    with bio7.task("Recording with ffmpeg (%d s)" % SECONDS, total=SECONDS) as task:
        for line in iter(proc.stdout.readline, b""):
            key, _, value = line.decode("utf-8", "replace").strip().partition("=")
            if key == "frame":
                frames = int(value)
            elif key == "fps":
                rate = float(value or 0)
            elif key == "out_time_us" and value.isdigit():
                seconds = int(value) / 1e6
                task.update(seconds - task.n, "%d frames, %.1f s, %.1f frames/s" % (frames, seconds, rate))
except KeyboardInterrupt:
    stopped = True                                    # the stop button of the job
finally:
    if proc.poll() is None:
        try:
            proc.stdin.write(b"q")                    # ffmpeg ends and closes the file correctly
            proc.stdin.flush()
        except OSError:
            pass
        try:
            proc.wait(timeout=15)
        except subprocess.TimeoutExpired:
            proc.kill()
    reader.join(timeout=5)

failed = proc.returncode not in (0, None) and not stopped
if failed or not os.path.isfile(path) or os.path.getsize(path) == 0:
    print("\n".join(messages[-25:]))
    ff.check_permission("\n".join(messages))
    raise RuntimeError("ffmpeg could not record (its messages above)")
size = os.path.getsize(path) / 2**20
print("Recorded: %d frames, %.0f MB (%.1f MB per frame)%s" % (frames, size, size / max(frames, 1),
                                                             " - stopped" if stopped else ""))
if rate and rate < 0.9 * float(mode[3]):
    print("  %.1f frames/s instead of %.0f: the light is low (the camera exposes longer), or the disk/CPU is too slow"
          % (rate, float(mode[3])))

if CONTAINER == "avi":
    imp = bio7.java.ij.plugin.AVI_Reader.openVirtual(path)  # a virtual stack: only the frame shown is loaded
    if imp is None:
        raise RuntimeError("ImageJ could not open " + path)
    imp.setTitle(os.path.basename(path))
    imp.setDimensions(1, 1, imp.getStackSize())             # the slices are frames (time)
    bio7.java.ui(imp).show()
    print("Virtual stack: %d frames - Image > Stacks > Animation (\\)" % imp.getStackSize())
else:
    print("Open it with 03_Video_to_ImageJ_Stack.py (VIDEO = the path above, VIRTUAL = True for long recordings)")
