package net.mehrzad.protosms;

import java.util.concurrent.Executor;
import java.util.concurrent.Executors;

public class AppExecutors {
    public final Executor diskIo;

    public AppExecutors() {
        diskIo = Executors.newFixedThreadPool(4);
    }
}
