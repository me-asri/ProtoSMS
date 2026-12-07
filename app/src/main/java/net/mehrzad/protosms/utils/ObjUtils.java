package net.mehrzad.protosms.utils;

import androidx.annotation.Nullable;

import java.util.concurrent.CompletionException;

public final class ObjUtils {
    @Nullable
    public static Throwable unwrapCompletionException(@Nullable Throwable t) {
        if (t == null) {
            return null;
        }
        Throwable cause;
        if (t instanceof CompletionException && (cause = t.getCause()) != null) {
            return cause;
        }
        return t;
    }
}
