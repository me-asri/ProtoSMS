package net.mehrzad.protosms;

import java.util.concurrent.Executor;
import java.util.concurrent.Executors;

public class AppExecutors {
    public final Executor diskIo;
    public final Executor netIo;

    public AppExecutors() {
        diskIo = Executors.newFixedThreadPool(4);
        netIo = Executors.newFixedThreadPool(2);
    }
}
