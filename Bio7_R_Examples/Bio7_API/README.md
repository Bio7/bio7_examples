# The Bio7 API for R

Examples for the API of Bio7 in the embedded R: ImageJ images, macros and the
results table, the embedded Python and the Java API of Bio7, ImageJ and Java. The
functions are in the attached environment "bio7" (as the module `bio7` of the
embedded Python). `bio7_api()` prints an overview.

Start R in Bio7 (embedded R) and run the scripts in the R editor or with
`source()` in the console.

| Example | Shows |
|---|---|
| 01_ImageJ_Images.R | `bio7_image()`, matrix processing in R, `bio7_show_image()` |
| 02_ImageJ_Macros_and_Results.R | `bio7_ij_macro()`, `bio7_ij_run()`, `bio7_results_table()`, `bio7_roi()` |
| 03_R_and_Python.R | `bio7_to_python()`, `bio7_python()`: data frames, matrices, dicts |
| 04_Java_API.R | `J()`, `$new()`, methods and fields with `$`, collections, overlays |
| 05_Browser_and_HTML.R | `bio7_browse()`: an HTML report in the browser view |
| 06_3D_Plots.R | 3D plots (OpenGL) in the 3D view: scatter, surface with contours, 2D histogram bars, line, colored points with a wireframe, pie, HTML export (WebGL) |
| 07_3D_Dynamic_Plots.R | Dynamic 3D plots: an evolving histogram and growing line graphs updated in each step (`plot = p`), random walkers recorded as HTML animation (`bio7_plot3d_recorder()`), box plot, violin, area, radar, rose and treemap charts |
| 08_Progress_and_Jobs.R | The progress of R as Bio7 jobs: `bio7_progress()`, named tasks with `bio7_task()`, an unknown total, stopping a long calculation |
| 09_Views_and_Perspectives.R | Views and perspectives with the Java API (`Work$openPerspective`, `openView`, `activateView`, `closeView`), the label and icon of the Custom perspective, its panels filled with SWT widgets in the UI thread (`bio7_java_ui`: a text, an HTML report in a browser widget, a label updated by the script), a slider and a button which call R (`bio7_java_listen`) and an ImageJ image in its own view (`Work$showImageInPanel`); the ids of the perspectives, views and panels |
| 10_Widgets_and_Events.R | Widgets which call R (`bio7_java_listen`, `bio7_java_unlisten`): a histogram explorer in the Custom perspective with a combo, a slider, a spinner, a check box, a text (`Modify`, `DefaultSelection`) and buttons; a log of the events, the mouse and the keys on a canvas (`MouseDown`, `KeyDown`) |
| 11_Filters_and_Edges.R | Filters with matrix operations: Gaussian blur, Sobel gradient (magnitude, direction), Laplacian of Gaussian; compared with Gaussian Blur and Find Edges of ImageJ; the directions of the strong edges |
| 12_KMeans_Color_Segmentation.R | A color segmentation of an RGB image with `kmeans` in the Lab color space: a label image, the masks as stack, the image in the cluster colors (an RGB image from R: a raw array), the areas and the color plane |
| 13_PCA_of_Channels.R | `prcomp` of the R, G and B values of the pixels: the components as stack, the loadings, the explained variance and a decorrelation stretch |
| 14_Fourier_Filtering.R | The 2D Fourier transform (`fft` of a matrix): the power spectrum, low-, high- and band-pass filters, a notch filter which removes a periodic pattern, the radial power spectrum |
| 15_Thresholds_and_Objects.R | The thresholds of Otsu, the triangle and the mean computed in R and compared with ImageJ (`setAutoThreshold`, `getThreshold`); the objects labeled by ImageJ (Count Masks) and measured in R |
| 16_Stacks_Projections_Profiles.R | A stack made in R (moving cells): maximum, mean, standard deviation and time-of-maximum projections, the profile of a pixel over the slices, a line profile of ImageJ (`getProfile`), a kymograph |
| 17_Object_Clustering.R | The objects measured by the particle analyzer, clustered with PCA, k-means and a hierarchical clustering; the outlines colored by cluster in an overlay (Java API: `RoiManager`, `Overlay`) |
| 18_Texture_GLCM.R | The gray level co-occurrence matrix of tiles and the features of Haralick (contrast, homogeneity, energy, entropy, correlation) as maps; the tiles segmented by texture with k-means |
| 19_Distance_Map_Watershed.R | Touching cells: a distance map in R (chamfer) and of ImageJ (Distance Map), the watershed of ImageJ, the objects counted before and after, the cut lines |
| 20_Batch_Processing.R | Batch processing of TIFF files: open, segment and measure each file with ImageJ (`bio7_progress`), the results as data frame, an analysis of variance and Tukey's test of three treatments, a CSV file |
| 21_Pixel_Classification.R | A pixel classification with a logistic regression (`glm`) of filter features (blurs, difference of Gaussians, gradient, variance) under an uneven illumination; compared with a global threshold |
| 22_WindowBuilder_Panel.R | A panel designed with the WindowBuilder (`Bio7_Java_Examples/src/gui/windowbuilder/SamplePanel.java`) compiled with `bio7_java_source`, created in the Custom perspective; its widgets call R (`bio7_java_listen`): a histogram explorer |
| 23_WindowBuilder_Data_Entry.R | A window designed with the WindowBuilder (`DataEntryShell.java`): a form, buttons and a table which call R; the observations in a data frame, a cross table, a bar plot and a CSV file |
| 24_WindowBuilder_Bar_Canvas.R | A custom widget which paints in Java (`BarCanvas` in `BarChartPanel`, designed with the WindowBuilder): R computes the data (`setValues`, `setLabels`), a click selects the bar under the mouse (`getBarAt`), the arrow keys move the selection, an animation of 120 frames |
| 25_SWT_Widgets_and_Listeners.R | Many SWT widgets in a custom view (`CustomView`) with listeners (`bio7_java_listen`): texts, combo, spinner, date, buttons, check box, radio buttons in a group, toggle, list, scale, slider, progress bar, a table, a tree and a link on three tabs; an event log (as `33_SWT_Widgets_and_Listeners.py`) |
| 26_Custom_View_for_Beginners.R | For beginners, step by step with comments: a custom view (`CustomView`), all common SWT widgets in a grid layout of four columns (two label and widget pairs per row) and an R function for each widget (`bio7_java_listen`) which prints the event (as `34_Custom_View_for_Beginners.py`) |

