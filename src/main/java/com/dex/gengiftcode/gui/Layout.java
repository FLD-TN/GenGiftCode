package com.dex.gengiftcode.gui;

import com.dex.gengiftcode.config.Yaml;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Positions of a menu from its {@code layout} in gui.yml (same as GenCore / BoxClans): one line per row, one letter per
 * slot, the same letter on several slots = a list read left to right, top to bottom; {@code .} = nothing,
 * {@code #} = filler pane. A menu of its own is 9 letters a line (lines = rows); the GenCore tab is 7 x 5.
 */
public final class Layout {

    private final List<String> lines;
    private final Map<Character, int[]> pos = new HashMap<>();

    private Layout(List<String> raw, int width, int maxRows) {
        List<String> l = new ArrayList<>();
        for (String s : raw) {
            if (l.size() >= maxRows) break;
            String line = s == null ? "" : s;
            if (line.length() > width) line = line.substring(0, width);
            l.add(line + ".".repeat(width - line.length()));
        }
        if (l.isEmpty()) l.add(".".repeat(width));
        this.lines = l;
        Map<Character, List<Integer>> tmp = new HashMap<>();
        for (int r = 0; r < l.size(); r++) {
            for (int c = 0; c < width; c++) {
                char ch = l.get(r).charAt(c);
                if (ch == '.' || ch == ' ') continue;
                tmp.computeIfAbsent(ch, k -> new ArrayList<>()).add(r * width + c);
            }
        }
        for (var e : tmp.entrySet()) pos.put(e.getKey(), e.getValue().stream().mapToInt(Integer::intValue).toArray());
    }

    public static Layout menu(Yaml gui, String path) {
        return new Layout(gui.list(path + ".layout"), 9, 6);
    }

    public static Layout tab(Yaml gui, String path) {
        return new Layout(gui.list(path + ".layout"), 7, 5);
    }

    public static Layout of(List<String> lines, int width, int maxRows) {
        return new Layout(lines, width, maxRows);
    }

    public int rows() {
        return Math.max(1, Math.min(6, lines.size()));
    }

    public int[] all(char c) {
        int[] p = pos.get(c);
        return p == null ? new int[0] : p;
    }

    public int slot(char c) {
        int[] p = pos.get(c);
        return p == null || p.length == 0 ? -1 : p[0];
    }

    public int count(char c) {
        return all(c).length;
    }

    public int middle(char c) {
        int[] p = all(c);
        return p.length == 0 ? -1 : p[p.length / 2];
    }
}
