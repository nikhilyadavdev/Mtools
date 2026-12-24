package com.nikhilyadav.passbookmaker;

import android.app.Activity;

/** Immutable description of one tool shown on the Home grid. */
public final class ToolSpec {
    private final String id;
    private final String title;
    private final String subtitle;
    private final int iconRes;
    private final int accentRes;
    private final Class<? extends Activity> target;

    public ToolSpec(String id, String title, String subtitle, int iconRes,
                    int accentRes, Class<? extends Activity> target) {
        this.id = id;
        this.title = title;
        this.subtitle = subtitle;
        this.iconRes = iconRes;
        this.accentRes = accentRes;
        this.target = target;
    }

    public String id() {
        return id;
    }

    public String title() {
        return title;
    }

    public String subtitle() {
        return subtitle;
    }

    public int iconRes() {
        return iconRes;
    }

    /** Colour resource used to tint the tool icon. */
    public int accentRes() {
        return accentRes;
    }

    public Class<? extends Activity> target() {
        return target;
    }
}
