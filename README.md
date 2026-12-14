# PBL4 G2 – UML Class Diagrams

UML class diagrams of the **PBL4 G2 two-projector alpha blending** program.

The program drives two projectors that light one flat screen and overlap in the middle. It builds a blending mask for each projector so the overlap strip has the same brightness as the rest of the image. This repository describes the program's classes and how they work together.

The diagrams are not drawn by hand. They are **generated** from two text files with the astah API, so the drawings always match the descriptions and can be rebuilt at any time with one command.

## Contents

- [Files](#files)
- [How to build the diagrams](#how-to-build-the-diagrams)
- [How the diagrams are made](#how-the-diagrams-are-made)
- [The diagrams](#the-diagrams)
- [How to read the notation](#how-to-read-the-notation)
- [Classes and their roles](#classes-and-their-roles)
- [Changing the diagrams](#changing-the-diagrams)

## Files

| File | What it is |
| --- | --- |
| `model.txt` | **What** is drawn: every class with its attributes and operations, and the relations between classes |
| `layout.txt` | **Where** it is drawn: one block per diagram, the position of every box and the bend points of every line |
| `BuildClassDiagrams.java` | Reads `model.txt` and `layout.txt` and creates the astah project with the astah API |
| `build.sh` | Runs the Java program and exports one PNG per diagram |
| `PBL4_G2_ClassDiagram.asta` | Generated astah project (open it in astah) |
| `Class_Overview.png`, `Class_Geometry.png`, `Class_AppOutput.png` | Generated pictures of the three diagrams |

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
2. runs `BuildClassDiagrams.java` with the astah API, which creates `PBL4_G2_ClassDiagram.asta`,
3. exports every diagram as a PNG with astah's command-line tool.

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
our Python code ──(read and written down)──► model.txt ─┐
                                                         ├─► BuildClassDiagrams.java ─► .asta ─► PNG
                    (box positions, lines) ─► layout.txt ┘        (astah API)            (astah-command)
```

1. **model.txt was written from the source code.** Every class in `main.py`, `configurator.py`, `projector.py`, `mask_generator.py`, `image_splitter.py` and `output.py` was read, and its attributes (with their starting values) and operations (with parameter and return types) were listed. Each attribute has a starting value and each class has `__init__`, as in the code.
2. **Functions outside classes** (for example `save_mask()` in `main.py`) have no class in Python. They are drawn as boxes with the stereotype `<<module>>`, named after their file: `main_py`, `projector_py`, `image_splitter_py`.
3. **Relations were taken from how the code uses other classes**: an object kept in an attribute is an association, a subclass is a generalization, an object made inside a method is a `<<create>>` dependency, and a call to a static method or module function is a plain dependency.
4. **layout.txt places the boxes and routes the lines.** All lines are drawn with right angles, and the routes were adjusted so that lines do not cross each other or run through other boxes. Where several lines meet one class, each one enters from its own side or point.
5. **BuildClassDiagrams.java** creates the classes first (so every class can be used as a type), then the members and relations, then each diagram. It computes where each line meets a box from the bend points, so `layout.txt` only lists the corners.
6. **build.sh** saves the project and exports the pictures.

## The diagrams

### 1. Class_Overview – the whole program

![Class_Overview](Class_Overview.png)

Every class, with names only, and the main relations between them. It shows the structure of the program at one glance:

- `main_py` (the `main()` function) creates **BlendingApp**, the application object.
- **BlendingApp** keeps one **Configurator** and two **Projector** objects, and creates the calculation objects (**MaskGenerator**, **ImageSplitter**, **ScreenSimulator**) and the output objects (**ImageOutput**, **PatternOutput**, **TunerOutput**) when a command needs them.
- Everything on the calculation side uses **Projector**, the model of one projector.
- The three output classes are subclasses of **ProjectorOutput**.

### 2. Class_Geometry – the calculation

![Class_Geometry](Class_Geometry.png)

The classes that turn one source image into two blended projector images, with all attributes and operations (`configurator.py`, `projector.py`, `mask_generator.py`, `image_splitter.py`).

- **Configurator** reads `config.json`, rebuilds both projectors from the measured room values and creates the **Projector** objects.
- **Projector** is the centre of the calculation: a pinhole model of one projector. It converts a pixel to a point on the screen (forward ray tracing) and a screen point back to a pixel (inverse ray tracing). The ray–plane intersection it uses is the function `intersect_ray_plane()` in `projector_py`.
- **MaskGenerator** builds the blending masks: Type A (1 / number of projectors, with steps), Type B (smooth linear ramp) and the quick masks from a measured overlap in pixels.
- **ImageSplitter** cuts the source image into the part each projector shows.
- **ScreenSimulator** adds the light of both projectors to predict what the screen looks like, for the before/after preview.

### 3. Class_AppOutput – the application and the projector output

![Class_AppOutput](Class_AppOutput.png)

The program's entry point and everything shown full screen, with all attributes and operations (`main.py`, `output.py`).

- **main_py** holds `main()`, `build_parser()`, `save_mask()` and the default image path `ORIGINAL`. `main()` creates **BlendingApp**, which has one operation per command: `prepare`, `pattern`, `tune`, `show`.
- **BlendingApp** also uses `apply_mask()` from **image_splitter_py** to multiply each image by its mask.
- **ProjectorOutput** is the abstract parent class (name and `run()` in *italics*). It owns the full-screen window on one projector: open, show a frame, wait for a key, close. `run()` is abstract, so each child class decides what to show:
  - **ImageOutput** – the final blended image,
  - **PatternOutput** – the ruler pattern for measuring the overlap,
  - **TunerOutput** – live sliders for the overlap and gamma; it uses **MaskGenerator** to recompute the mask while the sliders move.

## How to read the notation

| Drawing | Meaning | Example |
| --- | --- | --- |
| Solid line with an open arrow, role name and number | **Association**: the class keeps the other object in an attribute | BlendingApp `+ projectors` `2` Projector |
| Solid line with a hollow triangle | **Generalization** (inheritance): the class is a subclass | ImageOutput → ProjectorOutput |
| Dashed arrow `<<create>>` | **Dependency**: the class makes an object of the other class inside a method | BlendingApp → MaskGenerator |
| Dashed arrow without a label | **Dependency**: the class calls the other one (a static method or a function) | TunerOutput → MaskGenerator |
| `1`, `2`, `1..*`, `2..*` | **Multiplicity**: how many objects are at that end | MaskGenerator needs at least two projectors (`2..*`) |
| `+` / `-` | public / private (Python names that start with `_`) | `- _focal : float` |
| Underlined member | static (class-level) attribute or operation | `+ from_overlap_pixels(...)` |
| *Italic* name | abstract class or abstract operation | *ProjectorOutput*, *run()* |
| `<<module>>` | functions of a Python file that are not inside a class | `main_py` |

## Classes and their roles

| Source file | Class | Role |
| --- | --- | --- |
| `main.py` | `main_py` (module) | `main()`, the command-line parser, `save_mask()`, the default image path |
| `main.py` | `BlendingApp` | The application: one method per command (`prepare`, `pattern`, `tune`, `show`) |
| `configurator.py` | `Configurator` | Reads and writes `config.json`, rebuilds and creates the projectors, saves tuning results |
| `projector.py` | `Projector` | Pinhole model of one projector, forward and inverse ray tracing, lit area on the screen |
| `projector.py` | `projector_py` (module) | `intersect_ray_plane()` |
| `mask_generator.py` | `MaskGenerator` | Type A and Type B masks, masks from a measured overlap, gamma correction |
| `image_splitter.py` | `ImageSplitter` | Cuts the source image per projector |
| `image_splitter.py` | `ScreenSimulator` | Simulates the screen with both projectors on |
| `image_splitter.py` | `image_splitter_py` (module) | `apply_mask()` |
| `output.py` | `ProjectorOutput` | Abstract parent: full-screen window on one projector |
| `output.py` | `ImageOutput` | Shows the final blended image |
| `output.py` | `PatternOutput` | Shows the ruler pattern |
| `output.py` | `TunerOutput` | Live sliders for overlap and gamma |

## Changing the diagrams

Always change `model.txt` or `layout.txt` and run `sh build.sh` again. Changes made directly in astah are lost the next time the build runs.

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

When the Python code changes (a new method, a new class, a renamed attribute), update the matching lines here so the diagrams stay the same as the code.

### layout.txt

```
diagram NAME                    start a new diagram
place CLASS x y [names-only]    top-left corner of a box (names-only: 160 wide, no members)
connect FROM TO [x,y x,y ...]   draw the relation FROM -> TO; x,y are the corners of the line
note x y TEXT [-> CLASS]        a note; \n starts a new line; "-> CLASS" ties it to a box
```

`x` grows to the right and `y` grows downwards. The line goes straight from the box to the first corner and from the last corner to the other box, so a corner like `480,135` makes a line leave one box, turn at (480, 135) and enter the other box at a right angle. Without corners, the line is straight when the two boxes are above each other or side by side.
