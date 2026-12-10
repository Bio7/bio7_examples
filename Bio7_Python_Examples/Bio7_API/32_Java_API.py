# The Java API of Bio7, ImageJ and Java from Python (bio7.java): classes, static
# methods and fields, objects and their methods, numpy arrays and Java arrays,
# collections, the Java standard library and the Bio7 API. Java objects are
# proxies in Python; numbers, strings, lists and arrays are converted.
# (The Python counterpart of Bio7_R_Examples/Bio7_API/04_Java_API.R.)
#
#   from bio7 import java
#   IJ = java.ij.IJ                        # a Java class (also java.type("ij.IJ"))
#   imp = IJ.getImage()                    # static methods; a Java object (proxy)
#   imp.getTitle()                         # methods of objects
#   roi = java.ij.gui.OvalRoi(10, 10, 50, 50)   # constructors: call the class
#   list(collection)                       # the elements of a Java collection
#   java.ui(obj).method()                  # in the UI thread (SWT widgets)
#
# Requires: numpy

import math
import numpy as np
from bio7 import java

IJ = java.ij.IJ

# A new ImageJ image from numpy values (FloatProcessor: width, height, pixels row by row)
w, h = 300, 200
yy, xx = np.mgrid[1:h + 1, 1:w + 1]
z = np.sin(xx / 20) * np.cos(yy / 15) * 100
fp = java.ij.process.FloatProcessor(w, h, z.ravel())       # FloatProcessor(int, int, double[])
imp = java.ij.ImagePlus("Waves (from Python)", fp)
imp.show()
print("Created:", imp.getTitle(), imp.getWidth(), "x", imp.getHeight())

# The pixels back to Python: a Java array as numpy array (row by row) -> 2-d array
px = imp.getProcessor().getPixels()                         # float[] -> float32
m = px.reshape(h, w)
print("Pixels in numpy:", m.dtype, m.shape, "| max difference to z: %.1e" % np.abs(m - z).max())

# The statistics of ImageJ: the measurements are public fields
st = imp.getStatistics()
print("ImageJ statistics: mean %.3f  min %.3f  max %.3f" % (st.mean, st.min, st.max))

# A selection (ROI) and an overlay with Java objects
roi = java.ij.gui.OvalRoi(100, 50, 100, 100)
imp.setRoi(roi)
print("Mean in the oval: %.3f" % imp.getStatistics().mean)
Color = java.java.awt.Color                                 # static fields: Color.ORANGE
overlay = java.ij.gui.Overlay()
for i in range(5):
    r = java.ij.gui.Roi(10 + i * 55, 10, 45, 30)
    r.setStrokeColor(Color.ORANGE)
    overlay.add(r)
imp.setOverlay(overlay)
imp.updateAndDraw()

# The Java standard library: collections, maps, dates, strings
lst = java.java.util.ArrayList()
for s in ("Bio7", "Python", "ImageJ"):
    lst.add(s)
print("Java list:", list(lst), "| len:", len(lst), "| lst[1]:", lst[1])
counts = java.java.util.TreeMap({"cells": 42, "nuclei": 40, "vesicles": 117})   # a dict as Map
print("Java map:", {k: counts.get(k) for k in counts})       # iterating a Map gives its keys
print("In 30 days:", java.java.time.LocalDate.now().plusDays(30).toString())
# Varargs and a Java object as argument: the format without the locale of the system
print(java.java.lang.String.format(java.java.util.Locale.ROOT, "%.3f", math.pi))

# Java exceptions are Python exceptions
try:
    java.java.lang.Integer.parseInt("not a number")
except Exception as e:
    print("Java exception:", type(e).__name__, "-", str(e).splitlines()[0])

# The Bio7 API: paths, the operating system, the main window
FileRoot = java.com.eco.bio7.batch.FileRoot
Bio7Dialog = java.com.eco.bio7.batch.Bio7Dialog
Work = java.com.eco.bio7.collection.Work
print("Workspace:", FileRoot.getWorkspacePath())
print("Operating system:", Bio7Dialog.getOS(), "| main toolbar visible:", Work.isMainToolbarVisible())

# The methods and fields of an object (as the completion after the dot)
print([n for n in dir(imp) if n.startswith("get")][:20])
print("A Java object:", java.is_java(imp), "| a Python value:", java.is_java(imp.getTitle()))

# A message dialog of Bio7 (it waits until it is closed)
Bio7Dialog.message("Created '%s' from Python (%d x %d)." % (imp.getTitle(), w, h))
