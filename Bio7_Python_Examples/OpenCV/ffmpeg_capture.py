# The camera (webcam) with ffmpeg for 12_Webcam_ffmpeg_Recording.py and the Java
# GUI Bio7_Java_Examples/src/python/camera (FfmpegRecorder): find an ffmpeg which
# can read cameras, list the cameras and their modes (format, size, frame rates),
# choose a mode and build the command of a recording. ffmpeg reads the camera
# and writes the file itself (no frame passes through Python).
#
#   ffmpeg = find_ffmpeg("auto")           "auto", "imageio", "system" or a path
#   cameras(ffmpeg)                         [(camera, name), ...]
#   modes = camera_modes(ffmpeg, camera)    [(format, width, height, low fps, high fps), ...]
#   mode = choose_mode(modes, 3840, 2160, 30, "size")
#   command(ffmpeg, camera, mode, 60, "avi", path)   the arguments of the recording
#
# ffmpeg: the one of the Python package imageio-ffmpeg (pip install
# imageio-ffmpeg) or of the system (Homebrew, winget, the package manager of
# Linux). macOS: the ffmpeg of imageio-ffmpeg has no camera input
# (avfoundation): install ffmpeg with Homebrew (brew install ffmpeg).
#
# The recording: the progress of ffmpeg is on stdout (-progress pipe:1, key=value
# lines: frame, fps, out_time_us), "q" on stdin ends it and closes the file
# correctly. macOS: Bio7 needs the permission for the camera (System Settings >
# Privacy & Security > Camera); ffmpeg is started by Bio7 and uses its permission.

import os
import platform
import re
import shutil
import subprocess

SYSTEM = platform.system()  # "Darwin" (macOS), "Windows" or "Linux"
INPUTS = {"Darwin": "avfoundation", "Windows": "dshow", "Linux": "video4linux2"}
PERMISSION = ("macOS: Bio7 needs the permission for the camera. The first time macOS asks for it: allow it and "
              "try again; if Bio7 is denied: System Settings > Privacy & Security > Camera "
              "(then start Bio7 again)")
NO_WINDOW = getattr(subprocess, "CREATE_NO_WINDOW", 0)   # Windows: no console window for ffmpeg


def run_ffmpeg(ffmpeg, args, timeout=30):
    """Runs ffmpeg to its end and returns its output and messages (lists such as -devices are on stdout,
    the messages of the devices on stderr)."""
    p = subprocess.run([ffmpeg, "-hide_banner"] + list(args), stdin=subprocess.DEVNULL, stdout=subprocess.PIPE,
                       stderr=subprocess.PIPE, timeout=timeout, creationflags=NO_WINDOW)
    return (p.stdout + p.stderr).decode("utf-8", "replace")


def candidates(choice="auto"):
    """The ffmpeg executables to try, in this order: "auto" (imageio-ffmpeg, then the system),
    "imageio", "system" or the path of an ffmpeg."""
    if choice not in ("auto", "imageio", "system"):
        if not os.path.isfile(choice):
            raise RuntimeError("ffmpeg was not found: %s" % choice)
        return [choice]
    found = []
    if choice in ("auto", "imageio"):
        try:
            import imageio_ffmpeg
            found.append(imageio_ffmpeg.get_ffmpeg_exe())
        except Exception as e:
            if choice == "imageio":
                raise RuntimeError("The ffmpeg of imageio-ffmpeg is not available (pip install imageio-ffmpeg): %s" % e)
    if choice in ("auto", "system"):
        # The PATH of an application started from the Dock lacks the folders of Homebrew
        for path in [shutil.which("ffmpeg"), "/opt/homebrew/bin/ffmpeg", "/usr/local/bin/ffmpeg", "/usr/bin/ffmpeg"]:
            if path and os.path.isfile(path) and path not in found:
                found.append(path)
    return found


def can_read_cameras(ffmpeg):
    """True if this ffmpeg has the camera input of this system (avfoundation, dshow, video4linux2)."""
    try:
        devices = run_ffmpeg(ffmpeg, ["-devices"])
    except (OSError, subprocess.SubprocessError):
        return False
    return re.search(r"\b(%s|v4l2)\b" % INPUTS[SYSTEM], devices) is not None


