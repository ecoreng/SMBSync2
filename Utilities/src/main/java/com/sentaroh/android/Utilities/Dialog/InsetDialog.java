package com.sentaroh.android.Utilities.Dialog;

import android.app.Dialog;
import android.content.Context;
import android.view.View;

import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

/**
 * Dialog that keeps its content clear of the status bar, navigation/gesture bar and cutouts.
 * Needed because windows are edge-to-edge when targeting Android 15+.
 */
public class InsetDialog extends Dialog {
    public InsetDialog(Context context) { super(context); }
    public InsetDialog(Context context, int themeResId) { super(context, themeResId); }

    @Override
    public void show() {
        super.show();
        if (getWindow() == null) return;
        View content = getWindow().getDecorView().findViewById(android.R.id.content);
        if (content == null) return;
        ViewCompat.setOnApplyWindowInsetsListener(content, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout() | WindowInsetsCompat.Type.ime());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return WindowInsetsCompat.CONSUMED;
        });
        ViewCompat.requestApplyInsets(content);
    }
}
