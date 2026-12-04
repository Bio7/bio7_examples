package python.camera;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import ij.ImagePlus;
import ij.VirtualStack;
import ij.process.ColorProcessor;
import ij.process.ImageProcessor;

/*
 * A video (mp4, mov, mkv, avi: any format of ffmpeg) as virtual stack in
 * ImageJ: ffmpeg decodes only the frame shown (and keeps a few in a cache), so
 * long 4K recordings need no memory for all frames. The number of frames is
 * counted by ffmpeg without decoding (fast). Browsing a compressed video
 * (HEVC, H.264) decodes from the previous key frame: a frame can take a moment.
 *
 *   ImagePlus imp = FfmpegVirtualStack.open(ffmpeg, "/path/video.mp4");
 *   imp.show();
 */
public class FfmpegVirtualStack extends VirtualStack {

	private static final int CACHE = 8;

	private final String ffmpeg;
	private final String path;
	private final int width, height, frames;
	private final double fps;
	private final Map<Integer, int[]> cache = new LinkedHashMap<>(CACHE, 0.75f, true) {
		private static final long serialVersionUID = 1L;

		@Override
		protected boolean removeEldestEntry(Map.Entry<Integer, int[]> eldest) {
			return size() > CACHE;
		}
	};

	/** Opens the video as virtual stack (an ImagePlus with frames, the frame rate in its calibration). */
	public static ImagePlus open(String ffmpeg, String path) throws IOException, InterruptedException {
		FfmpegVirtualStack stack = new FfmpegVirtualStack(ffmpeg, path);
		ImagePlus imp = new ImagePlus(new File(path).getName(), stack);
		imp.setDimensions(1, 1, stack.getSize());   // the slices are frames (time)
		imp.getCalibration().fps = stack.fps;
		imp.getCalibration().frameInterval = 1 / stack.fps;
		imp.getCalibration().setTimeUnit("s");
		return imp;
	}

	public FfmpegVirtualStack(String ffmpeg, String path) throws IOException, InterruptedException {
		super();
		this.ffmpeg = ffmpeg;
		this.path = path;
		/* The size and frame rate of the video stream: "Stream #0:0...: Video: hevc ..., 3840x2160 ..., 30 fps," */
		String info = FfmpegCapture.run(ffmpeg, "-i", path);
		Matcher m = Pattern.compile("Stream #\\S+.*?Video: .*?(\\d{2,5})x(\\d{2,5}).*?(?:([\\d.]+) fps|([\\d.]+) tbr)").matcher(info);
		if (!m.find()) {
			throw new IOException("ffmpeg found no video in " + path + ":\n" + info);
		}
		width = Integer.parseInt(m.group(1));
		height = Integer.parseInt(m.group(2));
		fps = Double.parseDouble(m.group(3) != null ? m.group(3) : m.group(4));
		/* The number of frames: the packets of the stream are copied, not decoded (fast) */
		String count = FfmpegCapture.run(ffmpeg, "-i", path, "-map", "0:v:0", "-c", "copy", "-f", "null", "-");
		Matcher f = Pattern.compile("frame=\\s*(\\d+)").matcher(count);
		int n = 0;
		while (f.find()) {
			n = Integer.parseInt(f.group(1));
		}
		if (n == 0) {
			Matcher d = Pattern.compile("Duration: (\\d+):(\\d+):([\\d.]+)").matcher(info);
			if (d.find()) {
				n = (int) Math.round((Integer.parseInt(d.group(1)) * 3600 + Integer.parseInt(d.group(2)) * 60 + Double.parseDouble(d.group(3))) * fps);
			}
		}
		frames = Math.max(n, 1);
	}

	public double getFrameRate() {
		return fps;
	}

	@Override
	public int getSize() {
		return frames;
	}

	@Override
	public int getWidth() {
		return width;
	}

	@Override
	public int getHeight() {
		return height;
	}

	@Override
	public int getBitDepth() {
		return 24;
	}

	@Override
	public String getSliceLabel(int n) {
		return String.format(Locale.ROOT, "%d (%.3f s)", n, (n - 1) / fps);
	}

	@Override
	public ImageProcessor getProcessor(int n) {
		int[] pixels;
		synchronized (cache) {
			pixels = cache.get(n);
		}
		if (pixels == null) {
			try {
				pixels = decode(n);
			} catch (IOException | InterruptedException e) {
				ij.IJ.log("ffmpeg: frame " + n + " of " + path + ": " + e.getMessage());
				pixels = new int[width * height];
			}
			synchronized (cache) {
				cache.put(n, pixels);
			}
		}
		return new ColorProcessor(width, height, pixels.clone());
	}

	@Override
	public Object getPixels(int n) {
		return getProcessor(n).getPixels();
	}

	@Override
	public void setPixels(Object pixels, int n) {
		/* read only: the frames come from the video */
	}

	/* Frame n (1 - frames): ffmpeg seeks to the time of the frame and writes it as RGB to stdout */
	private int[] decode(int n) throws IOException, InterruptedException {
		/* A quarter frame before its time: ffmpeg returns the first frame at or after the time */
		double t = Math.max(0, (n - 1 - 0.25) / fps);
		List<String> cmd = List.of(ffmpeg, "-hide_banner", "-loglevel", "error", "-ss", String.format(Locale.ROOT, "%.6f", t), "-i", path, "-map", "0:v:0", "-frames:v", "1",
				"-f", "rawvideo", "-pix_fmt", "rgb24", "-");
		Process p = new ProcessBuilder(cmd).redirectError(ProcessBuilder.Redirect.DISCARD).start();
		p.getOutputStream().close();
		byte[] rgb;
		try (InputStream in = p.getInputStream()) {
			rgb = in.readNBytes(width * height * 3);
		}
		p.waitFor();
		int[] pixels = new int[width * height];
		for (int i = 0, j = 0; i < pixels.length && j + 2 < rgb.length; i++, j += 3) {
			pixels[i] = 0xff000000 | (rgb[j] & 0xff) << 16 | (rgb[j + 1] & 0xff) << 8 | (rgb[j + 2] & 0xff);
		}
		return pixels;
	}
}
