package python.camera;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayDeque;
import java.util.Date;
import java.util.Deque;
import java.util.List;
import java.util.Locale;

import org.eclipse.swt.SWT;
import org.eclipse.swt.layout.FillLayout;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Display;

import com.eco.bio7.collection.CustomView;

import gui.swt.BackgroundJob;
import ij.ImagePlus;
import ij.plugin.AVI_Reader;

/*
 * A GUI for the recording of the camera (webcam) with ffmpeg (the Java version of
 * Bio7_Python_Examples/OpenCV/12_Webcam_ffmpeg_Recording.py, pure Java: no
 * Python needed): ffmpeg reads the camera and writes the video file itself, the
 * fastest way for large sizes at high frame rates (4K at 30 frames/s and more).
 *
 * Detect: finds an ffmpeg which can read cameras (auto: the PATH and the usual
 * folders, or a selected ffmpeg), lists the cameras and the modes of the
 * selected camera (format, size, frame rates). A click on a mode takes its size
 * and frame rate. The recording uses the requested size and frame rate if the
 * camera supports them, else the nearest mode below them (Prefer: the size or
 * the frame rate first). Stop: ffmpeg gets "q" and closes the file correctly. An
 * AVI (Motion JPEG) is opened in ImageJ as virtual stack, an MP4 as virtual stack
 * decoded by ffmpeg (FfmpegVirtualStack: only the frame shown). Open video...:
 * any video (mp4, mov, mkv, avi) as such a virtual stack.
 *
 * The files: FfmpegRecorder (this class: detect, record), FfmpegCapture (ffmpeg,
 * the cameras, the modes, the command), FfmpegVirtualStack (a video as virtual
 * stack) and FfmpegRecorderGui (the GUI,
 * WindowBuilder: Open With > WindowBuilder Editor).
 * ffmpeg: macOS: brew install ffmpeg; Windows: winget install ffmpeg; Linux: the
 * package manager. macOS: Bio7 needs the permission for the camera (System
 * Settings > Privacy & Security > Camera).
 */
public class FfmpegRecorder extends com.eco.bio7.compile.Model {

	/** The settings of a recording (from the GUI). */
	public record Settings(String camera, int width, int height, int fps, boolean preferRate, int seconds, String container, int quality, String bitrate,
			String folder, boolean open) {
	}

	private FfmpegRecorderGui gui;
	private volatile String ffmpeg;
	private volatile Process process;
	private volatile boolean stopped;

	public FfmpegRecorder() {
		CustomView view = new CustomView();
		Display.getDefault().syncExec(() -> {
			Composite parent = view.getComposite("ffmpeg Camera Recorder");
			parent.setLayout(new FillLayout());
			gui = new FfmpegRecorderGui(parent, FfmpegRecorder.this, SWT.NONE);
			parent.layout(true);
			/* Closing the view ends a recording (the camera is released) */
			gui.addDisposeListener(e -> stop());
		});
	}

	/** The folder of the recordings by default (the folder of the OpenCV examples in the temporary folder). */
	public static String defaultFolder() {
		return new File(System.getProperty("java.io.tmpdir"), "bio7_opencv_examples").getPath();
	}

	/* ---------------- Detect: ffmpeg, the cameras and their modes ---------------- */

	/** Finds ffmpeg ("auto", "system" or a path) and the cameras; then the modes of the first camera. */
	public void detect(String choice) {
		gui.setBusy("Detecting ffmpeg and the cameras ...");
		BackgroundJob.run("ffmpeg: detect the cameras", () -> {
			List<String> skipped = new java.util.ArrayList<>();
			ffmpeg = FfmpegCapture.findFfmpeg(choice, skipped);
			List<FfmpegCapture.Camera> cameras = FfmpegCapture.cameras(ffmpeg);
			String path = ffmpeg;
			Display.getDefault().asyncExec(() -> {
				if (!gui.isDisposed()) {
					gui.setFfmpeg(path, skipped);
					gui.setCameras(cameras);
				}
			});
			if (cameras.isEmpty()) {
				return "No camera found" + (isMac() ? " (macOS: allow Bio7 to use the camera)" : "");
			}
			List<FfmpegCapture.Mode> modes = readModes(cameras.get(0).id());
			Display.getDefault().asyncExec(() -> {
				if (!gui.isDisposed()) {
					gui.setModes(modes);
				}
			});
			return String.format(Locale.ROOT, "%d camera(s); %s: %d modes", cameras.size(), cameras.get(0).name(), modes.size());
		}, status -> gui.setStatus(status));
	}

