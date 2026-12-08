package net.mehrzad.protosms;

import android.content.Context;

import androidx.room.Room;

import net.mehrzad.protosms.data.AppDatabase;
import net.mehrzad.protosms.data.repository.SentSmsRepository;
import net.mehrzad.protosms.sms.SmsSender;

public class AppContainer {
    private final Context mContext;
    private final AppExecutors mAppExecutors;

    private AppDatabase mAppDatabase;
    private SentSmsRepository mSentSmsRepository;
    private SmsSender mSmsSender;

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

    public synchronized SmsSender getSmsSender() {
        if (mSmsSender == null) {
            mSmsSender = new SmsSender(mContext, getSentSmsRepository(), mAppExecutors.diskIo);
        }
        return mSmsSender;
    }
}
