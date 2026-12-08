package net.mehrzad.protosms.ui.adapters;

import android.content.Context;
import android.content.res.ColorStateList;
import android.telephony.SmsManager;
import android.telephony.SmsMessage;
import android.text.SpannableStringBuilder;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.StringRes;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import net.mehrzad.protosms.R;
import net.mehrzad.protosms.data.entities.SentSms;
import net.mehrzad.protosms.databinding.ItemSentSmsBinding;
import net.mehrzad.protosms.sms.GsmSubmitPdu;
import net.mehrzad.protosms.sms.WapPushPdu;
import net.mehrzad.protosms.utils.UiUtils;

import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.function.Consumer;

public class SentSmsAdapter extends ListAdapter<SentSms, SentSmsAdapter.ViewHolder> {
    private static final DateTimeFormatter mDateFormatter =
            DateTimeFormatter.ofPattern("yyyy/MM/dd HH:mm");
    private static final DateTimeFormatter mFullDateFormatter
            = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM);

    private static final long NO_EXPANDED_SMS = -1L;

    private long mExpandedSmsId = NO_EXPANDED_SMS;

    private final Consumer<SentSms> mOnResend;

    public SentSmsAdapter(@NonNull Consumer<SentSms> onResend) {
        super(SentSms.DIFF_CALLBACK);
        mOnResend = onResend;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemSentSmsBinding binding = ItemSentSmsBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        return new ViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        SentSms sms = getItem(position);
        holder.bind(sms);
        holder.setExpanded(sms.id == mExpandedSmsId);
        holder.mBinding.smsResendButton.setEnabled(sms.pdu != null);
        holder.mBinding.smsResendButton.setOnClickListener(v -> {
            int clickedPosition = holder.getBindingAdapterPosition();
            if (clickedPosition != RecyclerView.NO_POSITION) {
                SentSms clickedSms = getItem(clickedPosition);
                if (clickedSms.pdu != null) {
                    mOnResend.accept(clickedSms);
                }
            }
        });

        holder.setOnClickListener(v -> {
            int clickedPosition = holder.getBindingAdapterPosition();
            if (clickedPosition == RecyclerView.NO_POSITION) {
                return;
            }

            long clickedSmsId = getItem(clickedPosition).id;
            long previousExpandedSmsId = mExpandedSmsId;
            mExpandedSmsId = clickedSmsId == previousExpandedSmsId
                    ? NO_EXPANDED_SMS : clickedSmsId;

            notifyItemChanged(clickedPosition);
            if (previousExpandedSmsId != NO_EXPANDED_SMS && previousExpandedSmsId != clickedSmsId) {
                for (int i = 0; i < getItemCount(); i++) {
                    if (getItem(i).id == previousExpandedSmsId) {
                        notifyItemChanged(i);
                        break;
                    }
                }
            }
        });
    }

    @StringRes
    private static int getSendErrorLabelRes(int resultCode) {
        switch (resultCode) {
            case SmsManager.RESULT_ERROR_GENERIC_FAILURE:
                return R.string.sms_send_error_unspecified;
            case SmsManager.RESULT_ERROR_RADIO_OFF:
                return R.string.sms_send_error_radio_off;
            case SmsManager.RESULT_ERROR_NULL_PDU:
                return R.string.sms_send_error_missing_pdu;
            case SmsManager.RESULT_ERROR_NO_SERVICE:
                return R.string.sms_send_error_no_service;
            case SmsManager.RESULT_ERROR_LIMIT_EXCEEDED:
                return R.string.sms_send_error_queue_limit;
            case SmsManager.RESULT_ERROR_FDN_CHECK_FAILURE:
                return R.string.sms_send_error_fixed_dialing;
            case SmsManager.RESULT_ERROR_SHORT_CODE_NOT_ALLOWED:
                return R.string.sms_send_error_short_code_denied;
            case SmsManager.RESULT_ERROR_SHORT_CODE_NEVER_ALLOWED:
                return R.string.sms_send_error_short_code_blocked;
            case SmsManager.RESULT_RADIO_NOT_AVAILABLE:
            case SmsManager.RESULT_RIL_RADIO_NOT_AVAILABLE:
                return R.string.sms_send_error_radio_unavailable;
            case SmsManager.RESULT_NETWORK_REJECT:
            case SmsManager.RESULT_RIL_NETWORK_REJECT:
                return R.string.sms_send_error_network_rejected;
            case SmsManager.RESULT_INVALID_ARGUMENTS:
            case SmsManager.RESULT_RIL_INVALID_ARGUMENTS:
                return R.string.sms_send_error_invalid_arguments;
            case SmsManager.RESULT_INVALID_STATE:
            case SmsManager.RESULT_RIL_INVALID_STATE:
                return R.string.sms_send_error_invalid_state;
            case SmsManager.RESULT_NO_MEMORY:
            case SmsManager.RESULT_RIL_NO_MEMORY:
                return R.string.sms_send_error_no_memory;
            case SmsManager.RESULT_INVALID_SMS_FORMAT:
            case SmsManager.RESULT_RIL_INVALID_SMS_FORMAT:
                return R.string.sms_send_error_invalid_format;
            case SmsManager.RESULT_SYSTEM_ERROR:
            case SmsManager.RESULT_RIL_SYSTEM_ERR:
                return R.string.sms_send_error_system;
            case SmsManager.RESULT_MODEM_ERROR:
            case SmsManager.RESULT_RIL_MODEM_ERR:
            case SmsManager.RESULT_RIL_INTERNAL_ERR:
                return R.string.sms_send_error_modem;
            case SmsManager.RESULT_NETWORK_ERROR:
            case SmsManager.RESULT_RIL_NETWORK_ERR:
                return R.string.sms_send_error_network;
            case SmsManager.RESULT_ENCODING_ERROR:
            case SmsManager.RESULT_RIL_ENCODING_ERR:
                return R.string.sms_send_error_encoding;
            case SmsManager.RESULT_INVALID_SMSC_ADDRESS:
            case SmsManager.RESULT_RIL_INVALID_SMSC_ADDRESS:
                return R.string.sms_send_error_invalid_smsc;
            case SmsManager.RESULT_OPERATION_NOT_ALLOWED:
            case SmsManager.RESULT_RIL_OPERATION_NOT_ALLOWED:
                return R.string.sms_send_error_operation_denied;
            case SmsManager.RESULT_INTERNAL_ERROR:
                return R.string.sms_send_error_internal;
            case SmsManager.RESULT_NO_RESOURCES:
            case SmsManager.RESULT_RIL_NO_RESOURCES:
                return R.string.sms_send_error_no_resources;
            case SmsManager.RESULT_CANCELLED:
            case SmsManager.RESULT_RIL_CANCELLED:
                return R.string.sms_send_error_canceled;
            case SmsManager.RESULT_REQUEST_NOT_SUPPORTED:
            case SmsManager.RESULT_RIL_REQUEST_NOT_SUPPORTED:
                return R.string.sms_send_error_unsupported;
            case SmsManager.RESULT_NO_BLUETOOTH_SERVICE:
                return R.string.sms_send_error_bluetooth_unavailable;
            case SmsManager.RESULT_INVALID_BLUETOOTH_ADDRESS:
                return R.string.sms_send_error_bluetooth_address;
            case SmsManager.RESULT_BLUETOOTH_DISCONNECTED:
                return R.string.sms_send_error_bluetooth_disconnected;
            case SmsManager.RESULT_UNEXPECTED_EVENT_STOP_SENDING:
                return R.string.sms_send_error_confirmation_canceled;
            case SmsManager.RESULT_SMS_BLOCKED_DURING_EMERGENCY:
                return R.string.sms_send_error_emergency;
            case SmsManager.RESULT_SMS_SEND_RETRY_FAILED:
                return R.string.sms_send_error_retry_failed;
            case SmsManager.RESULT_REMOTE_EXCEPTION:
                return R.string.sms_send_error_service_connection;
            case SmsManager.RESULT_NO_DEFAULT_SMS_APP:
                return R.string.sms_send_error_no_default_app;
            case SmsManager.RESULT_USER_NOT_ALLOWED:
                return R.string.sms_send_error_user_not_allowed;
            case SmsManager.RESULT_RIL_SMS_SEND_FAIL_RETRY:
                return R.string.sms_send_error_retry_needed;
            case SmsManager.RESULT_RIL_REQUEST_RATE_LIMITED:
                return R.string.sms_send_error_rate_limited;
            case SmsManager.RESULT_RIL_INVALID_MODEM_STATE:
                return R.string.sms_send_error_modem_state;
            case SmsManager.RESULT_RIL_NETWORK_NOT_READY:
                return R.string.sms_send_error_network_not_ready;
            case SmsManager.RESULT_RIL_SIM_ABSENT:
                return R.string.sms_send_error_sim_absent;
            case SmsManager.RESULT_RIL_SIMULTANEOUS_SMS_AND_CALL_NOT_ALLOWED:
            case SmsManager.RESULT_RIL_BLOCKED_DUE_TO_CALL:
                return R.string.sms_send_error_call_in_progress;
            case SmsManager.RESULT_RIL_ACCESS_BARRED:
                return R.string.sms_send_error_access_barred;
            case SmsManager.RESULT_RIL_GENERIC_ERROR:
                return R.string.sms_send_error_radio_error;
            case SmsManager.RESULT_RIL_INVALID_RESPONSE:
                return R.string.sms_send_error_radio_response;
            case SmsManager.RESULT_RIL_SIM_PIN2:
                return R.string.sms_send_error_sim_pin2;
            case SmsManager.RESULT_RIL_SIM_PUK2:
                return R.string.sms_send_error_sim_puk2;
            case SmsManager.RESULT_RIL_SUBSCRIPTION_NOT_AVAILABLE:
            case SmsManager.RESULT_RIL_NO_SUBSCRIPTION:
                return R.string.sms_send_error_subscription_unavailable;
            case SmsManager.RESULT_RIL_SIM_ERROR:
                return R.string.sms_send_error_sim_error;
            case SmsManager.RESULT_RIL_INVALID_SIM_STATE:
                return R.string.sms_send_error_sim_state;
            case SmsManager.RESULT_RIL_SIM_BUSY:
                return R.string.sms_send_error_sim_busy;
            case SmsManager.RESULT_RIL_SIM_FULL:
                return R.string.sms_send_error_sim_full;
            case SmsManager.RESULT_RIL_NO_NETWORK_FOUND:
                return R.string.sms_send_error_network_not_found;
            case SmsManager.RESULT_RIL_DEVICE_IN_USE:
                return R.string.sms_send_error_device_busy;
            case SmsManager.RESULT_RIL_ABORTED:
                return R.string.sms_send_error_aborted;
            case SmsManager.RESULT_SMS_SEND_FAILED_AFTER_MAX_RETRY:
                return R.string.sms_send_error_retries_exhausted;
            default:
                return 0;
        }
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {
        private final ItemSentSmsBinding mBinding;

        public ViewHolder(@NonNull ItemSentSmsBinding binding) {
            super(binding.getRoot());

            mBinding = binding;
        }

        public void bind(@NonNull SentSms sms) {
            Context context = itemView.getContext();

            mBinding.smsAddrText.setText(sms.pdu == null ? null : sms.pdu.getDestinationAddress());
            mBinding.smsDateText.setText(
                    (sms.dateSent == null) ? null : sms.dateSent.format(mDateFormatter));

            mBinding.smsTypeIcon.setImageResource(SentSms.getSmsTypeIcon(sms.type));
            String smsTypeLabel = SentSms.getSmsTypeLabel(context, sms.type);
            mBinding.smsTypeIcon.setContentDescription(smsTypeLabel);

            mBinding.smsStatusIcon.setImageResource(SentSms.getSmsStatusIcon(sms.status));
            mBinding.smsStatusIcon.setImageTintList(ColorStateList.valueOf(
                    UiUtils.getThemeResColor(context, SentSms.getSmsStatusColor(sms.status))));

            mBinding.smsDetailsText.setText(getSmsDetails(context, sms, smsTypeLabel));
        }

        @NonNull
        private CharSequence getSmsDetails(@NonNull Context context, @NonNull SentSms sms,
                                           @NonNull String smsTypeLabel) {
            String statusLabel = SentSms.getSmsStatusLabel(context, sms.status);
            if (sms.status == SentSms.SMS_STATUS_FAILED) {
                int errorLabelRes = getSendErrorLabelRes(sms.resultCode);
                String errorLabel = errorLabelRes != 0
                        ? context.getString(errorLabelRes)
                        : context.getString(R.string.sms_send_error_unknown, sms.resultCode);
                statusLabel = context.getString(R.string.sms_details_failed_status, statusLabel,
                        errorLabel);
            }
            SpannableStringBuilder details = new SpannableStringBuilder()
                    .append(context.getText(R.string.sms_details_type))
                    .append(smsTypeLabel)
                    .append('\n')
                    .append(context.getText(R.string.sms_details_status))
                    .append(statusLabel);
            int protocol = sms.pdu == null ? -1 : sms.pdu.getMessageProtocol();
            if (protocol >= GsmSubmitPdu.MESSAGE_PROTOCOL_REPLACE_SM_TYPE_1
                    && protocol <= GsmSubmitPdu.MESSAGE_PROTOCOL_REPLACE_SM_TYPE_7) {
                details.append('\n')
                        .append(context.getText(R.string.sms_details_replace_idx))
                        .append(Integer.toString(
                                protocol - GsmSubmitPdu.MESSAGE_PROTOCOL_REPLACE_SM_TYPE_1 + 1));
            }
            if (sms.type == SentSms.SMS_TYPE_WAP_PUSH && sms.pdu != null) {
                WapPushPdu.Fields push = WapPushPdu.decode(sms.pdu);
                if (push != null) {
                    String[] pushKinds = context.getResources()
                            .getStringArray(R.array.sms_wap_kinds);
                    details.append('\n');
                    details.append(context.getText(R.string.sms_details_wap_type));
                    details.append(pushKinds[push.serviceIndication ? 0 : 1]);
                }
            }
            details.append('\n')
                    .append(context.getText(R.string.sms_details_dest))
                    .append(sms.pdu == null ? "" : sms.pdu.getDestinationAddress());
            if (sms.dateSent != null) {
                details.append('\n')
                        .append(context.getText(R.string.sms_details_sent_date))
                        .append(mFullDateFormatter.format(sms.dateSent));
            }
            if (sms.pdu != null && sms.pdu.isStatusReportRequested()) {
                details.append('\n')
                        .append(context.getText(R.string.sms_details_delivery_date))
                        .append((sms.dateDelivered != null)
                                ? mFullDateFormatter.format(sms.dateDelivered)
                                : context.getString(R.string.sms_delivery_date_unavailable));
            }
            if (sms.pdu != null && sms.pdu.isText()) {
                SmsMessage message = sms.pdu.getSmsMessage();
                String body;
                if (message != null && !TextUtils.isEmpty(body = message.getMessageBody())) {
                    details.append('\n')
                            .append(context.getText(R.string.sms_details_body))
                            .append('"')
                            .append(body)
                            .append('"');
                }
            }
            return details;
        }

        public void setExpanded(boolean expanded) {
            mBinding.smsDetails.setVisibility(expanded ? View.VISIBLE : View.GONE);
            itemView.setActivated(expanded);
        }

        public void setOnClickListener(View.OnClickListener listener) {
            itemView.setOnClickListener(listener);
        }
    }
}
