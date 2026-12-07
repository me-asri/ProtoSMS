package net.mehrzad.protosms.data.repository;

import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;

import net.mehrzad.protosms.data.dao.SentSmsDao;
import net.mehrzad.protosms.data.entities.SentSms;

import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

public class SentSmsRepository {
    private final SentSmsDao mSentSmsDao;
    private final Executor mAsyncExecutor;

    public SentSmsRepository(SentSmsDao sentSmsDao, Executor asyncExecutor) {
        mSentSmsDao = sentSmsDao;
        mAsyncExecutor = asyncExecutor;
    }

    public LiveData<List<SentSms>> getAllSentSms() {
        return mSentSmsDao.getAll();
    }

    public CompletableFuture<SentSms> getSentSmsById(long id) {
        return CompletableFuture.supplyAsync(() -> mSentSmsDao.getById(id), mAsyncExecutor);
    }

    public CompletableFuture<Long> insertSentSms(SentSms sms) {
        return CompletableFuture.supplyAsync(() -> mSentSmsDao.insert(sms), mAsyncExecutor);
    }

    public CompletableFuture<Void> updateSentSms(SentSms sms) {
        return CompletableFuture.runAsync(() -> mSentSmsDao.update(sms), mAsyncExecutor);
    }

    public CompletableFuture<Void> setSentSmsStatusById(long id, @SentSms.SmsStatus int status) {
        return CompletableFuture.runAsync(
                () -> mSentSmsDao.setInitialStatusById(id, status, SentSms.SMS_STATUS_UNKNOWN),
                mAsyncExecutor);
    }

    public CompletableFuture<Void> recordSendResult(long id, @SentSms.SmsStatus int status,
                                                    int resultCode) {
        return CompletableFuture.runAsync(
                () -> mSentSmsDao.recordSendResult(id, status, resultCode,
                        SentSms.SMS_STATUS_DELIVERED, SentSms.SMS_STATUS_DELIVERY_FAILED),
                mAsyncExecutor);
    }

    public CompletableFuture<Void> recordDeliveryOutcome(long id, @SentSms.SmsStatus int status,
                                                         @Nullable LocalDateTime date) {
        return CompletableFuture.runAsync(
                () -> mSentSmsDao.recordDeliveryOutcome(id, status, date,
                        SentSms.SMS_STATUS_DELIVERED), mAsyncExecutor);
    }

    public CompletableFuture<Void> deleteSentSms(SentSms sms) {
        return CompletableFuture.runAsync(() -> mSentSmsDao.delete(sms), mAsyncExecutor);
    }

    public CompletableFuture<Void> deleteAllSentSms() {
        return CompletableFuture.runAsync(mSentSmsDao::deleteAll, mAsyncExecutor);
    }
}
