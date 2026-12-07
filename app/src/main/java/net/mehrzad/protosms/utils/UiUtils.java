package net.mehrzad.protosms.utils;

import android.content.Context;
import android.content.res.Resources;
import android.text.Html;
import android.text.SpannableString;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.AttrRes;
import androidx.annotation.ColorInt;
import androidx.annotation.NonNull;
import androidx.annotation.StringRes;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

public final class UiUtils {
    @ColorInt
    public static int getThemeResColor(@NonNull Context context, @AttrRes int attr) {
        TypedValue typedValue = new TypedValue();
        Resources.Theme theme = context.getTheme();
        theme.resolveAttribute(attr, typedValue, true);
        return ContextCompat.getColor(context, typedValue.resourceId);
    }

    public static CharSequence getText(@NonNull Context context, @StringRes int resId,
                                       String... formatArgs) {
        String html = Html.toHtml(new SpannableString(context.getText(resId)),
                Html.TO_HTML_PARAGRAPH_LINES_INDIVIDUAL);
        html = String.format(html, (Object[]) formatArgs);

        CharSequence formatted = Html.fromHtml(html, Html.FROM_HTML_MODE_COMPACT);

        int i = formatted.length();
        while (true) {
            if (--i < 0 || !Character.isWhitespace(formatted.charAt(i))) {
                break;
            }
        }
        return formatted.subSequence(0, i + 1);
    }

    public static void applyToolbarInsets(View toolbar) {
        ViewCompat.setOnApplyWindowInsetsListener(toolbar, (v, insets) -> {
            Insets paddings = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout());

            ViewGroup.MarginLayoutParams mlp = (ViewGroup.MarginLayoutParams) v.getLayoutParams();
            mlp.setMargins(0, paddings.top, 0, 0);
            v.setPadding(paddings.left, 0, paddings.right, 0);
            v.setLayoutParams(mlp);

            // Keep dispatching insets to sibling views on Android 10 and earlier.
            return insets;
        });
    }

    public static void applyContentInsets(View content) {
        ViewCompat.setOnApplyWindowInsetsListener(content, (v, insets) -> {
            Insets paddings = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout());

            v.setPadding(paddings.left, 0, paddings.right, paddings.bottom);

            return WindowInsetsCompat.CONSUMED;
        });
    }
}