def find_ffmpeg(choice="auto", skipped=None):
    """The first ffmpeg (see candidates) which can read the cameras of this system. skipped: a
    list which gets the ffmpeg without camera input."""
    name = INPUTS.get(SYSTEM)
    if name is None:
        raise RuntimeError("Recording a camera with ffmpeg is not supported on %s" % SYSTEM)
    tried = candidates(choice)
    for ffmpeg in tried:
        if can_read_cameras(ffmpeg):
            return ffmpeg
        if skipped is not None:
            skipped.append(ffmpeg)
    hint = {"Darwin": "the ffmpeg of imageio-ffmpeg can't read cameras on macOS: install ffmpeg with Homebrew "
                      "(brew install ffmpeg) or give the path of an ffmpeg with avfoundation",
            "Windows": "install ffmpeg (winget install ffmpeg) or pip install imageio-ffmpeg",
            "Linux": "install ffmpeg with the package manager of Linux or pip install imageio-ffmpeg"}[SYSTEM]
    raise RuntimeError(("No ffmpeg which can read cameras was found" if tried else "No ffmpeg was found") + ": " + hint)


def check_permission(text):
    """Raises a clear error if the messages of ffmpeg show a missing permission for the camera."""
    if SYSTEM == "Darwin" and re.search(r"not authorized|authorization|permission|denied|"
                                        r"Failed to create AV capture input device", text, re.I):
        raise RuntimeError("The camera could not be opened. " + PERMISSION)


def cameras(ffmpeg):
    """The cameras: a list of (the camera for ffmpeg, its name). macOS: the screens are not listed."""
    if SYSTEM == "Darwin":
        text = run_ffmpeg(ffmpeg, ["-f", "avfoundation", "-list_devices", "true", "-i", ""])
        found, video = [], False
        for line in text.splitlines():
            if "video devices" in line:
                video = True
            elif "audio devices" in line:
                video = False
            else:
                m = re.search(r"\] \[(\d+)\] (.+)$", line)
                # The screens are listed as cameras ("Capture screen 0"): not a camera
                if video and m and not m.group(2).startswith("Capture screen"):
                    found.append((m.group(1), m.group(2).strip()))
        return found
    if SYSTEM == "Windows":
        text = run_ffmpeg(ffmpeg, ["-f", "dshow", "-list_devices", "true", "-i", "dummy"])
        return [(name, name) for name in re.findall(r'"([^"]+)"\s*\(video\)', text)]
    devices = sorted((d for d in os.listdir("/dev") if re.fullmatch(r"video\d+", d)), key=lambda d: int(d[5:]))
    return [("/dev/" + d, "/dev/" + d) for d in devices]


def camera_modes(ffmpeg, camera):
    """The modes of a camera: (format, width, height, lowest, highest frame rate), the largest first
    (the frame rates are None if ffmpeg doesn't report them, Linux)."""
    modes = set()
    if SYSTEM == "Darwin":
        # An impossible size: ffmpeg stops and lists the supported modes of the camera
        try:
            text = run_ffmpeg(ffmpeg, ["-f", "avfoundation", "-video_size", "1x1", "-framerate", "30",
                                       "-i", str(camera) + ":none", "-frames:v", "1", "-f", "null", "-"])
        except subprocess.TimeoutExpired:
            raise RuntimeError("The camera %s doesn't answer. %s" % (camera, PERMISSION))
        for w, h, low, high in re.findall(r"(\d+)x(\d+)@\[([\d.]+) ([\d.]+)\]fps", text):
            modes.add(("raw", int(w), int(h), float(low), float(high)))
        if not modes:
            check_permission(text)
    elif SYSTEM == "Windows":
        text = run_ffmpeg(ffmpeg, ["-f", "dshow", "-list_options", "true", "-i", "video=" + camera])
        for fmt, low, w, h, high in re.findall(r"(?:vcodec|pixel_format)=(\w+)\s+min s=\d+x\d+ fps=([\d.]+)\s+"
                                               r"max s=(\d+)x(\d+) fps=([\d.]+)", text):
            modes.add((fmt, int(w), int(h), float(low), float(high)))
    else:
        text = run_ffmpeg(ffmpeg, ["-f", "video4linux2", "-list_formats", "all", "-i", camera])
        for kind, fmt, sizes in re.findall(r"(Compressed|Raw)\s*:\s*(\w+)\s*:.*:\s*((?:\d+x\d+\s*)+)$", text, re.M):
            for size in sizes.split():
                w, h = size.split("x")
                modes.add((fmt, int(w), int(h), None, None))
    return sorted(modes, key=lambda m: (m[1] * m[2], m[4] or 0), reverse=True)


