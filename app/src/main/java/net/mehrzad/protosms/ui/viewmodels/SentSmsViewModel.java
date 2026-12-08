package net.mehrzad.protosms.ui.viewmodels;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import net.mehrzad.protosms.App;
import net.mehrzad.protosms.data.entities.SentSms;
import net.mehrzad.protosms.data.repository.SentSmsRepository;
import net.mehrzad.protosms.utils.ConsumableEvent;
import net.mehrzad.protosms.utils.ObjUtils;

import java.util.List;

public class SentSmsViewModel extends AndroidViewModel {
    private final SentSmsRepository mSentSmsRepository;
    private final LiveData<List<SentSms>> mAllSentSms;

    public SentSmsViewModel(@NonNull Application application) {
        super(application);

        mSentSmsRepository = ((App) application).getAppContainer()
                .getSentSmsRepository();
        mAllSentSms = mSentSmsRepository.getAllSentSms();
    }

    public LiveData<List<SentSms>> getAllSentSms() {
        return mAllSentSms;
    }

    public LiveData<ConsumableEvent<Void>> deleteSentSms(SentSms sms) {
        MutableLiveData<ConsumableEvent<Void>> event = new MutableLiveData<>();

        mSentSmsRepository.deleteSentSms(sms)
                .whenComplete((unused, throwable) ->
                        event.postValue(new ConsumableEvent<>(null,
                                ObjUtils.unwrapCompletionException(throwable))));
        return event;
    }

    public LiveData<ConsumableEvent<Void>> deleteAllSentSms() {
        MutableLiveData<ConsumableEvent<Void>> event = new MutableLiveData<>();

        mSentSmsRepository.deleteAllSentSms()
                .whenComplete((unused, throwable) ->
                        event.postValue(new ConsumableEvent<>(null,
                                ObjUtils.unwrapCompletionException(throwable))));
        return event;
    }
}
