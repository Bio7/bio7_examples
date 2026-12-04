package python.camera;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.eclipse.swt.SWT;
import org.eclipse.swt.events.SelectionAdapter;
import org.eclipse.swt.events.SelectionEvent;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Combo;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.DirectoryDialog;
import org.eclipse.swt.widgets.FileDialog;
import org.eclipse.swt.widgets.Group;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.MessageBox;
import org.eclipse.swt.widgets.Spinner;
import org.eclipse.swt.widgets.Table;
import org.eclipse.swt.widgets.TableColumn;
import org.eclipse.swt.widgets.TableItem;
import org.eclipse.swt.widgets.Text;

/*
 * The GUI of FfmpegRecorder (editable with the WindowBuilder).
 */
public class FfmpegRecorderGui extends Composite {

	private Combo comboFfmpeg;
	private Label lblFfmpegFound;
	private Button btnDetect;
	private Combo comboCamera;
	private Table tableModes;
	private Spinner spinnerWidth;
	private Spinner spinnerHeight;
	private Spinner spinnerFps;
	private Combo comboPrefer;
	private Spinner spinnerSeconds;
	private Combo comboContainer;
	private Spinner spinnerQuality;
	private Text textBitrate;
	private Text textFolder;
	private Button btnOpen;
	private Button btnStart;
	private Button btnStop;
	private Label lblStatus;

	private final List<FfmpegCapture.Camera> cameras = new ArrayList<>();
	private final List<FfmpegCapture.Mode> modes = new ArrayList<>();

