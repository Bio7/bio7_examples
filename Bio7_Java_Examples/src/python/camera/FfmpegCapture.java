package python.camera;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/*
 * The camera (webcam) with ffmpeg for FfmpegRecorder (the Java version of
 * Bio7_Python_Examples/OpenCV/ffmpeg_capture.py): find an ffmpeg which can read
 * cameras, list the cameras and their modes (format, size, frame rates), choose a
 * mode and build the command of a recording. ffmpeg reads the camera and writes
 * the file itself.
 *
 * ffmpeg: macOS: install it with Homebrew (brew install ffmpeg); Windows: winget
 * install ffmpeg; Linux: the package manager. Or the path of an ffmpeg.
 */
public class FfmpegCapture {

	/** A mode of a camera: the format, the size and the frame rates (NaN: unknown). */
	public record Mode(String format, int width, int height, double low, double high) {
	}

	/** A camera: the camera for ffmpeg (a number, a name or a device) and its name. */
	public record Camera(String id, String name) {
	}

	/** The mode of a recording: the format, the size and the frame rate (as text for ffmpeg). */
	public record Chosen(String format, int width, int height, String fps) {
		public String text() {
			return String.format(Locale.ROOT, "%d x %d at %.0f frames/s (%s)", width, height, Double.parseDouble(fps), format);
		}
	}

	public static final String SYSTEM = system();
	public static final String PERMISSION = "macOS: Bio7 needs the permission for the camera. The first time macOS asks for it: allow it and "
			+ "try again; if Bio7 is denied: System Settings > Privacy & Security > Camera (then start Bio7 again)";

	private static String system() {
		String os = System.getProperty("os.name").toLowerCase(Locale.ROOT);
		return os.contains("mac") ? "Darwin" : os.contains("win") ? "Windows" : "Linux";
	}

	/** The camera input of ffmpeg on this system. */
	public static String input() {
		return switch (SYSTEM) {
		case "Darwin" -> "avfoundation";
		case "Windows" -> "dshow";
		default -> "video4linux2";
		};
	}

	/* ---------------- ffmpeg ---------------- */

	/** Runs ffmpeg to its end and returns its output and messages (stdout and stderr). */
	public static String run(String ffmpeg, String... args) throws IOException, InterruptedException {
		List<String> cmd = new ArrayList<>();
		cmd.add(ffmpeg);
		cmd.add("-hide_banner");
		cmd.addAll(Arrays.asList(args));
		Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
		p.getOutputStream().close();
		CompletableFuture<byte[]> out = CompletableFuture.supplyAsync(() -> {
			try {
				return p.getInputStream().readAllBytes();
			} catch (IOException e) {
				return new byte[0];
			}
		});
		if (!p.waitFor(30, TimeUnit.SECONDS)) {
			p.destroyForcibly();
			throw new IOException("ffmpeg doesn't answer (30 s)");
		}
		return new String(out.join(), StandardCharsets.UTF_8);
	}

	/** The ffmpeg executables to try: "auto" or "system" (the PATH and the usual folders) or a path. */
	public static List<String> candidates(String choice) {
		String c = choice == null || choice.isBlank() ? "auto" : choice.trim();
		List<String> found = new ArrayList<>();
		if (!c.equals("auto") && !c.equals("system")) {
			if (!new File(c).isFile()) {
				throw new IllegalArgumentException("ffmpeg was not found: " + c);
			}
			found.add(c);
			return found;
		}
		String exe = SYSTEM.equals("Windows") ? "ffmpeg.exe" : "ffmpeg";
		List<String> places = new ArrayList<>();
		/* The PATH of an application started from the Dock lacks the folders of Homebrew */
		for (String dir : System.getenv().getOrDefault("PATH", "").split(File.pathSeparator)) {
			places.add(new File(dir, exe).getPath());
		}
		places.addAll(List.of("/opt/homebrew/bin/ffmpeg", "/usr/local/bin/ffmpeg", "/usr/bin/ffmpeg"));
		if (SYSTEM.equals("Windows")) {
			String local = System.getenv("LOCALAPPDATA");
			if (local != null) {
				/* winget installs a link here */
				places.add(new File(local, "Microsoft\\WinGet\\Links\\ffmpeg.exe").getPath());
			}
		}
		for (String p : places) {
			if (new File(p).isFile() && !found.contains(p)) {
				found.add(p);
			}
		}
		return found;
	}

