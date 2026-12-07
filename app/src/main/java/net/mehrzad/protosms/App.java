package net.mehrzad.protosms;

import android.app.Application;

public class App extends Application {
    private AppExecutors mAppExecutors;
    private AppContainer mAppContainer;

    @Override
    public void onCreate() {
        super.onCreate();
    }

    public synchronized AppExecutors getAppExecutors() {
        if (mAppExecutors == null) {
            mAppExecutors = new AppExecutors();
        }
        return mAppExecutors;
    }

    public synchronized AppContainer getAppContainer() {
        if (mAppContainer == null) {
            mAppContainer = new AppContainer(this, getAppExecutors());
        }
        return mAppContainer;
    }
}