	/** Reads the modes of a camera (after a new selection in the GUI). */
	public void modes(FfmpegCapture.Camera camera) {
		if (ffmpeg == null) {
			return;
		}
		gui.setBusy("Reading the modes of " + camera.name() + " ...");
		BackgroundJob.run("ffmpeg: the modes of the camera", () -> {
			List<FfmpegCapture.Mode> modes = readModes(camera.id());
			Display.getDefault().asyncExec(() -> {
				if (!gui.isDisposed()) {
					gui.setModes(modes);
				}
			});
			return String.format(Locale.ROOT, "%s: %d modes", camera.name(), modes.size());
		}, status -> gui.setStatus(status));
	}

	/* The modes of the last camera (used by the recording if it is the same camera) */
	private volatile List<FfmpegCapture.Mode> lastModes = List.of();
	private volatile String lastModesCamera;

	private List<FfmpegCapture.Mode> readModes(String camera) throws Exception {
		List<FfmpegCapture.Mode> modes = FfmpegCapture.modes(ffmpeg, camera);
		lastModes = modes;
		lastModesCamera = camera;
		return modes;
	}

	private static boolean isMac() {
		return System.getProperty("os.name").toLowerCase(Locale.ROOT).contains("mac");
	}

	/* ---------------- Open a video ---------------- */

	/** Opens a video (mp4, mov, mkv, avi, ...) as virtual stack decoded by ffmpeg. */
	public void openVideo(String choice, String path) {
		gui.setBusy("Opening " + new File(path).getName() + " ...");
		BackgroundJob.run("ffmpeg: open a video", () -> {
			if (ffmpeg == null) {
				ffmpeg = FfmpegCapture.findFfmpeg(choice, new java.util.ArrayList<>());
			}
			ImagePlus imp = FfmpegVirtualStack.open(ffmpeg, path);
			Display.getDefault().syncExec(imp::show);
			return String.format(Locale.ROOT, "Opened %s: %d frames, %d x %d at %.2f frames/s (virtual stack)", imp.getTitle(), imp.getStackSize(), imp.getWidth(),
					imp.getHeight(), imp.getCalibration().fps);
		}, status -> gui.setStatus(status));
	}

	/* ---------------- The recording ---------------- */

	public void start(String choice, Settings s) {
		if (process != null) {
			return;
		}
		stopped = false;
		gui.setRecording(true);
		BackgroundJob.run("ffmpeg camera recording", () -> record(choice, s), status -> {
			process = null;
			if (!gui.isDisposed()) {
				gui.setRecording(false);
				gui.setStatus(status);
			}
		});
	}

	/** Ends the recording: ffmpeg gets "q" and closes the file correctly. */
	public void stop() {
		stopped = true;
		Process p = process;
		if (p != null && p.isAlive()) {
			try {
				OutputStream in = p.getOutputStream();
				in.write('q');
				in.flush();
			} catch (IOException e) {
				p.destroy();
			}
		}
	}

