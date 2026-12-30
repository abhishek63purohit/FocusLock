package com.study.focuslock;

import android.content.Context;
import android.graphics.Path;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The hand-drawn avatar parts in assets/peeps.txt: "Open Peeps" by Pablo Stanley, public domain (CC0).
 * One shape per line: layer, option, colour (S = skin, K = ink), fill rule, x, y, path.
 */
final class Peeps {
    static final class Shape {
        int color;          // 0 means the chosen skin colour
        Path path;
    }

    private static final Pattern TOKEN = Pattern.compile("[MLCQZ]|-?\\d*\\.?\\d+(?:[eE][-+]?\\d+)?");
    private static final Map<String, Map<String, List<Shape>>> layers = new LinkedHashMap<>();

    /** The options of a layer ("body", "hair", "face", "accessory"), in the order of the file. */
    static List<List<Shape>> layer(Context c, String name) {
        load(c);
        Map<String, List<Shape>> options = layers.get(name);
        return options == null ? new ArrayList<List<Shape>>() : new ArrayList<>(options.values());
    }

    private static synchronized void load(Context c) {
        if (!layers.isEmpty()) return;
        try (BufferedReader in = new BufferedReader(new InputStreamReader(c.getAssets().open("peeps.txt"), "UTF-8"))) {
            for (String line; (line = in.readLine()) != null; ) {
                String[] p = line.split("\t");
                if (p.length != 7) continue;
                Shape s = new Shape();
                s.color = p[2].equals("S") ? 0 : p[2].equals("K") ? 0xFF000000
                        : 0xFF000000 | Integer.parseInt(p[2].substring(1), 16);
                s.path = parse(p[6]);
                s.path.setFillType(p[3].equals("e") ? Path.FillType.EVEN_ODD : Path.FillType.WINDING);
                s.path.offset(Float.parseFloat(p[4]), Float.parseFloat(p[5]));
                Map<String, List<Shape>> options = layers.get(p[0]);
                if (options == null) layers.put(p[0], options = new LinkedHashMap<>());
                List<Shape> shapes = options.get(p[1]);
                if (shapes == null) options.put(p[1], shapes = new ArrayList<>());
                shapes.add(s);
            }
        } catch (IOException ignored) {
            // the file is part of the app
        }
    }

    /** Only the absolute commands used in the file. */
    private static Path parse(String d) {
        Path path = new Path();
        Matcher m = TOKEN.matcher(d);
        float[] n = new float[6];
        char command = 'M';
        int have = 0;
        while (m.find()) {
            char first = m.group().charAt(0);
            if (Character.isLetter(first)) {
                command = first;
                have = 0;
                if (command == 'Z') path.close();
                continue;
            }
            n[have++] = Float.parseFloat(m.group());
            if (have < (command == 'C' ? 6 : command == 'Q' ? 4 : 2)) continue;
            have = 0;
            if (command == 'C') path.cubicTo(n[0], n[1], n[2], n[3], n[4], n[5]);
            else if (command == 'Q') path.quadTo(n[0], n[1], n[2], n[3]);
            else if (command == 'L') path.lineTo(n[0], n[1]);
            else {
                path.moveTo(n[0], n[1]);
                command = 'L';   // more pairs after a move are lines
            }
        }
        return path;
    }
}
