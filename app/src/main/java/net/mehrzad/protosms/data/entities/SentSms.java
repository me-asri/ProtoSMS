package net.mehrzad.protosms.data.entities;

import android.content.Context;

import androidx.annotation.AttrRes;
import androidx.annotation.DrawableRes;
import androidx.annotation.IntDef;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

import net.mehrzad.protosms.R;
import net.mehrzad.protosms.core.GsmSubmitPdu;

import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.time.LocalDateTime;
import java.util.Objects;

@Entity(tableName = "sent_sms")
public class SentSms {
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    public long id;

    /**
     * <i>User-selected</i> type for this SMS
     */
    @ColumnInfo(name = "type")
    @SmsType
    public int type;

    /**
     * SUBMIT PDU of this SMS
     */
    @ColumnInfo(name = "pdu")
    public GsmSubmitPdu pdu;

    /**
     * SIM slot index used for sending this SMS
     */
    @ColumnInfo(name = "sim_slot_index")
    public int simSlotIndex = 0;

    /**
     * SMS status
     * <p>
     * See {@link SmsStatus}
     */
    @SmsStatus
    @ColumnInfo(name = "status")
    public int status = SMS_STATUS_UNKNOWN;

    /**
     * Should be set if <code>status</code> is <code>SMS_STATUS_ACCEPTED</code>.
     * If null, we failed to receive the delivery intent.
     * <p>
     * Otherwise the result code will be <code>Activity.RESULT_OK</code> for success,
     * or one of the <code>SmsManager.RESULT_*</code> errors.
     */
    @ColumnInfo(name = "result_code")
    public int resultCode;

    /**
     * Date this SMS was sent
     */
    @ColumnInfo(name = "date_sent")
    public LocalDateTime dateSent = LocalDateTime.now();

    /**
     * Date this SMS was delivered (if delivery status is requested)
     */
    @ColumnInfo(name = "date_delivered")
    public LocalDateTime dateDelivered;

