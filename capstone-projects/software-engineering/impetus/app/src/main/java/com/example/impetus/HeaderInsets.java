package com.example.impetus;

import android.view.View;
import android.view.ViewGroup;

import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

final class HeaderInsets {
    private HeaderInsets() {}

    static void applyTo(View background) {
        ViewCompat.setOnApplyWindowInsetsListener(background, (view, insets) -> {
            int top = insets.getInsets(
                    WindowInsetsCompat.Type.systemBars()
                            | WindowInsetsCompat.Type.displayCutout()
            ).top;

            ViewGroup.LayoutParams params = view.getLayoutParams();
            if (params.height != top) {
                params.height = top;
                view.setLayoutParams(params);
            }

            return insets;
        });

        ViewCompat.requestApplyInsets(background);
    }
}