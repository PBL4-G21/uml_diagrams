import com.change_vision.jude.api.inf.AstahAPI;
import com.change_vision.jude.api.inf.editor.BasicModelEditor;
import com.change_vision.jude.api.inf.editor.ClassDiagramEditor;
import com.change_vision.jude.api.inf.editor.ModelEditorFactory;
import com.change_vision.jude.api.inf.editor.TransactionManager;
import com.change_vision.jude.api.inf.model.*;
import com.change_vision.jude.api.inf.presentation.ILinkPresentation;
import com.change_vision.jude.api.inf.presentation.INodePresentation;
import com.change_vision.jude.api.inf.project.ProjectAccessor;
import java.awt.geom.Point2D;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/**
 * PBL4 G2-1: makes the UML class diagrams of our program as an astah file.
 *
 *   java -cp ASTAH_JARS BuildClassDiagrams.java model.txt layout.txt OUTPUT.asta
 *
 * model.txt  says WHAT is drawn: classes, attributes, operations, relations.
 * layout.txt says WHERE it is drawn: one block per diagram, a position for every box,
 *            and optional bend points for the lines.
 */
public class BuildClassDiagrams {

    /** Width of a box that shows only the class name. */
    static final double NAME_ONLY_WIDTH = 160;

    static BasicModelEditor model;
    static ClassDiagramEditor diagram;
    static final Map<String, IClass> classes = new LinkedHashMap<>();
    /** Relations by "FROM>TO". */
    static final Map<String, IElement> relations = new LinkedHashMap<>();
    /** Boxes of the diagram being drawn, by class name. */
    static final Map<String, INodePresentation> boxes = new HashMap<>();
    static int warnings = 0;

    public static void main(String[] args) throws Throwable {
        if (args.length != 3) {
            System.err.println("usage: java -cp ASTAH_JARS BuildClassDiagrams.java model.txt layout.txt OUTPUT.asta");
            System.exit(2);
        }
        List<String> modelLines = readLines(args[0]);
        List<String> layoutLines = readLines(args[1]);

        ProjectAccessor project = AstahAPI.getAstahAPI().getProjectAccessor();
        project.create(args[2]);
        try {
            TransactionManager.beginTransaction();
            model = ModelEditorFactory.getBasicModelEditor();
            diagram = project.getDiagramEditorFactory().getClassDiagramEditor();
            IPackage pkg = model.createPackage(project.getProject(), "pbl4_g2");
            readModel(pkg, modelLines);
            drawDiagrams(project.getProject(), layoutLines);
            TransactionManager.endTransaction();
            project.save();
            System.out.println(warnings == 0 ? "done" : "done with " + warnings + " warning(s), see WARNING above");
        } catch (Throwable t) {
            t.printStackTrace();
            if (TransactionManager.isInTransaction()) TransactionManager.abortTransaction();
            throw t;
        } finally {
            project.close();
        }
    }

    /** Lines of a text file, without blank lines and # comments, with line numbers for messages. */
    static List<String> readLines(String file) throws Exception {
        List<String> out = new ArrayList<>();
        List<String> all = Files.readAllLines(Path.of(file));
        for (int i = 0; i < all.size(); i++) {
            String s = all.get(i).strip();
            if (!s.isEmpty() && !s.startsWith("#")) out.add(file + ":" + (i + 1) + "\t" + s);
        }
        return out;
    }

    static String where(String line) { return line.substring(0, line.indexOf('\t')); }
    static String text(String line) { return line.substring(line.indexOf('\t') + 1); }

    static IllegalArgumentException error(String line, String why) {
        return new IllegalArgumentException(where(line) + ": " + why + "\n    " + text(line));
    }

    static IClass findClass(String line, String name) {
        IClass c = classes.get(name);
        if (c == null) throw error(line, "no class called " + name + " in model.txt");
        return c;
    }

    // ------------------------------------------------------------------ model.txt

