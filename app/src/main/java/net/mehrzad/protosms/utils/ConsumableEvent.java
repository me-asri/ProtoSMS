package net.mehrzad.protosms.utils;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BiConsumer;

public class ConsumableEvent<T> {
    private final AtomicBoolean mConsumed = new AtomicBoolean(false);

    @Nullable
    private final T mValue;
    @Nullable
    private final Throwable mThrowable;

    public ConsumableEvent(@Nullable T value, @Nullable Throwable throwable) {
        mValue = value;
        mThrowable = throwable;
    }

    public void consume(@NonNull BiConsumer<T, Throwable> consumer) {
        if (mConsumed.compareAndSet(false, true)) {
            consumer.accept(mValue, mThrowable);
        }
    }
}
