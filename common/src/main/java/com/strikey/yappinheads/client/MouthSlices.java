package com.strikey.yappinheads.client;

import java.util.ArrayList;
import java.util.List;

public final class MouthSlices {
    public record Slice(int y0, int y1, int row0, int row1) {}

    public static List<Slice> of(MouthStyle style, int h) {
        int t = style.topCap(), b = style.bottomCap(), rows = style.height();
        List<Slice> out = new ArrayList<>(3);
        if (h >= t + b + 1) {
            add(out, 0, t, 0, t);
            add(out, t, h - b, t, rows - b);
            add(out, h - b, h, rows - b, rows);
        } else if (t + b > 0 && h == t + b) {
            add(out, 0, t, 0, t);
            add(out, t, h, rows - b, rows);
        } else {
            add(out, 0, h, t, rows - b);
        }
        return out;
    }

    private static void add(List<Slice> out, int y0, int y1, int row0, int row1) {
        if (y1 > y0 && row1 > row0) out.add(new Slice(y0, y1, row0, row1));
    }
}