    static void readModel(IPackage pkg, List<String> lines) throws Exception {
        // 1. all classes first, so that every class can be used as a type.
        for (String line : lines) {
            String[] w = text(line).split("\\s+");
            if (!w[0].equals("class")) continue;
            if (w.length < 2) throw error(line, "class needs a name");
            if (classes.containsKey(w[1])) throw error(line, "class " + w[1] + " is defined twice");
            IClass c = model.createClass(pkg, w[1]);
            for (int i = 2; i < w.length; i++) {
                if (w[i].equals("abstract")) c.setAbstract(true);
                else if (w[i].startsWith("<<") && w[i].endsWith(">>")) c.addStereotype(w[i].substring(2, w[i].length() - 2));
                else throw error(line, "unknown word " + w[i]);
            }
            classes.put(w[1], c);
        }
        // 2. members and relations.
        IClass current = null;
        for (String line : lines) {
            String t = text(line);
            String kind = t.split("\\s+")[0];
            switch (kind) {
                case "class" -> current = classes.get(t.split("\\s+")[1]);
                case "attr", "op" -> {
                    if (current == null) throw error(line, kind + " before the first class");
                    member(current, line);
                }
                case "association", "inherits", "creates", "uses" -> relation(line);
                default -> throw error(line, "unknown line (expected class, attr, op or a relation)");
            }
        }
    }

    /** "attr [static] VIS name : type = value" or "op [static] [abstract] VIS name(p : t, ...) : type". */
    static void member(IClass c, String line) throws Exception {
        String t = text(line);
        boolean isOp = t.startsWith("op");
        t = t.substring(isOp ? 2 : 4).strip();
        boolean isStatic = false, isAbstract = false;
        while (true) {
            if (t.startsWith("static ")) isStatic = true;
            else if (t.startsWith("abstract ")) isAbstract = true;
            else break;
            t = t.substring(t.indexOf(' ') + 1).strip();
        }
        if (!(t.startsWith("+ ") || t.startsWith("- "))) throw error(line, "visibility must be + or - followed by a space");
        String visibility = t.charAt(0) == '+' ? INamedElement.PUBLIC_VISIBILITY : INamedElement.PRIVATE_VISIBILITY;
        t = t.substring(2).strip();

        if (isOp) {
            int open = t.indexOf('('), close = t.lastIndexOf(')');
            if (open < 1 || close < open) throw error(line, "operation needs name(...)");
            String after = t.substring(close + 1).strip();
            if (!after.startsWith(":")) throw error(line, "operation needs ': return type' at the end");
            IOperation op = model.createOperation(c, t.substring(0, open).strip(), after.substring(1).strip());
            String params = t.substring(open + 1, close).strip();
            if (!params.isEmpty()) {
                for (String p : params.split(",")) {
                    String[] nt = p.split(":");
                    if (nt.length != 2) throw error(line, "parameter must be 'name : type': " + p.strip());
                    model.createParameter(op, nt[0].strip(), nt[1].strip());
                }
            }
            op.setVisibility(visibility);
            op.setStatic(isStatic);
            if (isAbstract) op.setAbstract(true);
        } else {
            if (isAbstract) throw error(line, "an attribute cannot be abstract");
            String[] nv = t.split("=", 2);
            String[] nt = nv[0].split(":");
            if (nt.length != 2) throw error(line, "attribute must be 'name : type = value'");
            IAttribute a = model.createAttribute(c, nt[0].strip(), nt[1].strip());
            a.setVisibility(visibility);
            a.setStatic(isStatic);
            if (nv.length > 1) a.setInitialValue(nv[1].strip());
        }
    }

    static void relation(String line) throws Exception {
        String[] w = text(line).split("\\s+");
        if (w.length < 3) throw error(line, "a relation needs FROM and TO");
        IClass from = findClass(line, w[1]), to = findClass(line, w[2]);
        String key = w[1] + ">" + w[2];
        if (relations.containsKey(key)) throw error(line, "there is already a relation " + w[1] + " -> " + w[2]);
        IElement e;
        switch (w[0]) {
            case "association" -> {
                if (w.length != 5) throw error(line, "use: association FROM TO role multiplicity");
                IAssociation a = model.createAssociation(from, to, "", "", w[3]);
                IAttribute[] ends = a.getMemberEnds();
                IAttribute toEnd = ends[ends.length - 1];      // the end at TO: role name, arrow, number
                for (IAttribute end : ends) if (to.equals(end.getType())) toEnd = end;
                toEnd.setNavigability("Navigable");
                toEnd.setVisibility(INamedElement.PUBLIC_VISIBILITY);
                toEnd.setMultiplicityStrings(new String[][] {w[4].split("\\.\\.")});
                e = a;
            }
            case "inherits" -> e = model.createGeneralization(from, to, "");
            case "creates", "uses" -> {
                IDependency d = model.createDependency(to, from, ""); // supplier TO, client FROM
                d.addStereotype(w[0].equals("creates") ? "create" : "use");
                e = d;
            }
            default -> throw error(line, "unknown relation " + w[0]);
        }
        relations.put(key, e);
    }

