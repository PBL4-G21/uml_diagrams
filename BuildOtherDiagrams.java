import com.change_vision.jude.api.inf.AstahAPI;
import com.change_vision.jude.api.inf.editor.*;
import com.change_vision.jude.api.inf.model.*;
import com.change_vision.jude.api.inf.presentation.ILinkPresentation;
import com.change_vision.jude.api.inf.presentation.INodePresentation;
import com.change_vision.jude.api.inf.project.ProjectAccessor;
import java.awt.geom.Point2D;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/**
 * PBL4 G2-1: adds the use case, activity, communication and deployment diagrams to the
 * astah file that BuildClassDiagrams.java made.
 *
 *   java -cp ASTAH_JARS BuildOtherDiagrams.java usecase.txt activity.txt communication.txt deployment.txt FILE.asta
 *
 * Each text file describes one kind of diagram (see the comments at the top of each file).
 * astah's API has no editor for deployment or communication diagrams, so the deployment
 * diagram is drawn with nodes and artifacts on a class diagram, and the communication
 * diagram with objects (instance specifications), links and message labels.
 */
public class BuildOtherDiagrams {

    static ProjectAccessor project;
    static IModel root;
    static BasicModelEditor model;
    /** Elements on the diagram being drawn, by the ID used in the text file. */
    static final Map<String, INodePresentation> shown = new HashMap<>();
    static int warnings = 0;

