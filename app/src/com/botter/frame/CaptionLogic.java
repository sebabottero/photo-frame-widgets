package com.botter.frame;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

// Pure functions for the photo caption (no Android classes, so they run in a plain JVM test).
public class CaptionLogic {
    public static class Photo {
        public final String id, path;
        public final boolean video;

        Photo(String id, String path, boolean video) {
            this.id = id;
            this.path = path;
            this.video = video;
        }
    }

    // Only the "start" line: the factory app also logs "skip ..." lines that repeat the same path.
    private static final Pattern LOG = Pattern.compile(
            "showPaletteColor start\\. res=fileId=([0-9a-fA-F-]+), path=(\\S+), isVideo=(true|false)");
    private static final String[] MONTHS = {"ene", "feb", "mar", "abr", "may", "jun", "jul", "ago", "sep", "oct", "nov", "dic"};
    private static final String[] MONTH_NAMES = {"enero", "febrero", "marzo", "abril", "mayo", "junio", "julio",
            "agosto", "septiembre", "octubre", "noviembre", "diciembre"};
    // shortcut: a fixed floor for "the clock is set"; raise it if a frame ever boots with a later date.
    private static final int MIN_CLOCK_YEAR = 2026;

    public static Photo parseLog(String line) {
        if (line == null) return null;
        Matcher m = LOG.matcher(line);
        if (!m.find()) return null;
        return new Photo(m.group(1), m.group(2), "true".equals(m.group(3)));
    }

    // EXIF "2023:10:21 16:39:40" -> "21 oct 2023". Null when missing or not a real date.
    public static String formatDate(String exif) {
        int[] p = parseDate(exif);
        return p == null ? null : p[2] + " " + MONTHS[p[1] - 1] + " " + p[0];
    }

    // How long ago the photo was taken, seen from today (year, month 1-12, day): "Hace 3 años · mayo",
    // "Hoy hace 1 año", "En agosto", "Hoy". Falls back to the plain date when today cannot be trusted
    // (the frame boots in 2023 until NTP answers) or the photo is dated in the future. Null when no date.
    public static String whenText(String exif, int year, int month, int day) {
        int[] p = parseDate(exif);
        if (p == null) return null;
        int now = year * 10000 + month * 100 + day;
        if (year < MIN_CLOCK_YEAR || p[0] * 10000 + p[1] * 100 + p[2] > now) return formatDate(exif);
        boolean sameMonth = p[1] == month, sameDay = sameMonth && p[2] == day;
        int years = year - p[0];
        if (month < p[1] || (sameMonth && day < p[2])) years--; // anniversary not reached yet
        String name = MONTH_NAMES[p[1] - 1];
        if (years == 0) {
            if (sameDay) return "Hoy";
            // "En diciembre" in December would read as this month, not the one a year ago
            return sameMonth && p[0] < year ? "Hace 1 año · " + name : "En " + name;
        }
        String ago = years == 1 ? "1 año" : years + " años";
        return sameDay ? "Hoy hace " + ago : "Hace " + ago + " · " + name;
    }

    // {year, month, day}, or null when missing or not a real date.
    private static int[] parseDate(String exif) {
        if (exif == null || exif.length() < 10) return null;
        try {
            int y = Integer.parseInt(exif.substring(0, 4));
            int mo = Integer.parseInt(exif.substring(5, 7));
            int d = Integer.parseInt(exif.substring(8, 10));
            if (y < 1900 || mo < 1 || mo > 12 || d < 1 || d > 31) return null;
            return new int[]{y, mo, d};
        } catch (NumberFormatException e) {
            return null;
        }
    }

    // First non-blank value, in Nominatim order city > town > village > municipality.
    public static String pickCity(String city, String town, String village, String municipality) {
        String[] all = {city, town, village, municipality};
        for (String s : all) if (s != null && s.trim().length() > 0) return s.trim();
        return null;
    }

    // Cache key: coordinates rounded to 2 decimals (~1 km), so nearby photos share one lookup.
    public static String geoKey(double lat, double lon) {
        return String.format(java.util.Locale.US, "%.2f,%.2f", lat, lon);
    }
}