    @Override
    public boolean equals(Object o) {
        if (o == null || getClass() != o.getClass()) {
            return false;
        }
        SentSms sentSms = (SentSms) o;
        return id == sentSms.id && type == sentSms.type && simSlotIndex == sentSms.simSlotIndex
                && status == sentSms.status && resultCode == sentSms.resultCode
                && Objects.equals(pdu, sentSms.pdu) && Objects.equals(dateSent, sentSms.dateSent)
                && Objects.equals(dateDelivered, sentSms.dateDelivered);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, type, pdu, simSlotIndex, status, resultCode, dateSent, dateDelivered);
    }

    /**
     * Raw PDU
     */
    public static final int SMS_TYPE_RAW = 0;
    /**
     * Class 0 (Flash)
     */
    public static final int SMS_TYPE_FLASH = 1;
    /**
     * Silent ping
     */
    public static final int SMS_TYPE_PING = 2;
    /**
     * Replace
     */
    public static final int SMS_TYPE_REPLACE = 3;
    /**
     * Message-waiting indicator
     */
    public static final int SMS_TYPE_MWI = 4;
    /**
     * MMS notification
     */
    public static final int SMS_TYPE_MMS_NOTIFICATION = 5;
    /**
     * WAP Push
     */
    public static final int SMS_TYPE_WAP_PUSH = 6;

    /**
     * SMS types selectable by the user
     */
    @Retention(RetentionPolicy.SOURCE)
    @IntDef({SMS_TYPE_RAW, SMS_TYPE_FLASH, SMS_TYPE_PING, SMS_TYPE_REPLACE, SMS_TYPE_MWI,
            SMS_TYPE_MMS_NOTIFICATION, SMS_TYPE_WAP_PUSH})
    public @interface SmsType {
    }

    /**
     * Initial state. The dispatch outcome remains unknown until a status update is recorded.
     */
    public static final int SMS_STATUS_UNKNOWN = 0;
    /**
     * SMS was rejected by the OS or a failure occurred while talking to the telephony stack.
     */
    public static final int SMS_STATUS_REJECTED = 1;
    /**
     * SMS was accepted by the OS and is now pending
     * Next status will either be  <code>SMS_STATUS_SENT</code> or <code>SMS_STATUS_FAILED</code>)
     */
    public static final int SMS_STATUS_PENDING = 2;
    /**
     * SMS was sent successfully
     */
    public static final int SMS_STATUS_SENT = 3;
    /**
     * OS failed to send SMS (check <code>resultCode</code>)
     */
    public static final int SMS_STATUS_FAILED = 4;
    /**
     * SMS was delivered to the destination
     */
    public static final int SMS_STATUS_DELIVERED = 5;
    /**
     * Carrier reported that delivery failed, and it has stopped retrying.
     */
    public static final int SMS_STATUS_DELIVERY_FAILED = 6;

    /**
     * SMS status
     */
    @Retention(RetentionPolicy.SOURCE)
    @IntDef({SMS_STATUS_UNKNOWN, SMS_STATUS_REJECTED, SMS_STATUS_PENDING, SMS_STATUS_SENT,
            SMS_STATUS_FAILED, SMS_STATUS_DELIVERED, SMS_STATUS_DELIVERY_FAILED})
    public @interface SmsStatus {
    }

    @NonNull
    public static String getSmsTypeLabel(@NonNull Context context, @SmsType int type) {
        if (type < SMS_TYPE_RAW || type > SMS_TYPE_WAP_PUSH) {
            throw new IllegalArgumentException("Unhandled type " + type);
        }
        return context.getResources().getStringArray(R.array.sms_types)[type];
    }

    @DrawableRes
    public static int getSmsTypeIcon(@SmsType int type) {
        switch (type) {
            case SentSms.SMS_TYPE_FLASH:
                return R.drawable.ic_flash;
            case SentSms.SMS_TYPE_MWI:
                return R.drawable.ic_voicemail;
            case SentSms.SMS_TYPE_PING:
                return R.drawable.ic_ping;
            case SentSms.SMS_TYPE_MMS_NOTIFICATION:
                return R.drawable.ic_mms;
            case SentSms.SMS_TYPE_WAP_PUSH:
                return R.drawable.ic_web;
            case SentSms.SMS_TYPE_RAW:
                return R.drawable.ic_raw;
            case SentSms.SMS_TYPE_REPLACE:
                return R.drawable.ic_replay;
            default:
                throw new IllegalArgumentException("Unhandled type " + type);
        }
    }

    @DrawableRes
    public static int getSmsStatusIcon(@SmsStatus int status) {
        switch (status) {
            case SentSms.SMS_STATUS_PENDING:
                return R.drawable.ic_later;
            case SentSms.SMS_STATUS_DELIVERED:
                return R.drawable.ic_done_all;
            case SentSms.SMS_STATUS_SENT:
                return R.drawable.ic_done;
            case SentSms.SMS_STATUS_UNKNOWN:
                return R.drawable.ic_question_mark;
            case SentSms.SMS_STATUS_DELIVERY_FAILED:
            case SentSms.SMS_STATUS_FAILED:
            case SentSms.SMS_STATUS_REJECTED:
                return R.drawable.ic_error_outline;
            default:
                throw new IllegalArgumentException("Unhandled status " + status);
        }
    }

    @AttrRes
    public static int getSmsStatusColor(@SmsStatus int status) {
        switch (status) {
            case SentSms.SMS_STATUS_DELIVERED:
            case SentSms.SMS_STATUS_SENT:
                return androidx.appcompat.R.attr.colorAccent;
            case SentSms.SMS_STATUS_PENDING:
            case SentSms.SMS_STATUS_UNKNOWN:
                return androidx.appcompat.R.attr.colorControlNormal;
            case SentSms.SMS_STATUS_DELIVERY_FAILED:
            case SentSms.SMS_STATUS_FAILED:
            case SentSms.SMS_STATUS_REJECTED:
                return androidx.appcompat.R.attr.colorError;
            default:
                throw new IllegalArgumentException("Unhandled status " + status);
        }
    }

    @NonNull
    public static String getSmsStatusLabel(@NonNull Context context, @SmsStatus int status) {
        if (status < SMS_STATUS_UNKNOWN || status > SMS_STATUS_DELIVERY_FAILED) {
            throw new IllegalArgumentException("Unhandled status " + status);
        }
        return context.getResources().getStringArray(R.array.sms_statuses)[status];
    }

    public static final DiffUtil.ItemCallback<SentSms> DIFF_CALLBACK
            = new DiffUtil.ItemCallback<>() {
        @Override
        public boolean areItemsTheSame(@NonNull SentSms oldItem, @NonNull SentSms newItem) {
            return oldItem.id == newItem.id;
        }

        @Override
        public boolean areContentsTheSame(@NonNull SentSms oldItem, @NonNull SentSms newItem) {
            return oldItem.equals(newItem);
        }
    };
}
