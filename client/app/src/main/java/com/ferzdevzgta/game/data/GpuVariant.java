package com.ferzdevzgta.game.data;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Which texture variant a GPU needs, and whether the data on disk matches.
 *
 * GTA SA ships one texture database per GPU family: PowerVR reads `.pvr`, Mali
 * reads `.etc`, Adreno reads `.dxt`. The wrong one does not crash, it renders
 * without textures, which is why this check runs before sync and before play.
 *
 * Pure JVM on purpose: reading the renderer string needs EGL, and that lives in
 * the ui layer so this class stays unit-testable.
 */
public final class GpuVariant {

    public static final String PVR = "pvr";
    public static final String ETC = "etc";
    public static final String DXT = "dxt";
    public static final String UNKNOWN = "unknown";

    private static final String[] ALL = {PVR, ETC, DXT};

    private GpuVariant() {
    }

    /** Renderer string to variant. */
    public static String fromRenderer(String renderer) {
        if (renderer == null) {
            return UNKNOWN;
        }
        String r = renderer.toLowerCase(Locale.ROOT);
        if (r.contains("powervr") || r.contains("imagination")) {
            return PVR;
        }
        if (r.contains("mali")) {
            return ETC;
        }
        if (r.contains("adreno")) {
            return DXT;
        }
        return UNKNOWN;
    }

    /** Variants actually present under {@code texdb/gta3} in this data tree. */
    public static List<String> presentIn(File dataRoot) {
        List<String> found = new ArrayList<>();
        File dir = new File(dataRoot, "texdb/gta3");
        for (String variant : ALL) {
            if (new File(dir, "gta3." + variant + ".dat").isFile()) {
                found.add(variant);
            }
        }
        return found;
    }

    /**
     * One line for the setup screen, or null when there is nothing to warn about:
     * the needed variant is present, the GPU is unknown, or no data exists yet.
     */
    public static String warning(File dataRoot, String needed) {
        if (needed == null || UNKNOWN.equals(needed)) {
            return null;
        }
        List<String> present = presentIn(dataRoot);
        if (present.isEmpty() || present.contains(needed)) {
            return null;
        }
        return "GPU needs ." + needed + " textures, data has " + present
                + ". Textures will be missing in game.";
    }
}
