package net.mehrzad.protosms.ui.adapters;

import android.content.Context;
import android.content.res.ColorStateList;
import android.telephony.SmsMessage;
import android.text.SpannableStringBuilder;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import net.mehrzad.protosms.R;
import net.mehrzad.protosms.sms.GsmSubmitPdu;
import net.mehrzad.protosms.data.entities.SentSms;
import net.mehrzad.protosms.databinding.ItemSentSmsBinding;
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
            SpannableStringBuilder details = new SpannableStringBuilder()
                    .append(context.getText(R.string.sms_details_type))
                    .append(smsTypeLabel)
                    .append('\n')
                    .append(context.getText(R.string.sms_details_status))
                    .append(SentSms.getSmsStatusLabel(context, sms.status));
            if (sms.status == SentSms.SMS_STATUS_FAILED) {
                details.append(" (")
                        .append(String.valueOf(sms.resultCode))
                        .append(')');
            }
            int protocol = sms.pdu == null ? -1 : sms.pdu.getMessageProtocol();
            if (protocol >= GsmSubmitPdu.MESSAGE_PROTOCOL_REPLACE_SM_TYPE_1
                    && protocol <= GsmSubmitPdu.MESSAGE_PROTOCOL_REPLACE_SM_TYPE_7) {
                details.append('\n')
                        .append(context.getText(R.string.sms_details_replace_idx))
                        .append(Integer.toString(
                                protocol - GsmSubmitPdu.MESSAGE_PROTOCOL_REPLACE_SM_TYPE_1 + 1));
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