	/** True if this ffmpeg has the camera input of this system. */
	public static boolean canReadCameras(String ffmpeg) {
		try {
			return Pattern.compile("\\b(" + input() + "|v4l2)\\b").matcher(run(ffmpeg, "-devices")).find();
		} catch (IOException | InterruptedException e) {
			return false;
		}
	}

	/** The first ffmpeg (see candidates) which can read cameras; skipped gets the ones without camera input. */
	public static String findFfmpeg(String choice, List<String> skipped) {
		List<String> tried = candidates(choice);
		for (String f : tried) {
			if (canReadCameras(f)) {
				return f;
			}
			skipped.add(f);
		}
		String hint = switch (SYSTEM) {
		case "Darwin" -> "install ffmpeg with Homebrew (brew install ffmpeg) or select an ffmpeg with avfoundation";
		case "Windows" -> "install ffmpeg (winget install ffmpeg) or select an ffmpeg.exe";
		default -> "install ffmpeg with the package manager of Linux or select an ffmpeg";
		};
		throw new IllegalStateException((tried.isEmpty() ? "No ffmpeg was found" : "No ffmpeg which can read cameras was found") + ": " + hint);
	}

	/** Throws a clear error if the messages of ffmpeg show a missing permission for the camera (macOS). */
	public static void checkPermission(String text) {
		if (SYSTEM.equals("Darwin")
				&& Pattern.compile("not authorized|authorization|permission|denied|Failed to create AV capture input device", Pattern.CASE_INSENSITIVE).matcher(text).find()) {
			throw new IllegalStateException("The camera could not be opened. " + PERMISSION);
		}
	}

	/* ---------------- The cameras and their modes ---------------- */

	/** The cameras (macOS: the screens are not listed). */
	public static List<Camera> cameras(String ffmpeg) throws IOException, InterruptedException {
		List<Camera> found = new ArrayList<>();
		switch (SYSTEM) {
		case "Darwin" -> {
			String text = run(ffmpeg, "-f", "avfoundation", "-list_devices", "true", "-i", "");
			boolean video = false;
			Pattern p = Pattern.compile("\\] \\[(\\d+)\\] (.+)$");
			for (String line : text.split("\\R")) {
				if (line.contains("video devices")) {
					video = true;
				} else if (line.contains("audio devices")) {
					video = false;
				} else {
					Matcher m = p.matcher(line);
					/* The screens are listed as cameras ("Capture screen 0"): not a camera */
					if (video && m.find() && !m.group(2).startsWith("Capture screen")) {
						found.add(new Camera(m.group(1), m.group(2).strip()));
					}
				}
			}
		}
		case "Windows" -> {
			Matcher m = Pattern.compile("\"([^\"]+)\"\\s*\\(video\\)").matcher(run(ffmpeg, "-f", "dshow", "-list_devices", "true", "-i", "dummy"));
			while (m.find()) {
				found.add(new Camera(m.group(1), m.group(1)));
			}
		}
		default -> {
			String[] devices = new File("/dev").list((dir, name) -> name.matches("video\\d+"));
			if (devices != null) {
				Arrays.sort(devices, Comparator.comparingInt(d -> Integer.parseInt(d.substring(5))));
				for (String d : devices) {
					found.add(new Camera("/dev/" + d, "/dev/" + d));
				}
			}
		}
		}
		return found;
	}

