package com.ecopulse.app.ui.common;

import com.ecopulse.app.R;

import java.io.File;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import javax.xml.parsers.DocumentBuilderFactory;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

/**
 * Test helper: reads the string-arrays of the real res/values/strings_advice.xml, so the advice tests check
 * the text the app ships, not a copy. Plain JVM, no Robolectric.
 */
public final class AdviceStrings {

    private static final String[] CANDIDATES = {
            "src/main/res/values/strings_advice.xml",        // Gradle runs unit tests from the module folder
            "app/src/main/res/values/strings_advice.xml"};   // IDE runs from the project folder

    private static Map<String, String[]> arrays;

    private AdviceStrings() { }

    /** The string-array with this name, or null if the file has none. */
    public static String[] array(String name) {
        return all().get(name);
    }

    /** Arrays in the order of the given R.array ids, like AdviceCard.load does on the device. */
    public static String[][] inOrder(int[] arrayIds) {
        String[][] out = new String[arrayIds.length][];
        for (int i = 0; i < arrayIds.length; i++) out[i] = array(arrayName(arrayIds[i]));
        return out;
    }

    /** The resource name of an R.array id, e.g. "advice_air_good". */
    public static String arrayName(int id) {
        for (Field f : R.array.class.getFields()) {
            try {
                if (f.getInt(null) == id) return f.getName();
            } catch (IllegalAccessException e) {
                throw new AssertionError(e);
            }
        }
        throw new AssertionError("No R.array field with id " + id);
    }

    private static synchronized Map<String, String[]> all() {
        if (arrays == null) arrays = parse(file());
        return arrays;
    }

    private static File file() {
        for (String path : CANDIDATES) {
            File f = new File(path);
            if (f.isFile()) return f;
        }
        throw new AssertionError("strings_advice.xml not found from " + new File("").getAbsolutePath());
    }

    private static Map<String, String[]> parse(File file) {
        try {
            Document doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file);
            Map<String, String[]> out = new HashMap<>();
            NodeList list = doc.getElementsByTagName("string-array");
            for (int i = 0; i < list.getLength(); i++) {
                Element array = (Element) list.item(i);
                NodeList items = array.getElementsByTagName("item");
                List<String> lines = new ArrayList<>();
                for (int j = 0; j < items.getLength(); j++) {
                    // Android collapses whitespace and removes these escapes when it compiles the resource.
                    lines.add(items.item(j).getTextContent().trim().replaceAll("\\s+", " ")
                            .replace("\\'", "'").replace("\\\"", "\""));
                }
                out.put(array.getAttribute("name"), lines.toArray(new String[0]));
            }
            return out;
        } catch (Exception e) {
            throw new AssertionError("Cannot read " + file, e);
        }
    }
}