    public static void main(String[] args) throws Throwable {
        if (args.length != 5) {
            System.err.println("usage: java -cp ASTAH_JARS BuildOtherDiagrams.java usecase.txt activity.txt communication.txt deployment.txt FILE.asta");
            System.exit(2);
        }
        List<String> useCase = readLines(args[0]), activity = readLines(args[1]),
            communication = readLines(args[2]), deployment = readLines(args[3]);

        project = AstahAPI.getAstahAPI().getProjectAccessor();
        project.open(args[4]);
        try {
            TransactionManager.beginTransaction();
            root = project.getProject();
            model = ModelEditorFactory.getBasicModelEditor();
            buildUseCase(useCase);
            buildActivity(activity);
            buildCommunication(communication);
            buildDeployment(deployment);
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

    // ------------------------------------------------------------------ reading

    /** Lines without blank lines and # comments, each prefixed with "file:line\t". */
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

    /** The words of a line; the last one holds the rest of the line (a name with spaces). */
    static String[] words(String line, int count, String usage) {
        String[] w = text(line).split("\\s+", count);
        if (w.length < count) throw error(line, "use: " + usage);
        return w;
    }

    static double num(String line, String s) {
        try {
            return Double.parseDouble(s);
        } catch (NumberFormatException e) {
            throw error(line, "not a number: " + s);
        }
    }

    static INodePresentation find(String line, String id) {
        INodePresentation p = shown.get(id);
        if (p == null) throw error(line, "nothing called " + id + " above this line in this diagram");
        return p;
    }

    static void remember(String line, String id, INodePresentation p) {
        if (shown.containsKey(id)) throw error(line, "the ID " + id + " is used twice in this diagram");
        shown.put(id, p);
    }

    static Point2D at(double x, double y) { return new Point2D.Double(x, y); }

    /** Moves a box so that its centre is at (x, y). */
    static void centre(INodePresentation p, double x, double y) throws Exception {
        p.setLocation(at(x - p.getWidth() / 2, y - p.getHeight() / 2));
    }

    static double left(INodePresentation b) { return b.getLocation().getX(); }
    static double top(INodePresentation b) { return b.getLocation().getY(); }
    static double right(INodePresentation b) { return left(b) + b.getWidth(); }
    static double bottom(INodePresentation b) { return top(b) + b.getHeight(); }

    static void warn(String line, String why) {
        warnings++;
        System.out.println("  WARNING " + where(line) + ": " + why);
    }

    // ------------------------------------------------------------------ use case diagram

    static void buildUseCase(List<String> lines) throws Exception {
        UseCaseModelEditor um = ModelEditorFactory.getUseCaseModelEditor();
        UseCaseDiagramEditor d = project.getDiagramEditorFactory().getUseCaseDiagramEditor();
        IPackage pkg = model.createPackage(root, "use_cases");
        Map<String, INamedElement> elements = new HashMap<>();
        shown.clear();
        for (String line : lines) {
            String kind = text(line).split("\\s+")[0];
            switch (kind) {
                case "diagram" -> {
                    String[] w = words(line, 2, "diagram NAME");
                    d.createUseCaseDiagram(root, w[1]);
                    System.out.println("== " + w[1]);
                }
                case "boundary" -> {
                    String[] w = words(line, 6, "boundary x y width height TITLE");
                    double x = num(line, w[1]), y = num(line, w[2]), wd = num(line, w[3]);
                    d.createRect(at(x, y), wd, num(line, w[4]));
                    d.createText(w[5], at(x + 20, y + 12));
                }
                case "actor" -> {
                    String[] w = words(line, 5, "actor ID x y NAME");
                    IClass a = um.createActor(pkg, w[4]);
                    elements.put(w[1], a);
                    remember(line, w[1], d.createNodePresentation(a, at(num(line, w[2]), num(line, w[3]))));
                }
                case "case" -> {
                    String[] w = words(line, 5, "case ID x y NAME");
                    IUseCase u = um.createUseCase(pkg, w[4]);
                    elements.put(w[1], u);
                    INodePresentation p = d.createNodePresentation(u, at(num(line, w[2]), num(line, w[3])));
                    centre(p, num(line, w[2]), num(line, w[3]));
                    remember(line, w[1], p);
                    System.out.printf("  %-10s x %5.0f - %5.0f   y %5.0f - %5.0f%n", w[1], left(p), right(p), top(p), bottom(p));
                }
                case "link", "include", "extend" -> {
                    String[] w = words(line, 3, kind + " A B");
                    INodePresentation pa = find(line, w[1]), pb = find(line, w[2]);
                    INamedElement a = elements.get(w[1]), b = elements.get(w[2]);
                    IElement e;
                    if (kind.equals("link")) {
                        e = model.createAssociation((IClass) a, (IClass) b, "", "", "");
                    } else if (kind.equals("include")) {          // a includes b
                        if (!(a instanceof IUseCase ua) || !(b instanceof IUseCase ub)) throw error(line, "include needs two use cases");
                        IInclude inc = um.createInclude(ua, ub, "");
                        if (!ub.equals(inc.getAddition())) {      // astah wanted the other order
                            model.delete(inc);
                            inc = um.createInclude(ub, ua, "");
                        }
                        e = inc;
                    } else {                                     // a extends b
                        if (!(a instanceof IUseCase ua) || !(b instanceof IUseCase ub)) throw error(line, "extend needs two use cases");
                        IExtend ext = um.createExtend(ua, ub, "");
                        if (!ub.equals(ext.getExtendedCase())) {
                            model.delete(ext);
                            ext = um.createExtend(ub, ua, "");
                        }
                        e = ext;
                    }
                    try {
                        d.createLinkPresentation(e, pa, pb);
                    } catch (Exception x) {
                        d.createLinkPresentation(e, pb, pa);
                    }
                }
                case "note" -> note(line, d);
                default -> throw error(line, "unknown line in the use case file");
            }
        }
    }

    // ------------------------------------------------------------------ activity diagram

    static void buildActivity(List<String> lines) throws Exception {
        ActivityDiagramEditor d = project.getDiagramEditorFactory().getActivityDiagramEditor();
        shown.clear();
        for (String line : lines) {
            String kind = text(line).split("\\s+")[0];
            switch (kind) {
                case "diagram" -> {
                    String[] w = words(line, 2, "diagram NAME");
                    d.createActivityDiagram(root, w[1]);
                    System.out.println("== " + w[1]);
                }
                case "lane" -> {
                    String[] w = words(line, 6, "lane x y width height TITLE");
                    double x = num(line, w[1]), y = num(line, w[2]);
                    d.createRect(at(x, y), num(line, w[3]), num(line, w[4]));
                    d.createText(w[5], at(x + 15, y + 10));
                }
                case "start", "end", "decision" -> {
                    String[] w = words(line, 4, kind + " ID x y");
                    double x = num(line, w[2]), y = num(line, w[3]);
                    INodePresentation p = switch (kind) {
                        case "start" -> d.createInitialNode(w[1], at(x, y));
                        case "end" -> d.createFinalNode(w[1], at(x, y));
                        default -> d.createDecisionMergeNode(null, at(x, y));
                    };
                    if (!kind.equals("decision")) {
                        try { p.setProperty("name_label.visibility", "false"); } catch (Exception ignored) { }
                    }
                    centre(p, x, y);
                    remember(line, w[1], p);
                }
                case "action" -> {
                    String[] w = words(line, 5, "action ID x y TEXT");
                    double x = num(line, w[2]), y = num(line, w[3]);
                    INodePresentation p = d.createAction(w[4], at(x, y));
                    centre(p, x, y);
                    remember(line, w[1], p);
                    System.out.printf("  %-10s x %5.0f - %5.0f   y %5.0f - %5.0f%n", w[1], left(p), right(p), top(p), bottom(p));
                }
                case "fork", "join" -> {
                    String[] w = words(line, 5, kind + " ID x y width");
                    double x = num(line, w[2]), y = num(line, w[3]), wd = num(line, w[4]);
                    INodePresentation p = kind.equals("fork")
                        ? d.createForkNode(null, at(x - wd / 2, y), (int) wd, 6)
                        : d.createJoinNode(null, at(x - wd / 2, y), (int) wd, 6);
                    centre(p, x, y);
                    remember(line, w[1], p);
                }
                case "flow" -> flow(line, d);
                case "note" -> note(line, d);
                default -> throw error(line, "unknown line in the activity file");
            }
        }
    }

    /** "flow A B [x,y ...] [: GUARD]" */
    static void flow(String line, ActivityDiagramEditor d) throws Exception {
        String t = text(line), guard = null;
        int colon = t.indexOf(" : ");
        if (colon >= 0) {
            guard = t.substring(colon + 3).strip();
            t = t.substring(0, colon);
        }
        String[] w = t.split("\\s+");
        if (w.length < 3) throw error(line, "use: flow A B [x,y ...] [: GUARD]");
        INodePresentation from = find(line, w[1]), to = find(line, w[2]);
        ILinkPresentation link = d.createFlow(from, to);
        if (guard != null) ((IFlow) link.getModel()).setGuard(guard);
        bend(line, link, from, to, bendPoints(line, w, 3));
    }

    // ------------------------------------------------------------------ communication diagram

    static void buildCommunication(List<String> lines) throws Exception {
        ClassDiagramEditor d = project.getDiagramEditorFactory().getClassDiagramEditor();
        shown.clear();
        for (String line : lines) {
            String kind = text(line).split("\\s+")[0];
            switch (kind) {
                case "diagram" -> {
                    String[] w = words(line, 2, "diagram NAME");
                    d.createClassDiagram(root, w[1]);
                    System.out.println("== " + w[1]);
                }
                case "object" -> {
                    String[] w = words(line, 5, "object ID x y NAME");
                    INodePresentation p = d.createInstanceSpecification(w[4], at(num(line, w[2]), num(line, w[3])));
                    try { p.setProperty("slot_visibility", "false"); } catch (Exception ignored) { }
                    remember(line, w[1], p);
                    System.out.printf("  %-10s x %5.0f - %5.0f   y %5.0f - %5.0f%n", w[1], left(p), right(p), top(p), bottom(p));
                }
                case "link" -> {
                    String[] w = words(line, 3, "link A B");
                    d.createInstanceSpecificationLink(find(line, w[1]), find(line, w[2]));
                }
                case "message" -> {
                    String[] w = words(line, 4, "message x y TEXT");
                    d.createText(w[3], at(num(line, w[1]), num(line, w[2])));
                }
                case "note" -> note(line, d);
                default -> throw error(line, "unknown line in the communication file");
            }
        }
    }

    // ------------------------------------------------------------------ deployment diagram

    static void buildDeployment(List<String> lines) throws Exception {
        ClassDiagramEditor d = project.getDiagramEditorFactory().getClassDiagramEditor();
        IPackage pkg = model.createPackage(root, "deployment");
        Map<String, INamedElement> elements = new HashMap<>();
        Map<String, IPackage> packages = new HashMap<>();   // one package per machine, so names can repeat
        Map<String, String> machineOf = new HashMap<>();
        shown.clear();
        for (String line : lines) {
            String kind = text(line).split("\\s+")[0];
            switch (kind) {
                case "diagram" -> {
                    String[] w = words(line, 2, "diagram NAME");
                    d.createClassDiagram(root, w[1]);
                    System.out.println("== " + w[1]);
                }
                case "device", "node" -> {
                    String[] w = words(line, 7, kind + " ID x y width height NAME");
                    IPackage own = model.createPackage(pkg, w[1]);
                    packages.put(w[1], own);
                    machineOf.put(w[1], w[1]);
                    INode n = model.createNode(own, w[6]);
                    if (kind.equals("device")) n.addStereotype("device");
                    elements.put(w[1], n);
                    INodePresentation p = d.createNodePresentation(n, at(num(line, w[2]), num(line, w[3])));
                    p.setWidth(num(line, w[4]));
                    p.setHeight(num(line, w[5]));
                    remember(line, w[1], p);
                }
                case "env" -> {
                    String[] w = words(line, 8, "env ID PARENT x y width height NAME");
                    INodePresentation parent = find(line, w[2]);
                    String machine = machineOf.get(w[2]);
                    machineOf.put(w[1], machine);
                    INode n = model.createNode(packages.get(machine), w[7]);
                    n.addStereotype("executionEnvironment");
                    elements.put(w[1], n);
                    INodePresentation p = d.createNodePresentation(n, parent, at(num(line, w[3]), num(line, w[4])));
                    p.setWidth(num(line, w[5]));
                    p.setHeight(num(line, w[6]));
                    remember(line, w[1], p);
                }
                case "artifact" -> {
                    String[] w = words(line, 6, "artifact ID PARENT x y NAME");
                    INodePresentation parent = find(line, w[2]);
                    String machine = machineOf.get(w[2]);
                    machineOf.put(w[1], machine);
                    INamedElement a = model.createArtifact(packages.get(machine), w[5]);
                    elements.put(w[1], a);
                    remember(line, w[1], d.createNodePresentation(a, parent, at(num(line, w[3]), num(line, w[4]))));
                }
                case "link" -> {
                    String[] w = words(line, 4, "link A B LABEL");
                    INodePresentation pa = find(line, w[1]), pb = find(line, w[2]);
                    IAssociation as = model.createAssociation((IClass) elements.get(w[1]), (IClass) elements.get(w[2]), w[3], "", "");
                    ILinkPresentation link;
                    try {
                        link = d.createLinkPresentation(as, pa, pb);
                    } catch (Exception x) {
                        link = d.createLinkPresentation(as, pb, pa);
                    }
                    bend(line, link, pa, pb, List.of());
                    // No reading-direction triangle, and the label beside the line, not on it.
                    Point2D[] pts = link.getAllPoints();
                    Point2D a = pts[0], b = pts[1];
                    try {
                        link.setProperty("name_direction_visibility", "false");
                        link.setProperty("name.point.x", String.valueOf((a.getX() + b.getX()) / 2 + 10));
                        link.setProperty("name.point.y", String.valueOf((a.getY() + b.getY()) / 2 - 8));
                    } catch (Exception x) {
                        warn(line, "could not move the label of the line");
                    }
                }
                case "note" -> note(line, d);
                default -> throw error(line, "unknown line in the deployment file");
            }
        }
    }

    // ------------------------------------------------------------------ shared: notes and lines

    /** "note x y TEXT [-> ID]" */
    static void note(String line, NodeEditorLike d) throws Exception {
        String[] w = words(line, 4, "note x y TEXT [-> ID]");
        String body = w[3], target = null;
        int arrow = body.lastIndexOf(" -> ");
        if (arrow >= 0) {
            target = body.substring(arrow + 4).strip();
            body = body.substring(0, arrow);
        }
        INodePresentation n = d.note(body.replace("\\n", "\n"), at(num(line, w[1]), num(line, w[2])));
        if (target != null) d.anchor(n, find(line, target));
    }

    /** The three astah editors share note methods but no common type, so they are wrapped. */
    interface NodeEditorLike {
        INodePresentation note(String text, Point2D p) throws Exception;
        void anchor(INodePresentation note, INodePresentation to) throws Exception;
    }

    static void note(String line, UseCaseDiagramEditor d) throws Exception {
        note(line, new NodeEditorLike() {
            public INodePresentation note(String t, Point2D p) throws Exception { return d.createNote(t, p); }
            public void anchor(INodePresentation n, INodePresentation to) throws Exception { d.createNoteAnchor(n, to); }
        });
    }

    static void note(String line, ActivityDiagramEditor d) throws Exception {
        note(line, new NodeEditorLike() {
            public INodePresentation note(String t, Point2D p) throws Exception { return d.createNote(t, p); }
            public void anchor(INodePresentation n, INodePresentation to) throws Exception { d.createNoteAnchor(n, to); }
        });
    }

    static void note(String line, ClassDiagramEditor d) throws Exception {
        note(line, new NodeEditorLike() {
            public INodePresentation note(String t, Point2D p) throws Exception { return d.createNote(t, p); }
            public void anchor(INodePresentation n, INodePresentation to) throws Exception { d.createNoteAnchor(n, to); }
        });
    }

    static List<Point2D> bendPoints(String line, String[] w, int first) {
        List<Point2D> bends = new ArrayList<>();
        for (int i = first; i < w.length; i++) {
            String[] xy = w[i].split(",");
            if (xy.length != 2) throw error(line, "corner must be x,y (no space): " + w[i]);
            bends.add(at(num(line, xy[0]), num(line, xy[1])));
        }
        return bends;
    }

    /** Draws the line with right angles; if astah refuses, keeps its own straight line. */
    static void bend(String line, ILinkPresentation link, INodePresentation from, INodePresentation to, List<Point2D> bends) {
        List<Point2D> pts = route(from, to, bends);
        if (pts == null) return;
        if (link.getSource() != from) Collections.reverse(pts);
        try {
            link.setAllPoints(pts.toArray(new Point2D[0]));
        } catch (Exception e) {
            warn(line, "astah refused the line, it is drawn straight");
        }
    }

    /** End on FROM, corners, end on TO. null = let astah draw it. */
    static List<Point2D> route(INodePresentation from, INodePresentation to, List<Point2D> bends) {
        List<Point2D> pts = new ArrayList<>();
        if (bends.isEmpty()) {
            double x0 = Math.max(left(from), left(to)), x1 = Math.min(right(from), right(to));
            double y0 = Math.max(top(from), top(to)), y1 = Math.min(bottom(from), bottom(to));
            if (x1 - x0 > 4) {           // one above the other
                double x = (x0 + x1) / 2;
                boolean down = top(to) > top(from);
                pts.add(at(x, down ? bottom(from) : top(from)));
                pts.add(at(x, down ? top(to) : bottom(to)));
                return pts;
            }
            if (y1 - y0 > 4) {           // side by side
                double y = (y0 + y1) / 2;
                boolean rightward = left(to) > left(from);
                pts.add(at(rightward ? right(from) : left(from), y));
                pts.add(at(rightward ? left(to) : right(to), y));
                return pts;
            }
            return null;
        }
        pts.add(edgeToward(from, bends.get(0)));
        pts.addAll(bends);
        pts.add(edgeToward(to, bends.get(bends.size() - 1)));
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
        if (x > left(b) && x < right(b)) return at(x, y < top(b) ? top(b) : bottom(b));
        if (y > top(b) && y < bottom(b)) return at(x < left(b) ? left(b) : right(b), y);
        return at(Math.min(Math.max(x, left(b) + 5), right(b) - 5), y < top(b) ? top(b) : bottom(b));
    }
}