	public FfmpegRecorderGui(Composite parent, FfmpegRecorder model, int style) {
		super(parent, style);
		setLayout(new GridLayout(1, false));

		/* ---------------- ffmpeg ---------------- */
		Group grpFfmpeg = new Group(this, SWT.NONE);
		grpFfmpeg.setText("ffmpeg");
		grpFfmpeg.setLayout(new GridLayout(4, false));
		grpFfmpeg.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false, 1, 1));

		Label lblFfmpeg = new Label(grpFfmpeg, SWT.NONE);
		lblFfmpeg.setText("ffmpeg:");

		comboFfmpeg = new Combo(grpFfmpeg, SWT.NONE);
		comboFfmpeg.setToolTipText("auto: the first installed ffmpeg which can read cameras (the PATH, Homebrew, winget)\nor the path of an ffmpeg (Browse...)");
		comboFfmpeg.setItems(new String[] { "auto" });
		comboFfmpeg.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false, 1, 1));
		comboFfmpeg.select(0);

		Button btnBrowseFfmpeg = new Button(grpFfmpeg, SWT.NONE);
		btnBrowseFfmpeg.addSelectionListener(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent e) {
				FileDialog fd = new FileDialog(getShell(), SWT.OPEN);
				fd.setText("Select ffmpeg");
				String f = fd.open();
				if (f != null) {
					comboFfmpeg.setText(f);
				}
			}
		});
		btnBrowseFfmpeg.setText("Browse...");

		btnDetect = new Button(grpFfmpeg, SWT.NONE);
		btnDetect.setToolTipText("Finds ffmpeg, the cameras and the modes of the camera (macOS: the camera is opened briefly)");
		btnDetect.addSelectionListener(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent e) {
				model.detect(comboFfmpeg.getText());
			}
		});
		btnDetect.setText("Detect");

		lblFfmpegFound = new Label(grpFfmpeg, SWT.WRAP);
		lblFfmpegFound.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false, 4, 1));
		lblFfmpegFound.setText("Detect: finds ffmpeg, the cameras and their modes (macOS: brew install ffmpeg, Windows: winget install ffmpeg).");

		/* ---------------- The camera and its modes ---------------- */
		Group grpCamera = new Group(this, SWT.NONE);
		grpCamera.setText("Camera");
		grpCamera.setLayout(new GridLayout(8, false));
		grpCamera.setLayoutData(new GridData(SWT.FILL, SWT.FILL, true, true, 1, 1));

		Label lblCamera = new Label(grpCamera, SWT.NONE);
		lblCamera.setText("Camera:");

		comboCamera = new Combo(grpCamera, SWT.READ_ONLY);
		comboCamera.addSelectionListener(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent e) {
				int i = comboCamera.getSelectionIndex();
				if (i >= 0 && i < cameras.size()) {
					model.modes(cameras.get(i));
				}
			}
		});
		comboCamera.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false, 7, 1));

		tableModes = new Table(grpCamera, SWT.BORDER | SWT.FULL_SELECTION | SWT.V_SCROLL);
		tableModes.setToolTipText("The modes of the camera: a click takes the size and the highest frame rate");
		tableModes.setHeaderVisible(true);
		tableModes.setLinesVisible(true);
		GridData gdModes = new GridData(SWT.FILL, SWT.FILL, true, true, 8, 1);
		gdModes.heightHint = 150;
		tableModes.setLayoutData(gdModes);
		tableModes.addSelectionListener(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent e) {
				int i = tableModes.getSelectionIndex();
				if (i >= 0 && i < modes.size()) {
					FfmpegCapture.Mode m = modes.get(i);
					spinnerWidth.setSelection(m.width());
					spinnerHeight.setSelection(m.height());
					if (!Double.isNaN(m.high())) {
						spinnerFps.setSelection((int) Math.round(m.high()));
					}
					rawWarning();
				}
			}
		});
		String[] columns = { "Format", "Width", "Height", "Pixels", "Frames/s" };
		int[] widths = { 110, 80, 80, 90, 130 };
		for (int i = 0; i < columns.length; i++) {
			TableColumn c = new TableColumn(tableModes, i == 0 ? SWT.LEFT : SWT.RIGHT);
			c.setText(columns[i]);
			c.setWidth(widths[i]);
		}

		Label lblSize = new Label(grpCamera, SWT.NONE);
		lblSize.setText("Size:");

		spinnerWidth = new Spinner(grpCamera, SWT.BORDER);
		spinnerWidth.setMaximum(8192);
		spinnerWidth.setMinimum(1);
		spinnerWidth.setIncrement(16);
		spinnerWidth.setSelection(3840);

		Label lblX = new Label(grpCamera, SWT.NONE);
		lblX.setText("x");

		spinnerHeight = new Spinner(grpCamera, SWT.BORDER);
		spinnerHeight.setMaximum(8192);
		spinnerHeight.setMinimum(1);
		spinnerHeight.setIncrement(16);
		spinnerHeight.setSelection(2160);

		Label lblFps = new Label(grpCamera, SWT.NONE);
		lblFps.setText("Frames/s:");

		spinnerFps = new Spinner(grpCamera, SWT.BORDER);
		spinnerFps.setMaximum(480);
		spinnerFps.setMinimum(1);
		spinnerFps.setSelection(30);

		Label lblPrefer = new Label(grpCamera, SWT.NONE);
		lblPrefer.setText("Prefer:");

		comboPrefer = new Combo(grpCamera, SWT.READ_ONLY);
		comboPrefer.setToolTipText("If the camera can't record the size at the frame rate: the size (a lower frame rate) or the frame rate (a smaller size)");
		comboPrefer.setItems(new String[] { "the size", "the frame rate" });
		comboPrefer.select(0);

		/* ---------------- The recording ---------------- */
		Group grpRecording = new Group(this, SWT.NONE);
		grpRecording.setText("Recording");
		grpRecording.setLayout(new GridLayout(6, false));
		grpRecording.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false, 1, 1));

		Label lblSeconds = new Label(grpRecording, SWT.NONE);
		lblSeconds.setText("Seconds:");

		spinnerSeconds = new Spinner(grpRecording, SWT.BORDER);
		spinnerSeconds.setMaximum(86400);
		spinnerSeconds.setMinimum(1);
		spinnerSeconds.setSelection(60);

		Label lblContainer = new Label(grpRecording, SWT.NONE);
		lblContainer.setText("File:");

		comboContainer = new Combo(grpRecording, SWT.READ_ONLY);
		comboContainer.setToolTipText("avi: Motion JPEG, opened directly in ImageJ (virtual stack); Windows, Linux: the MJPEG of the camera as it is\n"
				+ "mp4: much smaller (macOS: HEVC with the hardware encoder; Windows, Linux: H.264), opened as virtual stack decoded by ffmpeg\n"
				+ "raw: uncompressed images in an AVI (RGB 24-bit or 8-bit gray), no compression loss, opened directly in ImageJ;\n"
				+ "4K at 30 frames/s: about 750 MB/s (RGB) or 250 MB/s (8-bit gray): a fast SSD is needed (else frames are dropped)");
		comboContainer.setItems(new String[] { "avi (Motion JPEG, opens in ImageJ)", "mp4 (HEVC / H.264, small)", "raw RGB (uncompressed avi, very large)",
				"raw 8-bit gray (uncompressed avi, large)" });
		comboContainer.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false, 3, 1));
		comboContainer.select(0);
		comboContainer.addSelectionListener(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent e) {
				String warning = rawWarning();
				if (warning != null) {
					MessageBox box = new MessageBox(getShell(), SWT.ICON_WARNING | SWT.OK);
					box.setText("Uncompressed recording");
					box.setMessage(warning);
					box.open();
				}
			}
		});

		Label lblQuality = new Label(grpRecording, SWT.NONE);
		lblQuality.setText("JPEG quality:");

		spinnerQuality = new Spinner(grpRecording, SWT.BORDER);
		spinnerQuality.setToolTipText("avi, if the frames are encoded (macOS, or a camera without MJPEG): 2 (best) - 31");
		spinnerQuality.setMaximum(31);
		spinnerQuality.setMinimum(2);
		spinnerQuality.setSelection(3);

		Label lblBitrate = new Label(grpRecording, SWT.NONE);
		lblBitrate.setText("Bit rate:");

		textBitrate = new Text(grpRecording, SWT.BORDER);
		textBitrate.setToolTipText("mp4: the bit rate (4K: 40M - 100M)");
		textBitrate.setText("60M");
		GridData gdBitrate = new GridData(SWT.LEFT, SWT.CENTER, false, false, 3, 1);
		gdBitrate.widthHint = 70;
		textBitrate.setLayoutData(gdBitrate);

		Label lblFolder = new Label(grpRecording, SWT.NONE);
		lblFolder.setText("Folder:");

		textFolder = new Text(grpRecording, SWT.BORDER);
		textFolder.setText(FfmpegRecorder.defaultFolder());
		textFolder.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false, 4, 1));

		Button btnFolder = new Button(grpRecording, SWT.NONE);
		btnFolder.addSelectionListener(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent e) {
				DirectoryDialog dd = new DirectoryDialog(getShell());
				dd.setFilterPath(textFolder.getText());
				String d = dd.open();
				if (d != null) {
					textFolder.setText(d);
				}
			}
		});
		btnFolder.setText("Browse...");

		btnOpen = new Button(grpRecording, SWT.CHECK);
		btnOpen.setSelection(true);
		btnOpen.setLayoutData(new GridData(SWT.LEFT, SWT.CENTER, false, false, 6, 1));
		btnOpen.setText("Open the recording in ImageJ (virtual stack)");

		/* ---------------- Start, stop, status ---------------- */
		Composite compositeButtons = new Composite(this, SWT.NONE);
		compositeButtons.setLayout(new GridLayout(3, false));

		btnStart = new Button(compositeButtons, SWT.NONE);
		btnStart.addSelectionListener(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent e) {
				int i = comboCamera.getSelectionIndex();
				if (i < 0 || i >= cameras.size()) {
					setStatus("Detect the cameras first (and select one).");
					return;
				}
				model.start(comboFfmpeg.getText(), new FfmpegRecorder.Settings(cameras.get(i).id(), spinnerWidth.getSelection(), spinnerHeight.getSelection(),
						spinnerFps.getSelection(), comboPrefer.getSelectionIndex() == 1, spinnerSeconds.getSelection(),
						new String[] { "avi", "mp4", "raw", "raw8" }[Math.max(0, comboContainer.getSelectionIndex())], spinnerQuality.getSelection(), textBitrate.getText().trim(),
						textFolder.getText().trim(), btnOpen.getSelection()));
			}
		});
		btnStart.setText("Start recording");

		btnStop = new Button(compositeButtons, SWT.NONE);
		btnStop.addSelectionListener(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent e) {
				model.stop();
			}
		});
		btnStop.setEnabled(false);
		btnStop.setText("Stop");

		Button btnOpenVideo = new Button(compositeButtons, SWT.NONE);
		btnOpenVideo.setToolTipText("Opens a video (mp4, mov, mkv, avi) as virtual stack: ffmpeg decodes only the frame shown");
		btnOpenVideo.addSelectionListener(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent e) {
				FileDialog fd = new FileDialog(getShell(), SWT.OPEN);
				fd.setText("Open a video");
				fd.setFilterPath(textFolder.getText());
				fd.setFilterExtensions(new String[] { "*.mp4;*.mov;*.m4v;*.mkv;*.avi;*.webm", "*.*" });
				String f = fd.open();
				if (f != null) {
					model.openVideo(comboFfmpeg.getText(), f);
				}
			}
		});
		btnOpenVideo.setText("Open video...");

		lblStatus = new Label(this, SWT.WRAP);
		lblStatus.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false, 1, 1));
		lblStatus.setText("Detect, select a camera and a mode, start the recording (macOS: allow Bio7 to use the camera).");
	}

	/**
	 * The warning for an uncompressed recording (raw RGB, raw 8-bit gray) with the
	 * data rate of the current size and frame rate, also shown in the status line;
	 * null for the compressed files.
	 */
	private String rawWarning() {
		int i = comboContainer.getSelectionIndex();
		if (i < 2) {
			return null;
		}
		int bytes = i == 2 ? 3 : 1;
		double mbs = (double) spinnerWidth.getSelection() * spinnerHeight.getSelection() * bytes * spinnerFps.getSelection() / 1e6;
		String rate = String.format(Locale.ROOT, "%d x %d at %d frames/s: about %.0f MB/s, %.1f GB per minute.", spinnerWidth.getSelection(),
				spinnerHeight.getSelection(), spinnerFps.getSelection(), mbs, mbs * 60 / 1000);
		StringBuilder b = new StringBuilder("Uncompressed images: very large files. ").append(rate)
				.append("\nThe disk must write this fast (a fast SSD), else ffmpeg drops frames (the frames/s of the status line).");
		boolean mac = FfmpegCapture.SYSTEM.equals("Darwin");
		boolean mjpeg = modes.isEmpty() || modes.stream().anyMatch(m -> m.format().equals("mjpeg"));
		if (!mac && mjpeg) {
			b.append("\n\nWindows, Linux: no gain in image quality. The camera sends MJPEG (large sizes at high frame rates "
					+ "come compressed through USB): \"avi (Motion JPEG)\" stores these frames as they are, raw only decodes "
					+ "them and stores them much larger. Use raw only for a camera without MJPEG.");
		} else if (mac) {
			b.append("\n\nmacOS: the frames come decoded from macOS; raw stores them without the JPEG compression of \"avi\".");
		}
		setStatus("Warning: uncompressed, " + rate + (!mac && mjpeg ? " No gain with an MJPEG camera (Windows, Linux)." : ""));
		return b.toString();
	}

	/** The found ffmpeg and the skipped ones (without camera input). */
	public void setFfmpeg(String path, List<String> skipped) {
		StringBuilder b = new StringBuilder("Found: ").append(path);
		for (String s : skipped) {
			b.append("\nSkipped (no camera input): ").append(s);
		}
		lblFfmpegFound.setText(b.toString());
		layout(true, true);
	}

	public void setCameras(List<FfmpegCapture.Camera> list) {
		cameras.clear();
		cameras.addAll(list);
		comboCamera.removeAll();
		for (FfmpegCapture.Camera c : list) {
			comboCamera.add(c.id().equals(c.name()) ? c.name() : c.name() + " (" + c.id() + ")");
		}
		if (!list.isEmpty()) {
			comboCamera.select(0);
		}
		setModes(List.of());
	}

	public void setModes(List<FfmpegCapture.Mode> list) {
		modes.clear();
		modes.addAll(list);
		tableModes.removeAll();
		for (FfmpegCapture.Mode m : list) {
			TableItem item = new TableItem(tableModes, SWT.NONE);
			String rates = Double.isNaN(m.high()) ? "?" : m.low() == m.high() ? fps(m.high()) : fps(m.low()) + " - " + fps(m.high());
			item.setText(new String[] { m.format(), String.valueOf(m.width()), String.valueOf(m.height()),
					String.format(Locale.ROOT, "%.1f MP", m.width() * m.height() / 1e6), rates });
		}
	}

	private static String fps(double v) {
		return Math.abs(v - Math.round(v)) < 0.01 ? String.valueOf(Math.round(v)) : String.format(Locale.ROOT, "%.2f", v);
	}

	public void setBusy(String text) {
		setStatus(text);
	}

	public void setRecording(boolean recording) {
		if (isDisposed()) {
			return;
		}
		btnStart.setEnabled(!recording);
		btnDetect.setEnabled(!recording);
		btnStop.setEnabled(recording);
		if (recording) {
			lblStatus.setText("Opening the camera ...");
		}
	}

	public void setStatus(String text) {
		if (!isDisposed()) {
			lblStatus.setText(text);
			layout(true, true);
		}
	}
}