	private String record(String choice, Settings s) throws Exception {
		if (ffmpeg == null) {
			ffmpeg = FfmpegCapture.findFfmpeg(choice, new java.util.ArrayList<>());
		}
		new File(s.folder()).mkdirs();
		String name = "camera_" + new SimpleDateFormat("yyyyMMdd_HHmmss").format(new Date()) + "." + FfmpegCapture.extension(s.container());
		String path = new File(s.folder(), name).getPath();
		/* The mode (the modes read by Detect, else read now) and the command of ffmpeg */
		List<FfmpegCapture.Mode> modes = s.camera().equals(lastModesCamera) ? lastModes : readModes(s.camera());
		FfmpegCapture.Chosen mode = FfmpegCapture.choose(modes, s.width(), s.height(), s.fps(), s.preferRate());
		String modeText = mode.text();
		double modeFps = Double.parseDouble(mode.fps());
		List<String> command = FfmpegCapture.command(ffmpeg, s.camera(), mode, s.seconds(), s.container(), path, s.quality(), s.bitrate());
		System.out.println("Recording " + modeText + ": " + String.join(" ", command));

		/* ffmpeg: the progress on stdout (key=value lines), the messages on stderr (the last lines are kept) */
		Process p = new ProcessBuilder(command).start();
		process = p;
		if (stopped) {
			stop();
		}
		Deque<String> messages = new ArrayDeque<>();
		Thread reader = new Thread(() -> {
			try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getErrorStream(), StandardCharsets.UTF_8))) {
				for (String line; (line = r.readLine()) != null;) {
					synchronized (messages) {
						messages.addLast(line);
						if (messages.size() > 200) {
							messages.removeFirst();
						}
					}
				}
			} catch (IOException e) {
				/* ffmpeg ended */
			}
		}, "ffmpeg messages");
		reader.setDaemon(true);
		reader.start();
		int frames = 0;
		double rate = 0, seconds = 0;
		long shown = 0;
		try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
			for (String line; (line = r.readLine()) != null;) {
				int eq = line.indexOf('=');
				if (eq < 0) {
					continue;
				}
				String key = line.substring(0, eq).trim(), value = line.substring(eq + 1).trim();
				try {
					switch (key) {
					case "frame" -> frames = Integer.parseInt(value);
					case "fps" -> rate = Double.parseDouble(value);
					case "out_time_us" -> seconds = Long.parseLong(value) / 1e6;
					default -> {
					}
					}
				} catch (NumberFormatException e) {
					/* "N/A" at the start */
				}
				if (System.currentTimeMillis() - shown > 200) {
					shown = System.currentTimeMillis();
					String text = String.format(Locale.ROOT, "Recording %s: %d frames, %.1f of %d s, %.1f frames/s", modeText, frames, seconds, s.seconds(), rate);
					Display.getDefault().asyncExec(() -> gui.setStatus(text));
				}
			}
		}
		/* ffmpeg ends after "q" (else it is ended) */
		if (!p.waitFor(15, java.util.concurrent.TimeUnit.SECONDS)) {
			p.destroyForcibly();
		}
		reader.join(5000);
		String log;
		synchronized (messages) {
			log = String.join("\n", messages);
		}
		File file = new File(path);
		if ((p.exitValue() != 0 && !stopped) || !file.isFile() || file.length() == 0) {
			System.out.println(log);
			FfmpegCapture.checkPermission(log);
			throw new IllegalStateException("ffmpeg could not record (its messages are in the console)");
		}
		double mb = file.length() / 1048576.0;
		String result = String.format(Locale.ROOT, "Recorded %d frames (%s), %.0f MB%s: %s", frames, modeText, mb, stopped ? ", stopped" : "", path);
		if (rate > 0 && rate < 0.9 * modeFps) {
			result += String.format(Locale.ROOT, " - %.1f frames/s: low light (longer exposure) or a slow disk/CPU", rate);
		}
		if (s.open()) {
			if (path.endsWith(".avi")) {
				ImagePlus imp = AVI_Reader.openVirtual(path);
				if (imp == null) {
					throw new IllegalStateException("ImageJ could not open " + path);
				}
				imp.setTitle(name);
				imp.setDimensions(1, 1, imp.getStackSize());
				Display.getDefault().syncExec(imp::show);
			} else {
				/* mp4: a virtual stack decoded by ffmpeg (only the frame shown) */
				ImagePlus imp = FfmpegVirtualStack.open(ffmpeg, path);
				Display.getDefault().syncExec(imp::show);
			}
		}
		return result;
	}
}