    // ------------------------------------------------------------------ layout.txt

    static void drawDiagrams(IModel root, List<String> lines) throws Exception {
        boolean open = false;
        for (String line : lines) {
            String t = text(line);
            String[] w = t.split("\\s+");
            if (!w[0].equals("diagram") && !open) throw error(line, "start with a 'diagram NAME' line");
            switch (w[0]) {
                case "diagram" -> {
                    diagram.createClassDiagram(root, w[1]);
                    boxes.clear();
                    open = true;
                    System.out.println("== " + w[1]);
                }
                case "place" -> place(line, w);
                case "connect" -> connect(line, w);
                case "note" -> note(line, t);
                default -> throw error(line, "unknown line (expected diagram, place, connect or note)");
            }
        }
    }

    /** "place CLASS x y [names-only]" */
    static void place(String line, String[] w) throws Exception {
        if (w.length < 4) throw error(line, "use: place CLASS x y [names-only]");
        IClass c = findClass(line, w[1]);
        double x = Double.parseDouble(w[2]), y = Double.parseDouble(w[3]);
        INodePresentation box = diagram.createNodePresentation(c, new Point2D.Double(x, y));
        if (w.length > 4) {
            if (!w[4].equals("names-only")) throw error(line, "unknown word " + w[4]);
            box.setProperty("attribute_compartment_visibility", "false");
            box.setProperty("operation_compartment_visibility", "false");
            box.setWidth(NAME_ONLY_WIDTH);
            box.setLocation(new Point2D.Double(x, y));
        }
        boxes.put(w[1], box);
        System.out.printf("  %-18s x %5.0f - %5.0f   y %5.0f - %5.0f%n", w[1], left(box), right(box), top(box), bottom(box));
    }

    static double left(INodePresentation b) { return b.getLocation().getX(); }
    static double top(INodePresentation b) { return b.getLocation().getY(); }
    static double right(INodePresentation b) { return left(b) + b.getWidth(); }
    static double bottom(INodePresentation b) { return top(b) + b.getHeight(); }

    static INodePresentation findBox(String line, String name) {
        INodePresentation b = boxes.get(name);
        if (b == null) throw error(line, name + " has no 'place' line in this diagram (put it before the connect line)");
        return b;
    }

    /**
     * "connect FROM TO [x,y x,y ...]"
     * The points are where the line bends. The ends are found by going straight
     * (up, down, left or right) from the first/last bend point to the box.
     * Without bend points the line is straight down/up or across if the boxes
     * share a column or row, otherwise astah draws it from centre to centre.
     */
    static void connect(String line, String[] w) throws Exception {
        if (w.length < 3) throw error(line, "use: connect FROM TO [x,y x,y ...]");
        INodePresentation from = findBox(line, w[1]), to = findBox(line, w[2]);
        IElement e = relations.get(w[1] + ">" + w[2]);
        if (e == null) throw error(line, "model.txt has no relation " + w[1] + " -> " + w[2]);

        ILinkPresentation link;
        try {
            link = diagram.createLinkPresentation(e, from, to);
        } catch (Exception ex) {
            link = diagram.createLinkPresentation(e, to, from);   // astah wanted the other order
        }

        List<Point2D> bends = new ArrayList<>();
        for (int i = 3; i < w.length; i++) {
            String[] xy = w[i].split(",");
            if (xy.length != 2) throw error(line, "bend point must be x,y (no space): " + w[i]);
            bends.add(new Point2D.Double(Double.parseDouble(xy[0]), Double.parseDouble(xy[1])));
        }
        List<Point2D> pts = route(from, to, bends);
        if (pts == null) return;                                   // let astah draw it straight
        if (link.getSource() != from) Collections.reverse(pts);

        if (trySetPoints(link, pts)) return;
        // Second try: astah's own end points with our bends in between.
        Point2D[] own = link.getAllPoints();
        List<Point2D> mixed = new ArrayList<>();
        mixed.add(own[0]);
        mixed.addAll(pts.subList(1, pts.size() - 1));
        mixed.add(own[own.length - 1]);
        if (mixed.size() > 2 && trySetPoints(link, mixed)) {
            warn(line, "line ends moved by astah");
            return;
        }
        warn(line, "astah refused the bends " + show(pts) + "; the line is drawn straight");
    }

