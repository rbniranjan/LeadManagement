package com.krishigyan.LeadManagement.ui.leads;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.ColorInt;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;
import androidx.core.view.ViewCompat;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.krishigyan.LeadManagement.MainActivity;
import com.krishigyan.LeadManagement.R;
import com.krishigyan.LeadManagement.data.local.entity.LeadEntity;
import com.krishigyan.LeadManagement.ui.common.BaseFragment;
import com.krishigyan.LeadManagement.utils.DateUtils;
import com.krishigyan.LeadManagement.utils.PhoneUtils;
import com.krishigyan.LeadManagement.viewmodel.LeadDetailViewModel;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;

import java.util.Locale;

public class LeadDetailFragment extends BaseFragment implements AddFollowUpDialogFragment.OnFollowUpSavedListener {

    private static final String ARG_LEAD_PHONE = "arg_lead_phone";

    private LeadDetailViewModel leadDetailViewModel;

    private TextView parentNameText;
    private TextView phoneText;
    private TextView statusBadgeText;
    private TextView areaChipText;
    private TextView nextFollowUpText;
    private TextView lastFollowedUpText;

    private View emptyFollowUpsLayout;
    private TextView emptyFollowUpsTitleText;
    private TextView emptyFollowUpsMessageText;

    private LeadStudentsAdapter leadStudentsAdapter;
    private FollowUpTimelineAdapter followUpTimelineAdapter;
    private boolean statusUpdateInFlight;

    @Nullable
    private LeadEntity currentLead;

    @Nullable
    private MaterialToolbar toolbar;

    public static LeadDetailFragment newInstance(@NonNull String leadPhone) {
        LeadDetailFragment fragment = new LeadDetailFragment();
        Bundle args = new Bundle();
        args.putString(ARG_LEAD_PHONE, leadPhone);
        fragment.setArguments(args);
        return fragment;
    }

    @Override
    protected int getLayoutResId() {
        return R.layout.fragment_lead_detail;
    }

    @Override
    protected int getTitleResId() {
        return R.string.title_lead_detail;
    }

    @Override
    protected boolean isTopLevelScreen() {
        return false;
    }

