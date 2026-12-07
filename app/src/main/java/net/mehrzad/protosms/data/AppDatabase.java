package net.mehrzad.protosms.data;

import androidx.room.Database;
import androidx.room.RoomDatabase;
import androidx.room.TypeConverters;

import net.mehrzad.protosms.data.dao.SentSmsDao;
import net.mehrzad.protosms.data.entities.SentSms;


@Database(version = 1, entities = {SentSms.class})
@TypeConverters({Converters.class})
public abstract class AppDatabase extends RoomDatabase {
    public abstract SentSmsDao sentSmsDao();
}
