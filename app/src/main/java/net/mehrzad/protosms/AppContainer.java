package net.mehrzad.protosms;

import android.content.Context;

import androidx.room.Room;

import net.mehrzad.protosms.data.AppDatabase;
import net.mehrzad.protosms.data.repository.SentSmsRepository;

public class AppContainer {
    private final Context mContext;
    private final AppExecutors mAppExecutors;

    private AppDatabase mAppDatabase;
    private SentSmsRepository mSentSmsRepository;

    public AppContainer(Context context, AppExecutors executors) {
        mContext = context;
        mAppExecutors = executors;
    }

    public synchronized AppDatabase getAppDatabase() {
        if (mAppDatabase == null) {
            mAppDatabase = Room.databaseBuilder(mContext, AppDatabase.class, "app-database")
                    .setQueryExecutor(mAppExecutors.diskIo)
                    .build();
        }
        return mAppDatabase;
    }

    public synchronized SentSmsRepository getSentSmsRepository() {
        if (mSentSmsRepository == null) {
            mSentSmsRepository = new SentSmsRepository(getAppDatabase().sentSmsDao(),
                    mAppExecutors.diskIo);
        }
        return mSentSmsRepository;
    }
}