    @Nullable
    public String getLeadPhone() {
        return getArguments() != null ? getArguments().getString(ARG_LEAD_PHONE) : null;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        leadDetailViewModel = new ViewModelProvider(this).get(LeadDetailViewModel.class);

        toolbar = requireActivity().findViewById(R.id.toolbar);

        bindViews(view);
        setupRecyclerViews(view);
        setupActions(view);
        observeData();

        String leadPhone = getLeadPhone();
        if (leadPhone != null) {
            leadDetailViewModel.loadLeadDetail(leadPhone);
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        setupToolbarMenu();
    }

    @Override
    public void onDestroyView() {
        clearToolbarMenu();
        toolbar = null;
        super.onDestroyView();
    }

    private void bindViews(@NonNull View root) {
        parentNameText = root.findViewById(R.id.tv_parent_name);
        phoneText = root.findViewById(R.id.tv_phone);
        statusBadgeText = root.findViewById(R.id.tv_status_badge);
        areaChipText = root.findViewById(R.id.chip_area);
        nextFollowUpText = root.findViewById(R.id.tv_next_follow_up);
        lastFollowedUpText = root.findViewById(R.id.tv_last_followed_up);

        emptyFollowUpsLayout = root.findViewById(R.id.layout_empty_followups);
        emptyFollowUpsTitleText = root.findViewById(R.id.tv_empty_title);
        emptyFollowUpsMessageText = root.findViewById(R.id.tv_empty_message);

        if (emptyFollowUpsTitleText != null) {
            emptyFollowUpsTitleText.setText(R.string.empty_followups_title);
        }
        if (emptyFollowUpsMessageText != null) {
            emptyFollowUpsMessageText.setText(R.string.empty_followups_message);
        }
    }

    private void setupRecyclerViews(@NonNull View root) {
        RecyclerView studentsRecycler = root.findViewById(R.id.recycler_students);
        RecyclerView followUpsRecycler = root.findViewById(R.id.recycler_followups);

        leadStudentsAdapter = new LeadStudentsAdapter();
        followUpTimelineAdapter = new FollowUpTimelineAdapter();

        studentsRecycler.setLayoutManager(new LinearLayoutManager(requireContext()));
        studentsRecycler.setNestedScrollingEnabled(false);
        studentsRecycler.setAdapter(leadStudentsAdapter);

        followUpsRecycler.setLayoutManager(new LinearLayoutManager(requireContext()));
        followUpsRecycler.setNestedScrollingEnabled(false);
        followUpsRecycler.setAdapter(followUpTimelineAdapter);
    }

    private void setupActions(@NonNull View root) {
        MaterialButton callButton = root.findViewById(R.id.btn_call);
        MaterialButton whatsappButton = root.findViewById(R.id.btn_whatsapp);
        MaterialButton addFollowUpButton = root.findViewById(R.id.btn_add_follow_up);
        statusBadgeText.setOnClickListener(v -> showStatusSelectionDialog());

        callButton.setOnClickListener(v -> dialLeadPhone());
        whatsappButton.setOnClickListener(v -> openWhatsAppChat());
        addFollowUpButton.setOnClickListener(v -> {
            if (getChildFragmentManager().findFragmentByTag("add_follow_up_dialog") != null) {
                return;
            }
            AddFollowUpDialogFragment dialogFragment = new AddFollowUpDialogFragment();
            dialogFragment.show(getChildFragmentManager(), "add_follow_up_dialog");
        });
    }

    private void observeData() {
        leadDetailViewModel.getLead().observe(getViewLifecycleOwner(), leadEntity -> {
            currentLead = leadEntity;
            bindLeadHeader(leadEntity);
        });

        leadDetailViewModel.getStudents().observe(getViewLifecycleOwner(), studentEntities -> {
            if (studentEntities == null) {
                leadStudentsAdapter.submitList(java.util.Collections.emptyList());
                return;
            }
            leadStudentsAdapter.submitList(studentEntities);
        });

        leadDetailViewModel.getFollowups().observe(getViewLifecycleOwner(), followUpEntities -> {
            if (followUpEntities == null) {
                followUpTimelineAdapter.submitList(java.util.Collections.emptyList());
                emptyFollowUpsLayout.setVisibility(View.VISIBLE);
                return;
            }

            followUpTimelineAdapter.submitList(followUpEntities);
            emptyFollowUpsLayout.setVisibility(followUpEntities.isEmpty() ? View.VISIBLE : View.GONE);
        });
    }

    private void bindLeadHeader(@Nullable LeadEntity leadEntity) {
        if (leadEntity == null) {
            return;
        }

        String parentName = TextUtils.isEmpty(leadEntity.getParentName())
                ? getString(R.string.lead_parent_fallback)
                : leadEntity.getParentName();
        parentNameText.setText(parentName);

        phoneText.setText(leadEntity.getPhone());

        String status = TextUtils.isEmpty(leadEntity.getStatus())
                ? "NEW"
                : leadEntity.getStatus().toUpperCase(Locale.US);
        statusBadgeText.setText(getString(R.string.lead_status_format, resolveStatusLabel(status)));
        ViewCompat.setBackgroundTintList(
                statusBadgeText,
                ColorStateList.valueOf(resolveStatusColor(status))
        );
        statusBadgeText.setEnabled(!statusUpdateInFlight);

        String areaText = TextUtils.isEmpty(leadEntity.getArea())
                ? getString(R.string.lead_area_fallback)
                : leadEntity.getArea();
        areaChipText.setText(areaText);

        String nextFollowUpDisplay = leadEntity.getNextFollowUpAt() > 0
                ? DateUtils.formatTimestamp(leadEntity.getNextFollowUpAt())
                : getString(R.string.label_not_scheduled);
        nextFollowUpText.setText(getString(R.string.lead_detail_next_format, nextFollowUpDisplay));

        String lastFollowedUpDisplay = leadEntity.getLastFollowedUpAt() > 0
                ? DateUtils.formatTimestamp(leadEntity.getLastFollowedUpAt())
                : getString(R.string.label_never);
        lastFollowedUpText.setText(getString(R.string.lead_detail_last_format, lastFollowedUpDisplay));
    }

    @ColorInt
    private int resolveStatusColor(@NonNull String status) {
        if ("LOST".equals(status)) {
            return ContextCompat.getColor(requireContext(), R.color.accentRed);
        }
        if ("ACTIVE".equals(status)) {
            return ContextCompat.getColor(requireContext(), R.color.primaryGreen);
        }
        if ("CONVERTED".equals(status)) {
            return ContextCompat.getColor(requireContext(), R.color.darkGreen);
        }
        return ContextCompat.getColor(requireContext(), R.color.textSecondary);
    }

    private void dialLeadPhone() {
        if (currentLead == null || TextUtils.isEmpty(currentLead.getPhone())) {
            return;
        }

        Intent dialIntent = new Intent(Intent.ACTION_DIAL);
        dialIntent.setData(Uri.parse("tel:" + Uri.encode(currentLead.getPhone())));
        startActivity(dialIntent);
    }

    private void openWhatsAppChat() {
        if (currentLead == null || TextUtils.isEmpty(currentLead.getPhone())) {
            return;
        }

        String e164 = PhoneUtils.toE164ForIndia(currentLead.getPhone());
        if (TextUtils.isEmpty(e164)) {
            e164 = currentLead.getPhone().replaceAll("[^0-9+]", "");
        }
        String whatsappNumber = e164.startsWith("+") ? e164.substring(1) : e164;

        if (TextUtils.isEmpty(whatsappNumber)) {
            return;
        }

        Uri uri = Uri.parse("https://wa.me/" + whatsappNumber);
        Intent whatsappIntent = new Intent(Intent.ACTION_VIEW, uri);
        whatsappIntent.setPackage("com.whatsapp");

        try {
            startActivity(whatsappIntent);
        } catch (ActivityNotFoundException exception) {
            Toast.makeText(requireContext(), R.string.message_whatsapp_not_installed, Toast.LENGTH_SHORT).show();
        }
    }

    private void setupToolbarMenu() {
        if (toolbar == null) {
            return;
        }

        toolbar.getMenu().clear();
        toolbar.inflateMenu(R.menu.menu_lead_detail);
        toolbar.setOnMenuItemClickListener(item -> {
            if (item.getItemId() == R.id.action_edit_lead) {
                openEditLead();
                return true;
            }
            return false;
        });
    }

    private void clearToolbarMenu() {
        if (toolbar == null) {
            return;
        }

        toolbar.getMenu().clear();
        toolbar.setOnMenuItemClickListener(null);
    }

    private void openEditLead() {
        String leadPhone = getLeadPhone();
        if (leadPhone == null) {
            return;
        }

        if (requireActivity() instanceof MainActivity) {
            ((MainActivity) requireActivity()).navigateToInnerScreen(
                    CreateEditLeadFragment.newEditInstance(leadPhone),
                    getString(R.string.title_edit_lead)
            );
        }
    }

    private void showStatusSelectionDialog() {
        if (currentLead == null || statusUpdateInFlight) {
            return;
        }
        String[] labels = new String[]{
                getString(R.string.status_following),
                getString(R.string.status_in_contact),
                getString(R.string.status_lost),
                getString(R.string.status_admission_done)
        };
        String[] values = new String[]{"NEW", "ACTIVE", "LOST", "CONVERTED"};
        String currentStatus = TextUtils.isEmpty(currentLead.getStatus())
                ? "NEW"
                : currentLead.getStatus().toUpperCase(Locale.US);
        int checkedIndex = indexOfStatus(values, currentStatus);
        final int[] selected = new int[]{checkedIndex};
        new AlertDialog.Builder(requireContext())
                .setTitle(R.string.dialog_update_status_title)
                .setSingleChoiceItems(labels, checkedIndex, (dialog, which) -> selected[0] = which)
                .setNegativeButton(R.string.label_cancel, (dialog, which) -> dialog.dismiss())
                .setPositiveButton(R.string.label_save, (dialog, which) ->
                        updateLeadStatus(values[selected[0]], labels[selected[0]]))
                .show();
    }

    private int indexOfStatus(@NonNull String[] values, @NonNull String status) {
        for (int i = 0; i < values.length; i++) {
            if (values[i].equals(status)) {
                return i;
            }
        }
        return 0;
    }

    private void updateLeadStatus(@NonNull String statusValue, @NonNull String statusLabel) {
        String leadPhone = getLeadPhone();
        if (leadPhone == null || currentLead == null) {
            return;
        }
        String currentStatus = TextUtils.isEmpty(currentLead.getStatus())
                ? "NEW"
                : currentLead.getStatus().toUpperCase(Locale.US);
        if (currentStatus.equals(statusValue)) {
            return;
        }
        statusUpdateInFlight = true;
        statusBadgeText.setEnabled(false);
        leadDetailViewModel.updateLeadStatus(leadPhone, statusValue, new LeadDetailViewModel.ActionListener() {
            @Override
            public void onSuccess() {
                if (!isAdded()) {
                    return;
                }
                statusUpdateInFlight = false;
                statusBadgeText.setEnabled(true);
                Toast.makeText(
                        requireContext(),
                        getString(R.string.message_status_updated, statusLabel),
                        Toast.LENGTH_SHORT
                ).show();
            }

            @Override
            public void onError(@Nullable String message) {
                if (!isAdded()) {
                    return;
                }
                statusUpdateInFlight = false;
                statusBadgeText.setEnabled(true);
                Toast.makeText(
                        requireContext(),
                        TextUtils.isEmpty(message) ? getString(R.string.message_save_failed) : message,
                        Toast.LENGTH_SHORT
                ).show();
            }
        });
    }

    @NonNull
    private String resolveStatusLabel(@NonNull String status) {
        if ("LOST".equals(status)) {
            return getString(R.string.status_lost);
        }
        if ("ACTIVE".equals(status)) {
            return getString(R.string.status_in_contact);
        }
        if ("CONVERTED".equals(status)) {
            return getString(R.string.status_admission_done);
        }
        if ("NEW".equals(status)) {
            return getString(R.string.status_following);
        }
        return status;
    }

    @Override
    public void onFollowUpSaved(@NonNull String type,
                                @NonNull String outcome,
                                long nextFollowUpAt,
                                @Nullable String notes,
                                @NonNull AddFollowUpDialogFragment.SaveResultCallback callback) {
        String leadPhone = getLeadPhone();
        if (leadPhone == null) {
            callback.onError(getString(R.string.message_save_failed));
            return;
        }

        leadDetailViewModel.addFollowUp(
                leadPhone,
                type,
                outcome,
                nextFollowUpAt,
                notes,
                new LeadDetailViewModel.ActionListener() {
                    @Override
                    public void onSuccess() {
                        if (!isAdded()) {
                            return;
                        }
                        Toast.makeText(requireContext(), R.string.message_follow_up_saved, Toast.LENGTH_SHORT).show();
                        callback.onSuccess();
                    }

                    @Override
                    public void onError(@Nullable String message) {
                        if (!isAdded()) {
                            return;
                        }
                        callback.onError(message);
                        Toast.makeText(
                                requireContext(),
                                TextUtils.isEmpty(message) ? getString(R.string.message_save_failed) : message,
                                Toast.LENGTH_SHORT
                        ).show();
                    }
                }
        );
    }
}
