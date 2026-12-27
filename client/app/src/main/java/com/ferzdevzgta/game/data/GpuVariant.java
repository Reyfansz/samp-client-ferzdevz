package com.ferzdevzgta.game.data;

import android.opengl.EGL14;
import android.opengl.EGLConfig;
import android.opengl.EGLContext;
import android.opengl.EGLDisplay;
import android.opengl.EGLSurface;
import android.opengl.GLES20;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Which texture variant this phone needs, and whether the data on disk matches.
 *
 * GTA SA ships one texture database per GPU family: PowerVR reads `.pvr`, Mali
 * reads `.etc`, Adreno reads `.dxt`. The wrong one does not crash, it renders
 * without textures, which is why this check runs before sync and before play
 * instead of being discovered in game.
 */
public final class GpuVariant {

    public static final String PVR = "pvr";
    public static final String ETC = "etc";
    public static final String DXT = "dxt";
    public static final String UNKNOWN = "unknown";

    private static final String[] ALL = {PVR, ETC, DXT};

    private GpuVariant() {
    }

    /** Renderer string to variant. Pure, so the self-test can pin every spelling. */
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

    /**
     * The variant this device needs, read from a throwaway 1x1 EGL context.
     * Returns {@link #UNKNOWN} when EGL will not cooperate; callers must treat
     * unknown as "say nothing", never as a mismatch.
     */
    public static String detect() {
        EGLDisplay display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY);
        if (display == EGL14.EGL_NO_DISPLAY) {
            return UNKNOWN;
        }
        int[] version = new int[2];
        if (!EGL14.eglInitialize(display, version, 0, version, 1)) {
            return UNKNOWN;
        }
        EGLContext context = EGL14.EGL_NO_CONTEXT;
        EGLSurface surface = EGL14.EGL_NO_SURFACE;
        try {
            int[] configAttribs = {
                    EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
                    EGL14.EGL_SURFACE_TYPE, EGL14.EGL_PBUFFER_BIT,
                    EGL14.EGL_NONE
            };
            EGLConfig[] configs = new EGLConfig[1];
            int[] count = new int[1];
            if (!EGL14.eglChooseConfig(display, configAttribs, 0, configs, 0, 1, count, 0)
                    || count[0] == 0) {
                return UNKNOWN;
            }
            int[] contextAttribs = {EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE};
            context = EGL14.eglCreateContext(display, configs[0],
                    EGL14.EGL_NO_CONTEXT, contextAttribs, 0);
            if (context == EGL14.EGL_NO_CONTEXT) {
                return UNKNOWN;
            }
            int[] surfaceAttribs = {EGL14.EGL_WIDTH, 1, EGL14.EGL_HEIGHT, 1, EGL14.EGL_NONE};
            surface = EGL14.eglCreatePbufferSurface(display, configs[0], surfaceAttribs, 0);
            if (surface == EGL14.EGL_NO_SURFACE) {
                return UNKNOWN;
            }
            if (!EGL14.eglMakeCurrent(display, surface, surface, context)) {
                return UNKNOWN;
            }
            return fromRenderer(GLES20.glGetString(GLES20.GL_RENDERER));
        } finally {
            EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE,
                    EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT);
            if (surface != EGL14.EGL_NO_SURFACE) {
                EGL14.eglDestroySurface(display, surface);
            }
            if (context != EGL14.EGL_NO_CONTEXT) {
                EGL14.eglDestroyContext(display, context);
            }
            EGL14.eglTerminate(display);
        }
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
     * the needed variant is present, the GPU is unknown, or no data exists yet
     * and sync has not run.
     */
    public static String warning(File dataRoot) {
        String needed = detect();
        if (UNKNOWN.equals(needed)) {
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
