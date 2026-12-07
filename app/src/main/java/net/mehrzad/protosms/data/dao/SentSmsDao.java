package net.mehrzad.protosms.data.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Delete;
import androidx.room.Insert;
import androidx.room.Query;
import androidx.room.Update;

import net.mehrzad.protosms.data.entities.SentSms;

import java.util.List;

@Dao
public interface SentSmsDao {
    @Query("SELECT * FROM sent_sms ORDER BY date_sent DESC, id DESC")
    LiveData<List<SentSms>> getAll();

    @Query("SELECT * FROM sent_sms WHERE id = :id")
    SentSms getById(long id);

    @Insert
    long insert(SentSms sms);

    @Update
    void update(SentSms sms);

    @Delete
    void delete(SentSms sms);

    @Query("DELETE FROM sent_sms")
    void deleteAll();

    @Query("UPDATE sent_sms SET status = :status WHERE id = :id AND status = :initialStatus")
    void setInitialStatusById(long id, @SentSms.SmsStatus int status,
                              @SentSms.SmsStatus int initialStatus);

    @Query("UPDATE sent_sms SET status = CASE "
            + "WHEN status IN (:deliveredStatus, :deliveryFailedStatus) THEN status ELSE :status END, "
            + "result_code = :resultCode WHERE id = :id")
    void recordSendResult(long id, @SentSms.SmsStatus int status, int resultCode,
                          @SentSms.SmsStatus int deliveredStatus,
                          @SentSms.SmsStatus int deliveryFailedStatus);

    @Query("UPDATE sent_sms SET status = :status, date_delivered = :date "
            + "WHERE id = :id AND status != :deliveredStatus AND status != :status")
    void recordDeliveryOutcome(long id, @SentSms.SmsStatus int status,
                               java.time.LocalDateTime date, @SentSms.SmsStatus int deliveredStatus);
}