def choose_mode(modes, width, height, fps, prefer="size"):
    """The mode to record: the requested size and frame rate if the camera supports them, else the
    nearest below them; prefer: "size" (the size, a lower frame rate) or "rate" (the frame rate, a
    smaller size). Windows, Linux: the MJPEG modes first. Returns (format, width, height, frame
    rate as text), None without modes."""
    if not modes:
        return None
    if SYSTEM != "Darwin":
        compressed = [m for m in modes if m[0] == "mjpeg"]
        modes = compressed or modes          # MJPEG: 4K at high frame rates through USB
    fits = [m for m in modes if m[1] <= width and m[2] <= height] or [modes[-1]]
    full = [m for m in fits if m[4] is None or m[4] >= fps - 0.5]

    def rate(m):
        return fps if m[4] is None else min(fps, m[4])

    if prefer == "size":
        best = max(fits, key=lambda m: (m[1] * m[2], rate(m)))
    else:
        best = max(full, key=lambda m: (m[1] * m[2], rate(m))) if full else max(fits, key=lambda m: (rate(m), m[1] * m[2]))
    fmt, w, h, low, high = best
    if high is None or low <= fps <= high:
        text = ("%g" % fps)
    else:
        text = "%.6f" % (high if fps > high else low)  # exactly the limit which the camera reports
    return fmt, w, h, text


def input_args(camera, mode):
    """The arguments of ffmpeg for the camera in the mode (format, width, height, frame rate)."""
    fmt, w, h, fps = mode
    size = "%dx%d" % (w, h)
    if SYSTEM == "Darwin":
        return ["-f", "avfoundation", "-framerate", fps, "-video_size", size, "-i", str(camera) + ":none"]
    if SYSTEM == "Windows":
        source = ["-vcodec", "mjpeg"] if fmt == "mjpeg" else ["-pixel_format", fmt]
        return ["-f", "dshow", "-rtbufsize", "1G"] + source + ["-video_size", size, "-framerate", fps,
                                                                "-i", "video=" + camera]
    return ["-f", "video4linux2", "-input_format", fmt, "-video_size", size, "-framerate", fps, "-i", camera]


def output_args(fmt, container="avi", quality=3, bitrate="60M"):
    """The arguments of ffmpeg for the file; fmt: the format of the camera.
    container "avi": Motion JPEG (the MJPEG of the camera as it is, else encoded with quality 2 - 31),
    opened directly in ImageJ; "mp4": HEVC with the hardware encoder (macOS), else H.264 (bitrate)."""
    if container == "avi":
        if fmt == "mjpeg":
            return ["-c:v", "copy"]                  # the MJPEG frames of the camera as they are
        return ["-c:v", "mjpeg", "-q:v", str(quality), "-pix_fmt", "yuvj420p"]
    if SYSTEM == "Darwin":
        return ["-c:v", "hevc_videotoolbox", "-b:v", bitrate, "-tag:v", "hvc1"]
    return ["-c:v", "libx264", "-preset", "ultrafast", "-b:v", bitrate, "-pix_fmt", "yuv420p"]


def command(ffmpeg, camera, mode, seconds, container, path, quality=3, bitrate="60M"):
    """The command of a recording: the progress on stdout, "q" on stdin ends it."""
    return ([ffmpeg, "-hide_banner", "-nostats", "-progress", "pipe:1", "-y"] + input_args(camera, mode)
            + ["-t", str(seconds)] + output_args(mode[0], container, quality, bitrate) + [path])


def format_modes(modes):
    """The modes as lines of text."""
    lines = []
    for fmt, w, h, low, high in modes:
        rates = "" if high is None else ("%.0f frames/s" % high if low == high else "%.0f - %.0f frames/s" % (low, high))
        lines.append("    %-10s %5d x %-5d %s" % (fmt, w, h, rates))
    return "\n".join(lines)
