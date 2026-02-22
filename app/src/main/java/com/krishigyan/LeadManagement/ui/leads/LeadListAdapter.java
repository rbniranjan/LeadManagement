package com.krishigyan.LeadManagement.ui.leads;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.net.Uri;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.ColorInt;
import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.core.view.ViewCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.krishigyan.LeadManagement.R;
import com.krishigyan.LeadManagement.data.local.entity.LeadEntity;
import com.krishigyan.LeadManagement.data.local.entity.StudentEntity;
import com.krishigyan.LeadManagement.utils.DateUtils;
import com.krishigyan.LeadManagement.utils.PhoneUtils;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class LeadListAdapter extends RecyclerView.Adapter<LeadListAdapter.LeadViewHolder> {

    public interface OnLeadClickListener {
        void onLeadClick(@NonNull LeadEntity lead);
    }

    private final List<LeadEntity> leads = new ArrayList<>();
    private final Map<String, StudentEntity> primaryStudents = new HashMap<>();
    private final OnLeadClickListener onLeadClickListener;

    public LeadListAdapter(@NonNull OnLeadClickListener onLeadClickListener) {
        this.onLeadClickListener = onLeadClickListener;
    }

    public void submitList(@NonNull List<LeadEntity> items) {
        leads.clear();
        leads.addAll(items);
        notifyDataSetChanged();
    }

    public void updatePrimaryStudents(@NonNull Map<String, StudentEntity> studentsByLeadPhone) {
        primaryStudents.clear();
        primaryStudents.putAll(studentsByLeadPhone);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public LeadViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View itemView = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_lead, parent, false);
        return new LeadViewHolder(itemView);
    }

    @Override
    public void onBindViewHolder(@NonNull LeadViewHolder holder, int position) {
        LeadEntity lead = leads.get(position);
        android.content.Context context = holder.itemView.getContext();

        String parentName = isBlank(lead.getParentName())
                ? context.getString(R.string.lead_parent_fallback)
                : lead.getParentName();
        String addressText = isBlank(lead.getAddress())
                ? context.getString(R.string.lead_address_fallback)
                : lead.getAddress();
        holder.parentNameText.setText(
                context.getString(R.string.lead_parent_address_format, parentName, addressText)
        );

        StudentEntity primaryStudent = primaryStudents.get(lead.getPhone());
        if (primaryStudent == null || isBlank(primaryStudent.getName())) {
            holder.studentInfoText.setText(R.string.lead_student_fallback);
        } else {
            String classSeeking = isBlank(primaryStudent.getClassSeeking())
                    ? context.getString(R.string.lead_class_fallback)
                    : primaryStudent.getClassSeeking();
            holder.studentInfoText.setText(
                    context.getString(
                            R.string.lead_student_class_format,
                            primaryStudent.getName(),
                            classSeeking
                    )
            );
        }

        String nextFollowUpText = lead.getNextFollowUpAt() > 0
                ? DateUtils.formatTimestamp(lead.getNextFollowUpAt())
                : context.getString(R.string.lead_follow_up_not_set);
        holder.nextFollowUpText.setText(
                context.getString(R.string.lead_next_follow_up_label, nextFollowUpText)
        );

        String status = isBlank(lead.getStatus()) ? "NEW" : lead.getStatus().toUpperCase(Locale.US);
        holder.statusText.setText(resolveStatusLabel(status, holder));
        ViewCompat.setBackgroundTintList(
                holder.statusText,
                ColorStateList.valueOf(resolveStatusColor(status, holder))
        );

        holder.callButton.setOnClickListener(v -> dialLead(context, lead));
        holder.whatsappButton.setOnClickListener(v -> openWhatsApp(context, lead));
        holder.itemView.setOnClickListener(v -> onLeadClickListener.onLeadClick(lead));
    }

    @Override
    public int getItemCount() {
        return leads.size();
    }

    private boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }

    @ColorInt
    private int resolveStatusColor(@NonNull String status, @NonNull LeadViewHolder holder) {
        if ("LOST".equals(status)) {
            return ContextCompat.getColor(holder.itemView.getContext(), R.color.accentRed);
        }
        if ("ACTIVE".equals(status)) {
            return ContextCompat.getColor(holder.itemView.getContext(), R.color.primaryGreen);
        }
        if ("CONVERTED".equals(status)) {
            return ContextCompat.getColor(holder.itemView.getContext(), R.color.darkGreen);
        }
        return ContextCompat.getColor(holder.itemView.getContext(), R.color.textSecondary);
    }

    @NonNull
    private String resolveStatusLabel(@NonNull String status, @NonNull LeadViewHolder holder) {
        if ("LOST".equals(status)) {
            return holder.itemView.getContext().getString(R.string.status_lost);
        }
        if ("ACTIVE".equals(status)) {
            return holder.itemView.getContext().getString(R.string.status_in_contact);
        }
        if ("CONVERTED".equals(status)) {
            return holder.itemView.getContext().getString(R.string.status_admission_done);
        }
        if ("NEW".equals(status)) {
            return holder.itemView.getContext().getString(R.string.status_following);
        }
        return status;
    }

    private void dialLead(@NonNull android.content.Context context, @NonNull LeadEntity lead) {
        if (isBlank(lead.getPhone())) {
            return;
        }
        Intent dialIntent = new Intent(Intent.ACTION_DIAL);
        dialIntent.setData(Uri.parse("tel:" + Uri.encode(lead.getPhone())));
        context.startActivity(dialIntent);
    }

    private void openWhatsApp(@NonNull android.content.Context context, @NonNull LeadEntity lead) {
        if (isBlank(lead.getPhone())) {
            return;
        }
        String e164 = PhoneUtils.toE164ForIndia(lead.getPhone());
        if (TextUtils.isEmpty(e164)) {
            e164 = lead.getPhone().replaceAll("[^0-9+]", "");
        }
        String whatsappNumber = e164.startsWith("+") ? e164.substring(1) : e164;
        if (TextUtils.isEmpty(whatsappNumber)) {
            return;
        }
        Intent whatsappIntent = new Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/" + whatsappNumber));
        whatsappIntent.setPackage("com.whatsapp");
        try {
            context.startActivity(whatsappIntent);
        } catch (ActivityNotFoundException exception) {
            // Fallback to browser if WhatsApp is unavailable.
            Intent browserIntent = new Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/" + whatsappNumber));
            context.startActivity(browserIntent);
        }
    }

    static class LeadViewHolder extends RecyclerView.ViewHolder {

        private final TextView parentNameText;
        private final TextView studentInfoText;
        private final TextView nextFollowUpText;
        private final TextView statusText;
        private final android.widget.ImageButton callButton;
        private final android.widget.ImageButton whatsappButton;

        LeadViewHolder(@NonNull View itemView) {
            super(itemView);
            parentNameText = itemView.findViewById(R.id.tv_parent_name);
            studentInfoText = itemView.findViewById(R.id.tv_student_info);
            nextFollowUpText = itemView.findViewById(R.id.tv_next_follow_up);
            statusText = itemView.findViewById(R.id.tv_status_badge);
            callButton = itemView.findViewById(R.id.btn_call);
            whatsappButton = itemView.findViewById(R.id.btn_whatsapp);
        }
    }
}