    /** The whole line: end on FROM, bends, end on TO. null = leave it to astah. */
    static List<Point2D> route(INodePresentation from, INodePresentation to, List<Point2D> bends) {
        List<Point2D> pts = new ArrayList<>();
        if (bends.isEmpty()) {
            double x0 = Math.max(left(from), left(to)), x1 = Math.min(right(from), right(to));
            double y0 = Math.max(top(from), top(to)), y1 = Math.min(bottom(from), bottom(to));
            if (x1 - x0 > 10) {          // one above the other: straight up or down
                double x = (x0 + x1) / 2;
                boolean down = top(to) > top(from);
                pts.add(new Point2D.Double(x, down ? bottom(from) : top(from)));
                pts.add(new Point2D.Double(x, down ? top(to) : bottom(to)));
                return pts;
            }
            if (y1 - y0 > 10) {          // side by side: straight across
                double y = (y0 + y1) / 2;
                boolean rightward = left(to) > left(from);
                pts.add(new Point2D.Double(rightward ? right(from) : left(from), y));
                pts.add(new Point2D.Double(rightward ? left(to) : right(to), y));
                return pts;
            }
            return null;
        }
        pts.add(edgeToward(from, bends.get(0)));
        pts.addAll(bends);
        pts.add(edgeToward(to, bends.get(bends.size() - 1)));
        // drop points that repeat, then points in the middle of a straight run
        List<Point2D> clean = new ArrayList<>();
        for (Point2D p : pts) if (clean.isEmpty() || clean.get(clean.size() - 1).distance(p) > 0.5) clean.add(p);
        for (int i = clean.size() - 2; i >= 1; i--) {
            Point2D a = clean.get(i - 1), b = clean.get(i), c = clean.get(i + 1);
            boolean sameX = Math.abs(a.getX() - b.getX()) < 0.5 && Math.abs(b.getX() - c.getX()) < 0.5;
            boolean sameY = Math.abs(a.getY() - b.getY()) < 0.5 && Math.abs(b.getY() - c.getY()) < 0.5;
            if (sameX || sameY) clean.remove(i);
        }
        return clean;
    }

    /** Point on the border of box b reached by going straight from p. */
    static Point2D edgeToward(INodePresentation b, Point2D p) {
        double x = p.getX(), y = p.getY();
        if (x > left(b) && x < right(b)) return new Point2D.Double(x, y < top(b) ? top(b) : bottom(b));
        if (y > top(b) && y < bottom(b)) return new Point2D.Double(x < left(b) ? left(b) : right(b), y);
        // p is diagonal to the box: aim at the nearest corner area, staying on the border
        double cx = Math.min(Math.max(x, left(b) + 5), right(b) - 5);
        return new Point2D.Double(cx, y < top(b) ? top(b) : bottom(b));
    }

    static boolean trySetPoints(ILinkPresentation link, List<Point2D> pts) {
        try {
            link.setAllPoints(pts.toArray(new Point2D[0]));
            return true;
        } catch (Exception ex) {
            return false;
        }
    }

    /** "note x y text [-> CLASS]"; \n in the text starts a new line. */
    static void note(String line, String t) throws Exception {
        String[] w = t.split("\\s+", 4);
        if (w.length < 4) throw error(line, "use: note x y text [-> CLASS]");
        String body = w[3], target = null;
        int arrow = body.lastIndexOf(" -> ");
        if (arrow >= 0) {
            target = body.substring(arrow + 4).strip();
            body = body.substring(0, arrow);
        }
        INodePresentation n = diagram.createNote(body.replace("\\n", "\n"),
            new Point2D.Double(Double.parseDouble(w[1]), Double.parseDouble(w[2])));
        if (target != null) diagram.createNoteAnchor(n, findBox(line, target));
    }

    static void warn(String line, String why) {
        warnings++;
        System.out.println("  WARNING " + where(line) + ": " + why);
    }

    static String show(List<Point2D> pts) {
        StringBuilder sb = new StringBuilder();
        for (Point2D p : pts) sb.append(String.format("%.0f,%.0f ", p.getX(), p.getY()));
        return sb.toString().strip();
    }
}
