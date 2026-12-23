package com.botter.frame;

// Plain JVM test (no framework), run by scripts/test.sh. Exit 1 on the first failure.
public class CaptionLogicTest {
    static int n;

    static void eq(Object exp, Object got, String what) {
        n++;
        boolean ok = exp == null ? got == null : exp.equals(got);
        if (!ok) {
            System.out.println("FAIL " + what + ": expected <" + exp + "> got <" + got + ">");
            System.exit(1);
        }
    }

    static String when(String exif) {
        return CaptionLogic.whenText(exif, 2026, 12, 23);
    }

    public static void main(String[] a) {
        String id = "eb601d41-f87e-4f02-bfe3-76248eb6c1f6";
        String start = "12-22 22:59:58.232   651   651 D frame-aml: showPaletteColor start. res=fileId=" + id
                + ", path=/storage/emulated/0/ZWhalePhoto/resource/" + id + ".jpg, isVideo=false";
        CaptionLogic.Photo p = CaptionLogic.parseLog(start);
        eq(id, p.id, "log id");
        eq("/storage/emulated/0/ZWhalePhoto/resource/" + id + ".jpg", p.path, "log path");
        eq(false, p.video, "log video false");
        eq(true, CaptionLogic.parseLog(start.replace("isVideo=false", "isVideo=true")).video, "log video true");
        // other lines of the same tag must not count (they repeat the path)
        eq(null, CaptionLogic.parseLog(start.replace("start.", "skip by light state.")), "skip line ignored");
        eq(null, CaptionLogic.parseLog("12-22 22:59:58.233 651 651 D frame-aml: checkLightState false"), "unrelated line");
        eq(null, CaptionLogic.parseLog(null), "null line");

        eq("21 oct 2023", CaptionLogic.formatDate("2023:10:21 16:39:40"), "date oct");
        eq("1 ene 2021", CaptionLogic.formatDate("2021:01:01 00:00:00"), "date ene, no zero pad");
        eq("18 dic 2021", CaptionLogic.formatDate("2021:12:18 11:22:14"), "date dic");
        eq("5 sep 2019", CaptionLogic.formatDate("2019:09:05"), "date without time");
        eq(null, CaptionLogic.formatDate("0000:00:00 00:00:00"), "zero date");
        eq(null, CaptionLogic.formatDate("2023:13:01 00:00:00"), "month 13");
        eq(null, CaptionLogic.formatDate("garbage"), "garbage date");
        eq(null, CaptionLogic.formatDate(null), "null date");
        eq(null, CaptionLogic.formatDate("    :  :     :  :  "), "blank date");

        // how long ago, seen from today = 23 dec 2026
        eq("Hace 3 años · mayo", when("2023:05:07 10:00:00"), "years ago");
        eq("Hace 1 año · agosto", when("2025:08:14 10:00:00"), "one year, singular");
        eq("Hoy hace 1 año", when("2025:12:23 10:00:00"), "anniversary");
        eq("Hoy hace 4 años", when("2022:12:23 10:00:00"), "anniversary plural");
        eq("Hace 3 años · diciembre", when("2023:12:24 10:00:00"), "calendar years, also before the anniversary");
        eq("En agosto", when("2026:08:01 10:00:00"), "this year");
        eq("En febrero", when("2026:02:01 10:00:00"), "this year, early");
        eq("Hoy", when("2026:12:23 08:00:00"), "today");
        eq("Hace 1 año · diciembre", when("2025:12:30 10:00:00"), "same month last year never reads as this month");
        eq("Hace 1 año · agosto", CaptionLogic.whenText("2025:08:14 10:00:00", 2026, 3, 15), "last year under 12 months ago is not this year");
        eq("Hace 1 año · febrero", CaptionLogic.whenText("2026:02:10 10:00:00", 2027, 1, 15), "seen in january");
        eq("24 dic 2026", when("2026:12:24 10:00:00"), "future photo date: plain date");
        eq("7 may 2021", CaptionLogic.whenText("2021:05:07 10:00:00", 2023, 2, 3), "frame clock not set yet: plain date");
        eq(null, when("0000:00:00 00:00:00"), "no date");
        eq(null, when(null), "null date");

        eq("Sevilla", CaptionLogic.pickCity("Sevilla", "x", "y", "z"), "city first");
        eq("T", CaptionLogic.pickCity(null, "T", "V", "M"), "town second");
        eq("V", CaptionLogic.pickCity("", null, "V", "M"), "village third");
        eq("M", CaptionLogic.pickCity(null, null, "", "M"), "municipality last");
        eq(null, CaptionLogic.pickCity(null, "", null, " "), "no city");

        // cache key: rounded lat/lon, so two photos at the same place share one lookup
        eq("40.42,-3.70", CaptionLogic.geoKey(40.4168, -3.7038), "geo key");
        eq("-33.87,151.21", CaptionLogic.geoKey(-33.8688, 151.2093), "geo key signs");

        System.out.println("OK " + n + " checks");
    }
}
