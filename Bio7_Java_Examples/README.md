# Java examples

Bio7 compiles and runs the classes of this project (the packages in `src`).

| Package | Contents |
|---|---|
| `simulation` | The simulation API: grid, value grid, agent and geospatial models, 3D scenes, experiments, networks, agents on grids, the HTML export; plant ecology: `InvasivePlant` (a neobiota along a river), `PlantHabitats` (species and habitats by Ellenberg indicator values), `SenneGrassland` and `NurembergGrassland` (the dry acidic grasslands and heaths of the Senne and of the sand areas southwest of Nuremberg on a satellite image or a drawn map, the species by Ellenberg indicator values; `SenneGrassland3D` and `NurembergGrassland3D` on the WorldWind globe with 3D plants and trees), `ZoneOfInfluence` (plant competition); `Chemotaxis` (bacteria swim to drops of a nutrient with run and tumble: a continuous 2D model in ImageJ, compare chemotaxis with a random walk), `FishSchool` (a 2D swarm after Couzin et al. 2002: swarm, mill and parallel school by the zones of repulsion, alignment and attraction, a shark; fish as moving shapes on a single-colored image, the state as ImageJ overlays, an XY chart of the order parameters); 3D models of shapes: `ForestSuccession` (a gap model: birch, spruce and beech compete for light, the pioneer birch is replaced by spruce and beech, storms and felling open gaps), `MeadowBees` (honey bees scout, forage and recruit with the waggle dance to flower patches, flower constancy and pollination, flight tracks), `CoralReef` (corals, algae and grazing fish, bleaching by heat waves and fishing shift the reef to an algae reef, the phase plane shows the hysteresis); `GliderTown` (a flock of gliders flies along a route through a town of 3D models and shapes, the Java version of glider_town.py and glider_town.R); `simulation.api` explains all methods (with a README) |
| `models` | Models in the 2D and 3D view: Game of Life (`models.hashlife.HashLife`: HashLife as an infinite canvas in an SWTImageJ image: drag, zoom with the wheel, 1 to 2^40 generations per frame; 34 patterns (P/O): giant gliders (gliders made of gliders), big spaceships, guns, gun rows and fields, glider fleets, spaceship armadas, methuselah fields, infinite growth, soups; RLE files of LifeWiki; with explanations for beginners), DLA, forest fire, artificial life, predator and prey, swarms, iso surfaces; `models.imagej` (ImageJ plugins: cellular automata, fractals, flocking), `models.math`, `models.random` |
| `html` | Models as HTML pages and recordings |
| `imagej` | ImageJ plugins |
| `r` | Java and embedded R: models analysed in R, R in actions, plots to ImageJ; `r.gui` (GUIs with R) |
| `flow.models` | The Java models of the flows in Bio7_Flow_Examples/Models (harvest, predator-prey, metapopulation, sea turtle matrix, wildlife disease): each `main` sends its results to R |
| `python` | Java and embedded Python; `python.gui`, `python.camera`, `python.templatematching` (GUIs with Python and OpenCV) |
| `opengl` | The 3D view: drawing, camera, textures and models, plots (`opengl.plot3d`, `opengl.plotapi`), measurements, physics |
| `gui` | `gui.swt` (SWT and Nebula widgets, dashboards), `gui.windowbuilder` (also SamplePanel, DataEntryShell and BarChartPanel with the custom widget BarCanvas: designs used from R and Python, see the Bio7_API examples), `gui.shiny`, `gui.web` (WindowBuilder designs as Shiny and JavaScript apps in the folders `shiny` and `web`, see WindowBuilderApps.md) |
| `geo` | `geo.gdal` (raster and vector data, terrain, habitat models), `geo.worldwind` (the globe) |
| `workbench` | The Bio7 workbench: editor colors, progress in the console |
| `deeplearning`, `arduino`, `profiling` | Deep learning segmentation, an Arduino on the serial port, profiling |

The folder `data` contains the images, 3D models and geodata of the simulations.

**Renamed packages** (earlier versions): `modeling`, `modelling`, `modeling3d` → `models`;
`gui` → `gui.swt`; `webgui` → `gui.web`; `shinygui` → `gui.shiny`; `wbwidgets`, `wbgl` →
`gui.windowbuilder`; `gdal` → `geo.gdal`; `worldwind` → `geo.worldwind`;
`extra` → `workbench`
and `r`.

**Removed** (they used classes which Bio7 no longer has): `FlowExampleJavaModel` (a flow with an old discrete model), `r.knitr` (a knitr report of a model in a flow with the old R API), `modelling.random.RandomWalk`, `opengl.collada.ColladaModel`, `extra.ChangeFontColors` and the ImageJ plugin `Forest_Fire_`.
