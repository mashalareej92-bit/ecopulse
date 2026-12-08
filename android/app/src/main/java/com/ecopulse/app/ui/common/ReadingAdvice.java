package com.ecopulse.app.ui.common;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * What the advice card shows: a one-line headline and a few short tips. Built from one advice array of
 * res/values/strings_advice.xml (first item = headline, the rest = tips). Plain Java, unit tested.
 */
public final class ReadingAdvice {

    public final String headline;
    /** Never empty when built by {@link #fromLines}. */
    public final List<String> tips;

    private ReadingAdvice(String headline, List<String> tips) {
        this.headline = headline;
        this.tips = Collections.unmodifiableList(tips);
    }

    /**
     * {headline, tip, tip, ...} to advice. Blank tips are skipped. Null when there is nothing to show:
     * no lines, a blank headline, or no tips.
     */
    public static ReadingAdvice fromLines(String[] lines) {
        if (lines == null || lines.length == 0) return null;
        String headline = lines[0] == null ? "" : lines[0].trim();
        if (headline.isEmpty()) return null;
        List<String> tips = new ArrayList<>();
        for (int i = 1; i < lines.length; i++) {
            if (lines[i] != null && !lines[i].trim().isEmpty()) tips.add(lines[i].trim());
        }
        return tips.isEmpty() ? null : new ReadingAdvice(headline, tips);
    }

    /**
     * The advice at position {@code index} of a category list (-1 = unknown category), or null when the index
     * is out of range or that entry has nothing to show.
     */
    public static ReadingAdvice forIndex(int index, String[][] adviceInOrder) {
        if (adviceInOrder == null || index < 0 || index >= adviceInOrder.length) return null;
        return fromLines(adviceInOrder[index]);
    }
}
