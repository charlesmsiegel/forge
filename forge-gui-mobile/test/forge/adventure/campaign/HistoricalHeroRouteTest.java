package forge.adventure.campaign;

import org.testng.annotations.Test;
import org.w3c.dom.Element;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.zip.InflaterInputStream;
import static org.testng.Assert.*;

/** A connected tile-center graph can still contain impassable, zero-clearance corners.
 * Route the real 10 x 6.4 hero footprint with one pixel of steering clearance instead.
 * This is an asset check, not a replacement for the live traversal acceptance check.
 */
public class HistoricalHeroRouteTest {
    private static Element xml(File file) throws Exception {
        var factory = DocumentBuilderFactory.newInstance();
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        return factory.newDocumentBuilder().parse(file).getDocumentElement();
    }

    @Test
    public void fifthDawnActorsHaveRoutesWithHeroClearance() throws Exception {
        assertActorsHaveRoutes("fifth-dawn");
    }

    @Test
    public void urzaStudyActorsHaveRoutesWithHeroClearance() throws Exception {
        assertActorsHaveRoutes("urza_conquest");
    }

    @Test
    public void bolasCourtActorsHaveRoutesWithHeroClearance() throws Exception {
        assertActorsHaveRoutes("bolas_challenge");
    }

    @Test
    public void bolasThroneActorsHaveRoutesWithHeroClearance() throws Exception {
        assertActorsHaveRoutes("bolas_conquest");
    }

    private static void assertActorsHaveRoutes(String mapName) throws Exception {
        File file = new File(AdventureTestBase.PLANE_DIR + "maps/map/" + mapName + ".tmx");
        Element root = xml(file);
        int tileColumns = Integer.parseInt(root.getAttribute("width"));
        int width = tileColumns * 16, height = Integer.parseInt(root.getAttribute("height")) * 16;
        var sets = new TreeMap<Integer, Element>();
        var nodes = root.getElementsByTagName("tileset");
        for (int i = 0; i < nodes.getLength(); i++) {
            var node = (Element) nodes.item(i);
            sets.put(Integer.parseInt(node.getAttribute("firstgid")),
                    xml(new File(file.getParentFile(), node.getAttribute("source"))));
        }
        Map<Integer, List<float[]>> boxes = new HashMap<>();
        for (var set : sets.entrySet()) {
            var tiles = set.getValue().getElementsByTagName("tile");
            for (int i = 0; i < tiles.getLength(); i++) {
                var tile = (Element) tiles.item(i);
                var rectangles = new ArrayList<float[]>();
                var objects = tile.getElementsByTagName("object");
                for (int j = 0; j < objects.getLength(); j++) {
                    var object = (Element) objects.item(j);
                    float h = value(object, "height");
                    // TmxMapLoader flips Y; MapStage rounds rectangle dimensions only.
                    rectangles.add(new float[]{value(object, "x"), value(object, "y") + h - Math.round(h),
                            Math.round(value(object, "width")), Math.round(h)});
                }
                boxes.put(set.getKey() + Integer.parseInt(tile.getAttribute("id")), rectangles);
            }
        }
        boolean[] blocked = new boolean[width * height];
        var layers = root.getElementsByTagName("layer");
        for (int l = 0; l < layers.getLength(); l++) {
            var data = (Element) ((Element) layers.item(l)).getElementsByTagName("data").item(0);
            try (var stream = new InflaterInputStream(new ByteArrayInputStream(Base64.getMimeDecoder().decode(data.getTextContent())))) {
                var ids = ByteBuffer.wrap(stream.readAllBytes()).order(ByteOrder.LITTLE_ENDIAN);
                for (int cell = 0; ids.hasRemaining(); cell++) {
                    // MapStage.loadCollision uses tile objects, not the cell's rendering flips.
                    int raw = ids.getInt() & 0x1fffffff;
                    for (float[] box : boxes.getOrDefault(raw, List.of())) {
                        float x = cell % tileColumns * 16 + box[0], y = cell / tileColumns * 16 + box[1];
                        // Grid point = footprint's top-left. Inflate obstacles by footprint + clearance.
                        for (int py = Math.max(0, (int) Math.floor(y - 7.4f) + 1); py < Math.min(height, Math.ceil(y + box[3] + 1)); py++)
                            for (int px = Math.max(0, (int) Math.floor(x - 11) + 1); px < Math.min(width, Math.ceil(x + box[2] + 1)); px++)
                                blocked[py * width + px] = true;
                    }
                }
            }
        }
        var objects = root.getElementsByTagName("object");
        Element entrance = null;
        for (int i = 0; i < objects.getLength(); i++) {
            var object = (Element) objects.item(i);
            assertNotEquals(object.getAttribute("type"), "collision", "Include object collisions if authored here");
            if (object.getAttribute("id").equals("38")) entrance = object;
        }
        assertNotNull(entrance);
        int start = Math.round(value(entrance, "y") - 22.4f) * width + Math.round(value(entrance, "x") + 4);
        assertFalse(blocked[start], "Entrance must leave steering clearance");
        boolean[] reached = new boolean[blocked.length];
        var queue = new ArrayDeque<Integer>(); queue.add(start); reached[start] = true;
        while (!queue.isEmpty()) {
            int cell = queue.remove();
            for (int delta : new int[]{-1, 1, -width, width}) {
                int next = cell + delta;
                if (next < 0 || next >= blocked.length || Math.abs(next % width - cell % width) > 1 || blocked[next] || reached[next]) continue;
                reached[next] = true; queue.add(next);
            }
        }
        for (int i = 0; i < objects.getLength(); i++) {
            var object = (Element) objects.item(i);
            if (object.getAttribute("template").isEmpty()) continue;
            int x = Math.round(value(object, "x")), y = Math.round(value(object, "y")) - 16;
            boolean reachable = false;
            // Touching the actor, rather than standing exactly on its anchor, is sufficient.
            for (int py = Math.max(0, y - 6); py < Math.min(height, y + 16); py++)
                for (int px = Math.max(0, x - 9); px < Math.min(width, x + 16); px++)
                    reachable |= reached[py * width + px];
            assertTrue(reachable, mapName + " actor " + object.getAttribute("id") + " has no hero-clearance route");
        }
    }

    private static float value(Element element, String attribute) {
        return element.hasAttribute(attribute) ? Float.parseFloat(element.getAttribute(attribute)) : 0;
    }
}
