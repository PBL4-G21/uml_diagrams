# PBL4 G2-1 – UML Diagrams

UML diagrams of the **PBL4 G2-1 two-projector alpha blending** program: class diagrams, a use case diagram, an activity diagram, a communication diagram and a deployment diagram.

The program drives two projectors that light one flat screen and overlap in the middle. It builds a blending mask for each projector so the overlap strip has the same brightness as the rest of the image. This repository describes the program's classes, what the operator does with it, how an image goes from the file to the projectors, which objects call each other, and which software runs on which machine.

The diagrams are not drawn by hand. They are **generated** from text files with the astah API, so the drawings always match the descriptions and can be rebuilt at any time with one command.

## Contents

- [Files](#files)
- [How to build the diagrams](#how-to-build-the-diagrams)
- [How the diagrams are made](#how-the-diagrams-are-made)
- [Class diagrams](#class-diagrams)
- [Use case, activity, communication and deployment diagrams](#use-case-activity-communication-and-deployment-diagrams)
- [How to read the notation](#how-to-read-the-notation)
- [Classes and their roles](#classes-and-their-roles)
- [Generating Python code with M+](#generating-python-code-with-m)
- [Changing the diagrams](#changing-the-diagrams)

## Files

| File | What it is |
| --- | --- |
| `model.txt` | **What** is drawn: every class with its attributes and operations, and the relations between classes |
| `layout.txt` | **Where** it is drawn: one block per diagram, the position of every box and the bend points of every line |
| `usecase.txt` | The use case diagram: actor, use cases, includes and extends |
| `activity.txt` | The activity diagram: actions, decisions, fork and join, flows |
| `communication.txt` | The communication diagram: objects, links and numbered messages |
| `deployment.txt` | The deployment diagram: machines, software and files, connections |
| `BuildClassDiagrams.java` | Reads `model.txt` and `layout.txt` and creates the astah project with the class diagrams |
| `BuildOtherDiagrams.java` | Opens that project and adds the use case, activity, communication and deployment diagrams |
| `build.sh` | Runs both Java programs and exports one PNG per diagram |
| `PBL4_G2_UMLDiagram.asta` | Generated astah project with all diagrams (open it in astah) |
| `Class_Overview.png`, `Class_Geometry.png`, `Class_AppOutput.png` | Generated pictures of the three class diagrams |
| `UseCase.png`, `Activity_ShowBlendedImage.png`, `Communication_PrepareAndShow.png`, `Deployment.png` | Generated pictures of the other diagrams |

## How to build the diagrams

Requirements:

- macOS
- astah professional, installed in `/Applications`
- Java 17 or newer (`java -version`)

Run in this folder:

```bash
sh build.sh
```

The script:

1. checks that astah and Java are installed,
2. runs `BuildClassDiagrams.java` with the astah API, which creates `PBL4_G2_UMLDiagram.asta` with the class diagrams,
3. runs `BuildOtherDiagrams.java`, which opens the same file and adds the use case, activity, communication and deployment diagrams,
4. exports every diagram as a PNG with astah's command-line tool.

While it runs, it prints the real position and size of every box, for example:

```
== Class_Overview
  main_py            x   900 -  1060   y    40 -    77
  BlendingApp        x   900 -  1060   y   160 -   192
  ...
done
```

These numbers help when boxes or lines in `layout.txt` need to be moved. If astah cannot draw a line with the given bend points, the build does not stop: the line is drawn straight and a `WARNING` with the line number in `layout.txt` is printed.

## How the diagrams are made

```
first version of our code ──(read and written down)──► model.txt ─┐
                                                                   ├─► BuildClassDiagrams.java ─► .asta ─┬─► PNG (astah-command)
                              (box positions, lines) ─► layout.txt ┘        (astah API)                  └─► M+ ─► Python skeleton (pbl4_g2/)
```

1. **model.txt was written from the first version of the code.** Every class was read, and its attributes (with their starting values) and operations (with parameter and return types) were listed. Each attribute has a starting value and each class has `__init__`. The code in `image_blending_pbl4` is now generated from this model with M+ (see [Generating Python code with M+](#generating-python-code-with-m)), so the model is the starting point and the code follows it.
2. **Functions outside classes** (for example `save_mask()` in `pbl4_g2/blending_app.py`) have no class in Python. They are drawn as boxes with the stereotype `<<module>>`, named after their file: `main_py`, `blending_app_py`, `projector_py`, `image_splitter_py`.
3. **Relations were taken from how the code uses other classes**: an object kept in an attribute is an association, a subclass is a generalization, an object made inside a method is a `<<create>>` dependency, and a call to a static method or module function is a `<<use>>` dependency.
4. **layout.txt places the boxes and routes the lines.** All lines are drawn with right angles, and the routes were adjusted so that lines do not cross each other or run through other boxes. Where several lines meet one class, each one enters from its own side or point.
5. **BuildClassDiagrams.java** creates the classes first (so every class can be used as a type), then the members and relations, then each diagram. It computes where each line meets a box from the bend points, so `layout.txt` only lists the corners.
6. **build.sh** saves the project and exports the pictures.

## Class diagrams

### 1. Class_Overview – the whole program

![Class_Overview](Class_Overview.png)

Every class, with names only, and the main relations between them. It shows the structure of the program at one glance:

- `main_py` (the `main()` function in `main.py`) creates **BlendingApp**, the application object.
- **BlendingApp** keeps one **Configurator** and two **Projector** objects, and creates the calculation objects (**MaskGenerator**, **ImageSplitter**, **ScreenSimulator**) and the output objects (**ImageOutput**, **PatternOutput**, **TunerOutput**) when a command needs them.
- Everything on the calculation side uses **Projector**, the model of one projector.
- The three output classes are subclasses of **ProjectorOutput**.

### 2. Class_Geometry – the calculation

![Class_Geometry](Class_Geometry.png)

The classes that turn one source image into two blended projector images, with all attributes and operations (`configurator.py`, `projector.py`, `mask_generator.py`, `image_splitter.py`, `screen_simulator.py` in `pbl4_g2/`).

- **Configurator** reads `config.json`, rebuilds both projectors from the measured room values and creates the **Projector** objects.
- **Projector** is the centre of the calculation: a pinhole model of one projector. It converts a pixel to a point on the screen (forward ray tracing) and a screen point back to a pixel (inverse ray tracing). The ray–plane intersection it uses is the function `intersect_ray_plane()` in `projector_py`.
- **MaskGenerator** builds the blending masks: Type A (1 / number of projectors, with steps), Type B (smooth linear ramp) and the quick masks from a measured overlap in pixels.
- **ImageSplitter** cuts the source image into the part each projector shows.
- **ScreenSimulator** adds the light of both projectors to predict what the screen looks like, for the before/after preview.

### 3. Class_AppOutput – the application and the projector output

![Class_AppOutput](Class_AppOutput.png)

The program's entry point and everything shown full screen, with all attributes and operations (`main.py`, and `blending_app.py`, `projector_output.py`, `image_output.py`, `pattern_output.py`, `tuner_output.py` in `pbl4_g2/`).

- **main_py** holds `main()`, `build_parser()` and the default image path `ORIGINAL`. `main()` creates **BlendingApp**, which has one operation per command: `prepare`, `pattern`, `tune`, `show`.
- **BlendingApp** uses `save_mask()` from **blending_app_py** (its own file) to write the masks, and `apply_mask()` from **image_splitter_py** to multiply each image by its mask.
- **ProjectorOutput** is the abstract parent class (name and `run()` in *italics*). It owns the full-screen window on one projector: open, show a frame, wait for a key, close. `run()` is abstract, so each child class decides what to show:
  - **ImageOutput** – the final blended image,
  - **PatternOutput** – the ruler pattern for measuring the overlap,
  - **TunerOutput** – live sliders for the overlap and gamma; it uses **MaskGenerator** to recompute the mask while the sliders move.

## Use case, activity, communication and deployment diagrams

These four diagrams are made by `BuildOtherDiagrams.java` from `usecase.txt`, `activity.txt`, `communication.txt` and `deployment.txt`, in the same way as the class diagrams: each text file lists the elements with their positions, and the program draws them.

### UseCase – what the operator does with the system

![UseCase](UseCase.png)

The **Operator** is the only actor. The box is the whole multi-projector blending system (one laptop per projector). The use cases follow the steps in the room:

- **Show the ruler pattern on each projector** (`pattern`) – to line up the projectors and read the overlap in pixels.
- **Enter the room measurements in config.json** – resolution, distance between the lenses, image width, distance to the screen, and the overlap.
- **Prepare the blended images** (`prepare`). It always includes four steps: **Split the image**, **Build the blending masks**, **Apply the masks** and **Make the before/after preview**.
- **Show the image full screen on each projector** (`show`) – the original image (with the bright band) or the blended one.
- **Fine-tune overlap and gamma** (`tune`) – an `<<extend>>` of showing the image: it is only needed when a bright or dark band is still visible.

### Activity_ShowBlendedImage – from the image file to the projectors

![Activity_ShowBlendedImage](Activity_ShowBlendedImage.png)

The whole job in the room, from cabling to the finished picture. The two boxes are the two laptops: they work in parallel and are not connected, so each one does its own steps.

1. Connect each projector to its laptop as an extended display.
2. **Fork:** each laptop shows its ruler (`pattern --side left` in red, `pattern --side right` in blue). **Join** when both are on the screen.
3. Measure the room and read the overlap from the rulers, and enter both in `config.json` on each laptop.
4. **Fork:** each laptop runs `prepare` and then `show` for its own side: load `config.json` and the image (stop if the image cannot be read), split the image by the overlap, build the masks, apply them and save the images, and show its blended half full screen.
5. **Join**, then look at the screen. If a bright or dark band is still visible, fine-tune the overlap and gamma (`tune`), copy the values to the other laptop, and go back to step 4. Otherwise the job is done.

The note explains the two ways of splitting and masking: with the overlap in pixels measured in the room (`overlap_px` in `config.json`), or with ray tracing through the Projector model (`--geometry`).

### Communication_PrepareAndShow – which objects call each other

![Communication_PrepareAndShow](Communication_PrepareAndShow.png)

What happens inside one laptop when it runs `prepare` (measured mode) and then `show`. The numbers give the order of the calls; `1.x` are the calls made while doing call `1`.

1. `main()` calls **app : BlendingApp** `prepare(image_path)`.
   - 1.1 app reads `gamma()`, `overlap_px()` and `resolution()` from **config : Configurator**.
   - 1.2 app asks **MaskGenerator** for the masks (`from_overlap_pixels`, a static method).
   - 1.3 app asks **ImageSplitter** to cut the image (`split_by_overlap`, a static method).
   - 1.4 app multiplies each part by its mask with `apply_mask()` from **image_splitter_py**.
   - 1.5 app asks **ScreenSimulator** for the before/after previews (`render_measured`).
2. `main()` calls app `show(side, offset_x)`.
   - 2.1 app creates **out : ImageOutput** for its side, and 2.2 calls `run()`, which opens the window, shows the image, waits for a key and closes the window.

Both laptops run the same calls, the left one with `side = left` and the right one with `side = right`. astah's API has no editor for communication diagrams, so this diagram is drawn with objects (instance specifications), links and text labels for the messages.

### Deployment – which software runs on which machine

![Deployment](Deployment.png)

- **MacBook A (left)** and **MacBook B (right)** (`<<device>>`) each run the same software: **Python 3 with opencv-python and numpy** (`<<executionEnvironment>>`) with the program: `main.py` and the `pbl4_g2/` package (one file per class, generated with M+). Each laptop also has its own `config.json` with the same values and an `images/` folder.
- Each laptop is connected to **its projector** with a video cable as an extended display. MacBook A runs the `--side left` commands, MacBook B the `--side right` commands.
- Both projectors light the **screen**, where the two images overlap in the middle.
- The laptops are **not connected to each other**: the same `config.json` values are entered on both.

The astah API has no editor for deployment diagrams, so this diagram is drawn on a class diagram with nodes (`<<device>>`, `<<executionEnvironment>>`) and artifacts.

## How to read the notation

| Drawing | Meaning | Example |
| --- | --- | --- |
| Solid line with an open arrow, role name and number | **Association**: the class keeps the other object in an attribute | BlendingApp `+ projectors` `2` Projector |
| Solid line with a hollow triangle | **Generalization** (inheritance): the class is a subclass | ImageOutput → ProjectorOutput |
| Dashed arrow `<<create>>` | **Dependency**: the class makes an object of the other class inside a method | BlendingApp → MaskGenerator |
| Dashed arrow `<<use>>` | **Dependency**: the class calls the other one (a static method or a function) | TunerOutput → MaskGenerator |
| `1`, `2`, `1..*`, `2..*` | **Multiplicity**: how many objects are at that end | MaskGenerator needs at least two projectors (`2..*`) |
| `+` / `-` | public / private (Python names that start with `_`; drawn without the `_`, see M+ below) | `- focal : float` |
| Underlined member | static (class-level) attribute or operation | `+ from_overlap_pixels(...)` |
| *Italic* name | abstract class or abstract operation | *ProjectorOutput*, *run()* |
| `<<module>>` | functions of a Python file that are not inside a class | `main_py` |

## Classes and their roles

| Source file | Class | Role |
| --- | --- | --- |
| `main.py` | `main_py` (module) | `main()`, the command-line parser, the default image path |
| `pbl4_g2/blending_app.py` | `BlendingApp` | The application: one method per command (`prepare`, `pattern`, `tune`, `show`) |
| `pbl4_g2/blending_app.py` | `blending_app_py` (module) | `save_mask()` |
| `pbl4_g2/configurator.py` | `Configurator` | Reads and writes `config.json`, rebuilds and creates the projectors, saves tuning results |
| `pbl4_g2/projector.py` | `Projector` | Pinhole model of one projector, forward and inverse ray tracing, lit area on the screen |
| `pbl4_g2/projector.py` | `projector_py` (module) | `intersect_ray_plane()` |
| `pbl4_g2/mask_generator.py` | `MaskGenerator` | Type A and Type B masks, masks from a measured overlap, gamma correction |
| `pbl4_g2/image_splitter.py` | `ImageSplitter` | Cuts the source image per projector |
| `pbl4_g2/image_splitter.py` | `image_splitter_py` (module) | `apply_mask()` |
| `pbl4_g2/screen_simulator.py` | `ScreenSimulator` | Simulates the screen with both projectors on |
| `pbl4_g2/projector_output.py` | `ProjectorOutput` | Abstract parent: full-screen window on one projector |
| `pbl4_g2/image_output.py` | `ImageOutput` | Shows the final blended image |
| `pbl4_g2/pattern_output.py` | `PatternOutput` | Shows the ruler pattern |
| `pbl4_g2/tuner_output.py` | `TunerOutput` | Live sliders for overlap and gamma |

## Generating Python code with M+

The class diagrams are made so that M+ (the astah plugin) can generate a Python skeleton from them: every attribute has a starting value and every class has `__init__`. The code in `image_blending_pbl4/pbl4_g2/` was made this way.

How to generate:

1. Open `PBL4_G2_UMLDiagram.asta` in astah and open the **M+** tab in the bottom panel (if there is no bottom panel, turn on *Show/Hide Extra View* in the View or Window menu).
2. In the `pbl4_g2` package select the 10 classes: `BlendingApp`, `Configurator`, `Projector`, `MaskGenerator`, `ImageSplitter`, `ScreenSimulator`, `ProjectorOutput`, `ImageOutput`, `PatternOutput`, `TunerOutput`.
3. Choose Python and click **Generate Code**. The target folder is `m_plus_output` (saved in `m_plus.conf`, ignored by git).
4. Copy the generated files into `image_blending_pbl4/pbl4_g2/`. M+ keeps everything written between `# ˅` and `# ˄`, so after a change to the model only the new or changed members need code.

What M+ does with the model:

- **Private attributes and operations** are drawn without their leading `_` (`focal`, `step_alpha`), because M+ adds `__` to every private name itself: the code has `self.__focal` and `def __step_alpha`.
- **Static operations** come out as `@classmethod` with a `cls` parameter.
- **Constructors** get no default values, so the code passes every argument.
- Types that are not classes of ours (`str`, `ndarray`, `ArgumentParser`, ...) appear in the astah model as empty classes, because astah creates one for every type name. Do not select them: `ArgumentParser` would otherwise become an empty `argument_parser.py`.
- The **`<<module>>` boxes** (`main_py`, `blending_app_py`, `projector_py`, `image_splitter_py`) are not classes and are not selected. Their functions are written by hand: `build_parser()` and `main()` in `main.py`, the others at the end of the file of the same name in `pbl4_g2/`.
- `PatternOutput.__test__` from the first version is left out: it only stopped pytest from treating the class as a test.

## Changing the diagrams

Always change the `.txt` files and run `sh build.sh` again. Changes made directly in astah are lost the next time the build runs.

### model.txt

```
class NAME [abstract] [<<stereotype>>]
  attr [static] VIS name : type = start value
  op   [static] [abstract] VIS name(param : type, ...) : return type

association FROM TO role multiplicity
inherits    CHILD PARENT
creates     FROM TO
uses        FROM TO
```

`VIS` is `+` (public) or `-` (private). Lines starting with `#` are comments.

To change a class, change it here first, rebuild, generate again with M+ and then write the code for the new parts. If the code was changed directly (a new method, a renamed attribute), update the matching lines here so the diagrams stay the same as the code.

### layout.txt

```
diagram NAME                    start a new diagram
place CLASS x y [names-only]    top-left corner of a box (names-only: 160 wide, no members)
connect FROM TO [x,y x,y ...]   draw the relation FROM -> TO; x,y are the corners of the line
note x y TEXT [-> CLASS]        a note; \n starts a new line; "-> CLASS" ties it to a box
```

`x` grows to the right and `y` grows downwards. The line goes straight from the box to the first corner and from the last corner to the other box, so a corner like `480,135` makes a line leave one box, turn at (480, 135) and enter the other box at a right angle. Without corners, the line is straight when the two boxes are above each other or side by side.

### usecase.txt, activity.txt, communication.txt, deployment.txt

Each file explains its own lines in the comment at the top. In short:

```
# usecase.txt
boundary x y width height TITLE      actor ID x y NAME          case ID x y NAME
link ACTOR CASE                      include A B                extend A B

# activity.txt
lane x y width height TITLE          start ID x y               end ID x y
action ID x y TEXT                   decision ID x y            fork ID x y width
join ID x y width                    flow A B [x,y ...] [: GUARD]

# communication.txt
object ID x y NAME                   link A B                   message x y TEXT

# deployment.txt
device ID x y width height NAME      node ID x y width height NAME
env ID PARENT x y width height NAME  artifact ID PARENT x y NAME
link A B LABEL
```

In `usecase.txt` and `activity.txt`, `x y` of use cases and activity nodes is the **centre**; everything else uses the top-left corner. Every file also accepts `note x y TEXT [-> ID]`.