## The functions

| Function | |
|---|---|
| `bio7_image(title = NULL)` | the current (or named) ImageJ image: matrix (height x width), stack array (slices, height, width), RGB array (height, width, 3) |
| `bio7_show_image(x, title, range)` | a matrix or array as ImageJ image (`range = c(min, max)` or `"auto"`) |
| `bio7_ij_macro(code, argument)` | an ImageJ macro (the value of its return statement) |
| `bio7_ij_macro_file(file, argument)` | an ImageJ macro file |
| `bio7_ij_run(command, options)` | an ImageJ command on the current image |
| `bio7_results_table()` | the ImageJ results table as data frame |
| `bio7_roi()` | the selection of the current image (`x`, `y`) |
| `bio7_browse(url)` | a URL or HTML file in the browser view |
| `bio7_progress(done, total = NULL, text = "")` | the progress of the running code: a job in the status bar and the Progress view, its stop button interrupts R (e.g., `bio7_progress(i, length(files), basename(f))` in a loop); `bio7_progress_end()` ends it |
| `bio7_task(text, total = NULL)` | a task with progress (a job of its own): `t$update()` for one step (`t$update(n, text)`), `t$done()` at the end |
| `bio7_python(code)` | Python code: the value of the last expression |
| `bio7_to_python(name, value)` | assigns an R value in Python |
| `J(class)` | a Java class: static methods and fields with `$`, `$new(...)` |
| `bio7_java_new(class, ...)` | a new Java object |
| `bio7_java_ui(x)` | the methods of a Java object or class in the UI thread |
| `bio7_java_source(file)` | compiles a Java source file (e.g., a panel designed with the WindowBuilder) with the compiler of Bio7: its class |
| `bio7_java_listen(widget, event, fun)` | calls `fun(e)` for an event of an SWT widget (e.g., `"Selection"`, `"Modify"`, `"MouseDown"`); returns the id of the listener |
| `bio7_java_unlisten(id)` | removes a listener |
| `is_java(x)` | `TRUE` for a Java object |
| `bio7_plot3d(..., title, xlab, ylab, zlab, log, xlim, ylim, zlim, aspect, legend, colorbar, font, html, show, plot, record)` | shows the layers as 3D plot in the 3D view (`log = "z"`, `html`: also as WebGL page); `plot = p` updates a shown plot (in each step, the camera is kept), `record = rec` adds a frame to a recorder |
| `bio7_scatter3d(x, y, z, label, color, size, values, colormap, alpha, drop_lines)` | points (`x` also a data frame or matrix with 3 columns; `values`: colored with the color map) |
| `bio7_line3d(x, y, z, label, color, alpha, filled)` | a line (`filled`: down to the floor) |
| `bio7_surface3d(x, y, z, label, colormap, color, alpha, mesh)` | a surface of the grid `z[i, j]` at `x[i]`, `y[j]` (a matrix as `outer(x, y, f)` or a function `f(x, y)`) |
| `bio7_wireframe3d(x, y, z, label, color, colormap, alpha, step)` | a wireframe of a grid |
| `bio7_bars3d(x, y, z, label, color, colormap, alpha, width)` | bars: `z` a vector (at the points) or a grid (e.g. a 2D histogram) |
| `bio7_contour3d(x, y, z, levels, on_floor, label, color, colormap, alpha)` | the contour lines of a grid |
| `bio7_pie3d(values, labels, colors, explode, height)` | a 3D pie chart (e.g. of a `table()`) |
| `bio7_plot3d_clear()` | removes the 3D plot |
| `bio7_histogram3d(x, names, bins, bin_width, density, colors)` | a histogram of values or of groups (a list or data frame: in the depth) |
| `bio7_linegraph3d(x, series, names, colors, markers, marker_size, fill)` | line graphs of series over `x` (a matrix with a series in each column, a data frame or a list) |
| `bio7_area3d(x, series, names, colors, stacked)` | an area chart of series over `x` |
| `bio7_boxplot3d(groups, names, colors, width, outliers)`, `bio7_violin3d(groups, names, colors, width, bandwidth, quartiles)` | box plots and violins of groups (a list, data frame or matrix) |
| `bio7_radar3d(series, axes, names, colors, max, rings)` | a radar chart (a matrix or data frame: a series in each row, an axis in each column) |
| `bio7_rose3d(values, sectors, classes, colors, area_proportional, height, gap)` | a rose chart (e.g. a wind rose; a matrix `[sector, class]` stacked) |
| `bio7_treemap3d(values, labels, colors, heights, show_values)` | a treemap (e.g. of a `table()`) |
| `bio7_plot3d_recorder(speed, loop, autoplay, max_frames)` | records plots (`bio7_plot3d(..., record = rec, show = FALSE)`) as animation |
| `bio7_plot3d_export(recorder, file, blender, open)` | the recording as HTML page (WebGL, Play/Pause, timeline), also for Blender |

Colors: R color names, `"#RRGGBB"` or numbers `0xRRGGBB`. Color maps: `"viridis"`,
`"rainbow"`, `"diverging"`, `"terrain"`, the name of an hcl palette of R (`hcl.pals()`,
e.g. `"Plasma"`) or a vector of colors.

Java arguments: an R number is converted to the parameter type (an integral number
also for `int`), a vector to an array, a character string to `String`. Java
arrays come back as vectors (row by row for 2-d arrays as matrix), Java objects
as proxies (`as.list()` for collections).
