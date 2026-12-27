package com.study.focuslock;

import java.util.Locale;

/** Reading channel handles and web addresses. Pure Java. */
public final class Links {
    /** "@name" from a typed handle or a pasted channel link, or null if there is none. */
    public static String handle(String input) {
        String s = input.trim().toLowerCase(Locale.ROOT);
        int at = s.indexOf('@');
        if (at >= 0) s = s.substring(at + 1);
        else if (s.contains("/")) return null;
        s = cut(s);
        return s.matches("[\\p{L}\\p{M}\\p{N}._-]+") ? "@" + s : null;
    }

    /** Is this address bar text a page on YouTube? */
    public static boolean isYouTube(String url) {
        String s = url.trim().toLowerCase(Locale.ROOT);
        int scheme = s.indexOf("://");
        if (scheme >= 0) s = s.substring(scheme + 3);
        s = cut(s);
        return s.equals("youtube.com") || s.endsWith(".youtube.com") || s.equals("youtu.be");
    }

    private static String cut(String s) {
        for (char stop : new char[]{'/', '?', '#'}) {
            int i = s.indexOf(stop);
            if (i >= 0) s = s.substring(0, i);
        }
        return s;
    }
}