	/** The modes of a camera, the largest first (the frame rates are NaN if ffmpeg doesn't report them, Linux). */
	public static List<Mode> modes(String ffmpeg, String camera) throws IOException, InterruptedException {
		Set<Mode> modes = new LinkedHashSet<>();
		switch (SYSTEM) {
		case "Darwin" -> {
			/* An impossible size: ffmpeg stops and lists the supported modes of the camera */
			String text;
			try {
				text = run(ffmpeg, "-f", "avfoundation", "-video_size", "1x1", "-framerate", "30", "-i", camera + ":none", "-frames:v", "1", "-f", "null", "-");
			} catch (IOException e) {
				throw new IllegalStateException("The camera " + camera + " doesn't answer. " + PERMISSION);
			}
			Matcher m = Pattern.compile("(\\d+)x(\\d+)@\\[([\\d.]+) ([\\d.]+)\\]fps").matcher(text);
			while (m.find()) {
				modes.add(new Mode("raw", Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2)), Double.parseDouble(m.group(3)), Double.parseDouble(m.group(4))));
			}
			if (modes.isEmpty()) {
				checkPermission(text);
			}
		}
		case "Windows" -> {
			Matcher m = Pattern.compile("(?:vcodec|pixel_format)=(\\w+)\\s+min s=\\d+x\\d+ fps=([\\d.]+)\\s+max s=(\\d+)x(\\d+) fps=([\\d.]+)")
					.matcher(run(ffmpeg, "-f", "dshow", "-list_options", "true", "-i", "video=" + camera));
			while (m.find()) {
				modes.add(new Mode(m.group(1), Integer.parseInt(m.group(3)), Integer.parseInt(m.group(4)), Double.parseDouble(m.group(2)), Double.parseDouble(m.group(5))));
			}
		}
		default -> {
			Matcher m = Pattern.compile("(Compressed|Raw)\\s*:\\s*(\\w+)\\s*:.*:\\s*((?:\\d+x\\d+\\s*)+)$", Pattern.MULTILINE)
					.matcher(run(ffmpeg, "-f", "video4linux2", "-list_formats", "all", "-i", camera));
			while (m.find()) {
				for (String size : m.group(3).trim().split("\\s+")) {
					String[] wh = size.split("x");
					modes.add(new Mode(m.group(2), Integer.parseInt(wh[0]), Integer.parseInt(wh[1]), Double.NaN, Double.NaN));
				}
			}
		}
		}
		List<Mode> list = new ArrayList<>(modes);
		list.sort(Comparator.comparingLong((Mode md) -> (long) md.width() * md.height()).thenComparingDouble(md -> Double.isNaN(md.high()) ? 0 : md.high()).reversed());
		return list;
	}

	/**
	 * The mode to record: the requested size and frame rate if the camera supports
	 * them, else the nearest below them; preferRate: the frame rate first (a
	 * smaller size), else the size first (a lower frame rate). Windows, Linux: the
	 * MJPEG modes first. Without modes: the requested values.
	 */
	public static Chosen choose(List<Mode> all, int width, int height, int fps, boolean preferRate) {
		if (all.isEmpty()) {
			return new Chosen(SYSTEM.equals("Darwin") ? "raw" : "mjpeg", width, height, String.valueOf(fps));
		}
		List<Mode> modes = all;
		if (!SYSTEM.equals("Darwin")) {
			List<Mode> compressed = all.stream().filter(m -> m.format().equals("mjpeg")).toList();
			modes = compressed.isEmpty() ? all : compressed;   // MJPEG: 4K at high frame rates through USB
		}
		List<Mode> fits = modes.stream().filter(m -> m.width() <= width && m.height() <= height).toList();
		if (fits.isEmpty()) {
			fits = List.of(modes.get(modes.size() - 1));
		}
		List<Mode> full = fits.stream().filter(m -> Double.isNaN(m.high()) || m.high() >= fps - 0.5).toList();
		Comparator<Mode> bySize = Comparator.comparingLong((Mode m) -> (long) m.width() * m.height()).thenComparingDouble(m -> rate(m, fps));
		Comparator<Mode> byRate = Comparator.comparingDouble((Mode m) -> rate(m, fps)).thenComparingLong(m -> (long) m.width() * m.height());
		Mode best = !preferRate ? fits.stream().max(bySize).get() : !full.isEmpty() ? full.stream().max(bySize).get() : fits.stream().max(byRate).get();
		String text;
		if (Double.isNaN(best.high()) || (best.low() <= fps && fps <= best.high())) {
			text = String.valueOf(fps);
		} else {
			/* Exactly the limit which the camera reports */
			text = String.format(Locale.ROOT, "%.6f", fps > best.high() ? best.high() : best.low());
		}
		return new Chosen(best.format(), best.width(), best.height(), text);
	}

	private static double rate(Mode m, int fps) {
		return Double.isNaN(m.high()) ? fps : Math.min(fps, m.high());
	}

	/* ---------------- The recording ---------------- */

	/**
	 * The command of a recording: the progress on stdout (-progress pipe:1), "q" on
	 * stdin ends it. container "avi": Motion JPEG (the MJPEG of the camera as it
	 * is, else encoded with quality 2 - 31); "mp4": HEVC with the hardware encoder
	 * (macOS), else H.264 (bitrate); "raw": uncompressed RGB (24-bit) in an AVI,
	 * "raw8": uncompressed 8-bit gray (the luminance) in an AVI. Uncompressed 4K at
	 * 30 frames/s: about 750 MB/s (RGB) or 250 MB/s (8-bit): a fast SSD is needed.
	 */
	/** The file extension of a container ("raw", "raw8": uncompressed AVI). */
	public static String extension(String container) {
		return container.startsWith("raw") ? "avi" : container;
	}

	public static List<String> command(String ffmpeg, String camera, Chosen mode, int seconds, String container, String path, int quality, String bitrate) {
		List<String> c = new ArrayList<>(List.of(ffmpeg, "-hide_banner", "-nostats", "-progress", "pipe:1", "-y"));
		String size = mode.width() + "x" + mode.height();
		switch (SYSTEM) {
		case "Darwin" -> c.addAll(List.of("-f", "avfoundation", "-framerate", mode.fps(), "-video_size", size, "-i", camera + ":none"));
		case "Windows" -> {
			c.addAll(List.of("-f", "dshow", "-rtbufsize", "1G"));
			c.addAll(mode.format().equals("mjpeg") ? List.of("-vcodec", "mjpeg") : List.of("-pixel_format", mode.format()));
			c.addAll(List.of("-video_size", size, "-framerate", mode.fps(), "-i", "video=" + camera));
		}
		default -> c.addAll(List.of("-f", "video4linux2", "-input_format", mode.format(), "-video_size", size, "-framerate", mode.fps(), "-i", camera));
		}
		c.addAll(List.of("-t", String.valueOf(seconds)));
		if (container.equals("raw")) {
			c.addAll(List.of("-c:v", "rawvideo", "-pix_fmt", "bgr24"));   // the order of uncompressed AVI (ImageJ: RGB)
		} else if (container.equals("raw8")) {
			c.addAll(List.of("-c:v", "rawvideo", "-pix_fmt", "gray"));    // 8-bit gray (full range)
		} else if (container.equals("avi")) {
			if (mode.format().equals("mjpeg")) {
				c.addAll(List.of("-c:v", "copy"));   // the MJPEG frames of the camera as they are
			} else {
				c.addAll(List.of("-c:v", "mjpeg", "-q:v", String.valueOf(quality), "-pix_fmt", "yuvj420p"));
			}
		} else if (SYSTEM.equals("Darwin")) {
			c.addAll(List.of("-c:v", "hevc_videotoolbox", "-b:v", bitrate, "-tag:v", "hvc1"));
		} else {
			c.addAll(List.of("-c:v", "libx264", "-preset", "ultrafast", "-b:v", bitrate, "-pix_fmt", "yuv420p"));
		}
		c.add(path);
		return c;
	}
}
