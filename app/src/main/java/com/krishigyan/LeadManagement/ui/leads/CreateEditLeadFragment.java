package com.krishigyan.LeadManagement.ui.leads;

import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.lifecycle.ViewModelProvider;

import com.krishigyan.LeadManagement.MainActivity;
import com.krishigyan.LeadManagement.R;
import com.krishigyan.LeadManagement.data.local.entity.LeadEntity;
import com.krishigyan.LeadManagement.data.local.entity.StudentEntity;
import com.krishigyan.LeadManagement.ui.common.BaseFragment;
import com.krishigyan.LeadManagement.utils.PhoneUtils;
import com.krishigyan.LeadManagement.utils.SyncStatus;
import com.krishigyan.LeadManagement.utils.ValidationUtils;
import com.krishigyan.LeadManagement.utils.UserSession;
import com.krishigyan.LeadManagement.viewmodel.CreateEditLeadMode;
import com.krishigyan.LeadManagement.viewmodel.CreateEditLeadViewModel;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.util.ArrayList;
import java.util.List;

public class CreateEditLeadFragment extends BaseFragment {

    private static final String ARG_MODE = "arg_mode";
    private static final String ARG_LEAD_PHONE = "arg_lead_phone";

    private String mode = CreateEditLeadMode.CREATE;
    @Nullable
    private String leadPhoneArg;

    @Nullable
    private LeadEntity existingLead;

    private TextInputLayout parentNameLayout;
    private TextInputLayout phoneLayout;
    private TextInputLayout areaLayout;
    private TextInputLayout addressLayout;
    private TextInputLayout interestedInLayout;

    private TextInputEditText parentNameInput;
    private TextInputEditText phoneInput;
    private TextInputEditText areaInput;
    private TextInputEditText addressInput;
    private AutoCompleteTextView interestedInDropdown;

    private TextView phoneLockedNote;
    private TextView studentsErrorText;
    private TextView loadingMessageText;
    private TextView errorTitleText;
    private TextView errorMessageText;

    private LinearLayout studentsContainer;
    private View loadingView;
    private View errorStateView;
    private MaterialButton addStudentButton;
    private MaterialButton cancelButton;
    private MaterialButton saveButton;
    private MaterialButton retryButton;
    private boolean isSaving;

    private CreateEditLeadViewModel createEditLeadViewModel;

    public static CreateEditLeadFragment newCreateInstance() {
        Bundle args = new Bundle();
        args.putString(ARG_MODE, CreateEditLeadMode.CREATE);

        CreateEditLeadFragment fragment = new CreateEditLeadFragment();
        fragment.setArguments(args);
        return fragment;
    }

    public static CreateEditLeadFragment newEditInstance(@NonNull String leadPhone) {
        Bundle args = new Bundle();
        args.putString(ARG_MODE, CreateEditLeadMode.EDIT);
        args.putString(ARG_LEAD_PHONE, leadPhone);

        CreateEditLeadFragment fragment = new CreateEditLeadFragment();
        fragment.setArguments(args);
        return fragment;
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        if (getArguments() != null) {
            String parsedMode = getArguments().getString(ARG_MODE, CreateEditLeadMode.CREATE);
            mode = CreateEditLeadMode.EDIT.equals(parsedMode)
                    ? CreateEditLeadMode.EDIT
                    : CreateEditLeadMode.CREATE;
            leadPhoneArg = getArguments().getString(ARG_LEAD_PHONE);
        }
    }

    @Override
    protected int getLayoutResId() {
        return R.layout.fragment_create_edit_lead;
    }

    @Override
    protected int getTitleResId() {
        return CreateEditLeadMode.EDIT.equals(mode)
                ? R.string.title_edit_lead
                : R.string.title_create_lead;
    }

    @Override
    protected boolean isTopLevelScreen() {
        return false;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        createEditLeadViewModel = new ViewModelProvider(this).get(CreateEditLeadViewModel.class);

        bindViews(view);
        setupDropdowns();
        setupActions(view);
        observeSaveEvents();

        if (CreateEditLeadMode.EDIT.equals(mode)) {
            lockPhoneForEdit();
            loadExistingLead();
        } else {
            addStudentRow(null);
        }
    }

    private void bindViews(@NonNull View root) {
        parentNameLayout = root.findViewById(R.id.til_parent_name);
        phoneLayout = root.findViewById(R.id.til_phone);
        areaLayout = root.findViewById(R.id.til_area);
        addressLayout = root.findViewById(R.id.til_address);
        interestedInLayout = root.findViewById(R.id.til_interested_in);

        parentNameInput = root.findViewById(R.id.et_parent_name);
        phoneInput = root.findViewById(R.id.et_phone);
        areaInput = root.findViewById(R.id.et_area);
        addressInput = root.findViewById(R.id.et_address);
        interestedInDropdown = root.findViewById(R.id.actv_interested_in);

        phoneLockedNote = root.findViewById(R.id.tv_phone_locked_note);
        studentsErrorText = root.findViewById(R.id.tv_students_error);
        studentsContainer = root.findViewById(R.id.container_students);
    }

    private void setupDropdowns() {
        ArrayAdapter<CharSequence> interestedAdapter = ArrayAdapter.createFromResource(
                requireContext(),
                R.array.interested_in_options,
                android.R.layout.simple_list_item_1
        );
        interestedInDropdown.setAdapter(interestedAdapter);
        interestedInDropdown.setText(getResources().getStringArray(R.array.interested_in_options)[0], false);
    }

    private void setupActions(@NonNull View root) {
        addStudentButton = root.findViewById(R.id.btn_add_student);
        cancelButton = root.findViewById(R.id.btn_cancel);
        saveButton = root.findViewById(R.id.btn_save);
        loadingView = root.findViewById(R.id.progress_create_edit);
        loadingMessageText = root.findViewById(R.id.tv_loading_message);
        errorStateView = root.findViewById(R.id.layout_create_edit_error);
        errorTitleText = root.findViewById(R.id.tv_error_title);
        errorMessageText = root.findViewById(R.id.tv_error_message);
        retryButton = root.findViewById(R.id.btn_error_retry);

        if (loadingMessageText != null) {
            loadingMessageText.setText(R.string.loading_saving);
        }
        if (retryButton != null) {
            retryButton.setText(R.string.label_retry);
            retryButton.setOnClickListener(v -> {
                hideError();
                onSaveClicked();
            });
        }
        renderSaving(false);
        hideError();

        addStudentButton.setOnClickListener(v -> addStudentRow(null));
        cancelButton.setOnClickListener(v -> requireActivity().getOnBackPressedDispatcher().onBackPressed());
        saveButton.setOnClickListener(v -> onSaveClicked());
    }

    private void lockPhoneForEdit() {
        phoneInput.setEnabled(false);
        phoneLockedNote.setVisibility(View.VISIBLE);
    }

    private void loadExistingLead() {
        if (TextUtils.isEmpty(leadPhoneArg)) {
            Toast.makeText(requireContext(), R.string.message_save_failed, Toast.LENGTH_SHORT).show();
            return;
        }

        createEditLeadViewModel.loadLead(leadPhoneArg).observe(getViewLifecycleOwner(), lead -> {
            if (lead == null) {
                return;
            }

            existingLead = lead;
            parentNameInput.setText(lead.getParentName());
            phoneInput.setText(lead.getPhone());
            areaInput.setText(lead.getArea());
            addressInput.setText(lead.getAddress());

            if (!TextUtils.isEmpty(lead.getInterestedIn())) {
                interestedInDropdown.setText(lead.getInterestedIn(), false);
            }
        });

        createEditLeadViewModel.loadStudents(leadPhoneArg).observe(getViewLifecycleOwner(), students -> {
            studentsContainer.removeAllViews();
            if (students == null || students.isEmpty()) {
                addStudentRow(null);
                return;
            }

            for (StudentEntity student : students) {
                addStudentRow(student);
            }
        });
    }

    private void addStudentRow(@Nullable StudentEntity studentEntity) {
        View studentRow = LayoutInflater.from(requireContext())
                .inflate(R.layout.item_student_input, studentsContainer, false);

        TextInputEditText studentNameInput = studentRow.findViewById(R.id.et_student_name);
        AutoCompleteTextView classSeekingDropdown = studentRow.findViewById(R.id.actv_class_seeking);
        MaterialButton removeButton = studentRow.findViewById(R.id.btn_remove_student);

        ArrayAdapter<CharSequence> classAdapter = ArrayAdapter.createFromResource(
                requireContext(),
                R.array.class_seeking_options,
                android.R.layout.simple_list_item_1
        );
        classSeekingDropdown.setAdapter(classAdapter);

        if (studentEntity != null) {
            studentRow.setTag(studentEntity);
            studentNameInput.setText(studentEntity.getName());
            if (!TextUtils.isEmpty(studentEntity.getClassSeeking())) {
                classSeekingDropdown.setText(studentEntity.getClassSeeking(), false);
            }
        }

        removeButton.setOnClickListener(v -> {
            studentsContainer.removeView(studentRow);
            if (studentsContainer.getChildCount() == 0) {
                studentsErrorText.setVisibility(View.VISIBLE);
                studentsErrorText.setText(R.string.message_validation_students_required);
            }
        });

        studentsContainer.addView(studentRow);
        studentsErrorText.setVisibility(View.GONE);
    }

    private void observeSaveEvents() {
        createEditLeadViewModel.getSaving().observe(getViewLifecycleOwner(), this::renderSaving);
        createEditLeadViewModel.getSaveEvent().observe(getViewLifecycleOwner(), saveEvent -> {
            if (saveEvent == null) {
                return;
            }

            if (saveEvent.getType() == CreateEditLeadViewModel.SaveEvent.TYPE_LEAD_EXISTS) {
                hideError();
                showLeadExistsDialog(saveEvent.getLeadPhone());
            } else if (saveEvent.getType() == CreateEditLeadViewModel.SaveEvent.TYPE_SAVED) {
                hideError();
                Toast.makeText(requireContext(), R.string.message_saved_success, Toast.LENGTH_SHORT).show();
                requireActivity().getOnBackPressedDispatcher().onBackPressed();
            } else {
                String errorMessage = saveEvent.getMessage();
                showError(TextUtils.isEmpty(errorMessage)
                        ? getString(R.string.message_save_failed)
                        : errorMessage);
                Toast.makeText(
                        requireContext(),
                        TextUtils.isEmpty(errorMessage)
                                ? getString(R.string.message_save_failed)
                                : errorMessage,
                        Toast.LENGTH_SHORT
                ).show();
            }

            createEditLeadViewModel.clearSaveEvent();
        });
    }

    private void showLeadExistsDialog(@Nullable String existingPhone) {
        new AlertDialog.Builder(requireContext())
                .setTitle(R.string.dialog_lead_exists_title)
                .setMessage(R.string.dialog_lead_exists_message)
                .setNegativeButton(R.string.label_cancel, (dialog, which) -> dialog.dismiss())
                .setPositiveButton(R.string.label_open, (dialog, which) -> {
                    if (existingPhone == null) {
                        return;
                    }
                    if (requireActivity() instanceof MainActivity) {
                        ((MainActivity) requireActivity()).navigateToInnerScreen(
                                CreateEditLeadFragment.newEditInstance(existingPhone),
                                getString(R.string.title_edit_lead)
                        );
                    }
                })
                .show();
    }

    private void onSaveClicked() {
        if (isSaving) {
            return;
        }
        hideError();
        clearInputErrors();

        String parentName = textOf(parentNameInput);
        String phoneRaw = textOf(phoneInput);
        String area = textOf(areaInput);
        String address = textOf(addressInput);
        String interestedIn = interestedInDropdown.getText() == null
                ? ""
                : interestedInDropdown.getText().toString().trim();

        boolean hasError = false;

        if (TextUtils.isEmpty(parentName)) {
            parentNameLayout.setError(getString(R.string.message_validation_required));
            hasError = true;
        } else if (ValidationUtils.exceedsMaxLength(parentName, ValidationUtils.MAX_SHORT_TEXT)) {
            parentNameLayout.setError(getString(
                    R.string.message_validation_max_length,
                    ValidationUtils.MAX_SHORT_TEXT
            ));
            hasError = true;
        }

        String normalizedPhone = PhoneUtils.normalizeToE164(phoneRaw);
        if (TextUtils.isEmpty(phoneRaw)) {
            phoneLayout.setError(getString(R.string.message_validation_required));
            hasError = true;
        } else if (TextUtils.isEmpty(normalizedPhone)) {
            phoneLayout.setError(getString(R.string.message_validation_phone_invalid));
            hasError = true;
        }

        if (TextUtils.isEmpty(area)) {
            areaLayout.setError(getString(R.string.message_validation_required));
            hasError = true;
        } else if (ValidationUtils.exceedsMaxLength(area, ValidationUtils.MAX_SHORT_TEXT)) {
            areaLayout.setError(getString(
                    R.string.message_validation_max_length,
                    ValidationUtils.MAX_SHORT_TEXT
            ));
            hasError = true;
        }

        if (!TextUtils.isEmpty(address)
                && ValidationUtils.exceedsMaxLength(address, ValidationUtils.MAX_SHORT_TEXT)) {
            addressLayout.setError(getString(
                    R.string.message_validation_max_length,
                    ValidationUtils.MAX_SHORT_TEXT
            ));
            hasError = true;
        }

        if (TextUtils.isEmpty(interestedIn)) {
            interestedInLayout.setError(getString(R.string.message_validation_required));
            hasError = true;
        }

        String phone = CreateEditLeadMode.EDIT.equals(mode) && existingLead != null
                ? existingLead.getPhone()
                : normalizedPhone;
        List<StudentEntity> students = collectStudents(phone);
        if (studentsContainer.getChildCount() == 0) {
            studentsErrorText.setVisibility(View.VISIBLE);
            studentsErrorText.setText(R.string.message_validation_students_required);
            hasError = true;
        } else if (students.isEmpty()) {
            hasError = true;
        }

        if (hasError) {
            return;
        }

        long now = System.currentTimeMillis();
        String currentUserId = UserSession.getCurrentUserId();

        LeadEntity lead = new LeadEntity(phone);
        lead.setParentName(parentName);
        lead.setArea(area);
        lead.setAddress(TextUtils.isEmpty(address) ? null : address);
        lead.setInterestedIn(interestedIn.toUpperCase());

        if (existingLead != null) {
            lead.setServerId(existingLead.getServerId());
            lead.setStatus(existingLead.getStatus());
            lead.setNextFollowUpAt(existingLead.getNextFollowUpAt());
            lead.setLastFollowedUpAt(existingLead.getLastFollowedUpAt());
            lead.setLastFollowedUpByUserId(existingLead.getLastFollowedUpByUserId());
            lead.setActiveTaskLocalId(existingLead.getActiveTaskLocalId());
            lead.setCreatedAt(existingLead.getCreatedAt());
            lead.setCreatedByUserId(existingLead.getCreatedByUserId());
            lead.setLastSyncedAt(existingLead.getLastSyncedAt());
        } else {
            lead.setStatus("NEW");
            lead.setCreatedAt(now);
            lead.setCreatedByUserId(currentUserId);
            lead.setLastSyncedAt(0L);
        }

        lead.setUpdatedAt(now);
        lead.setUpdatedByUserId(currentUserId);
        lead.setSyncStatus(SyncStatus.PENDING);
        lead.setDeleted(false);

        createEditLeadViewModel.saveLeadAndStudents(mode, lead, students);
    }

    private void renderSaving(@Nullable Boolean saving) {
        isSaving = Boolean.TRUE.equals(saving);
        if (loadingView != null) {
            loadingView.setVisibility(isSaving ? View.VISIBLE : View.GONE);
        }
        if (saveButton != null) {
            saveButton.setEnabled(!isSaving);
        }
        if (cancelButton != null) {
            cancelButton.setEnabled(!isSaving);
        }
        if (addStudentButton != null) {
            addStudentButton.setEnabled(!isSaving);
        }
    }

    private void showError(@NonNull String message) {
        if (errorStateView == null) {
            return;
        }
        errorStateView.setVisibility(View.VISIBLE);
        if (errorTitleText != null) {
            errorTitleText.setText(R.string.error_title_generic);
        }
        if (errorMessageText != null) {
            errorMessageText.setText(message);
        }
    }

    private void hideError() {
        if (errorStateView != null) {
            errorStateView.setVisibility(View.GONE);
        }
    }

    @NonNull
    private List<StudentEntity> collectStudents(@NonNull String leadPhone) {
        long now = System.currentTimeMillis();
        String currentUserId = UserSession.getCurrentUserId();

        List<StudentEntity> students = new ArrayList<>();
        boolean rowHasValidationError = false;

        for (int i = 0; i < studentsContainer.getChildCount(); i++) {
            View row = studentsContainer.getChildAt(i);
            TextInputLayout studentNameLayout = row.findViewById(R.id.til_student_name);
            TextInputLayout classSeekingLayout = row.findViewById(R.id.til_class_seeking);
            TextInputEditText studentNameInput = row.findViewById(R.id.et_student_name);
            AutoCompleteTextView classSeekingDropdown = row.findViewById(R.id.actv_class_seeking);

            studentNameLayout.setError(null);
            classSeekingLayout.setError(null);

            String studentName = textOf(studentNameInput);
            String classSeeking = classSeekingDropdown.getText() == null
                    ? ""
                    : classSeekingDropdown.getText().toString().trim();

            boolean missingRequired = false;
            if (TextUtils.isEmpty(studentName)) {
                studentNameLayout.setError(getString(R.string.message_validation_required));
                missingRequired = true;
            } else if (ValidationUtils.exceedsMaxLength(studentName, ValidationUtils.MAX_SHORT_TEXT)) {
                studentNameLayout.setError(getString(
                        R.string.message_validation_max_length,
                        ValidationUtils.MAX_SHORT_TEXT
                ));
                missingRequired = true;
            }
            if (TextUtils.isEmpty(classSeeking)) {
                classSeekingLayout.setError(getString(R.string.message_validation_required));
                missingRequired = true;
            }

            if (missingRequired) {
                rowHasValidationError = true;
                continue;
            }

            StudentEntity studentEntity = new StudentEntity();
            StudentEntity existingMetadata = row.getTag() instanceof StudentEntity
                    ? (StudentEntity) row.getTag()
                    : null;

            if (existingMetadata != null && existingMetadata.getLocalId() > 0) {
                studentEntity.setLocalId(existingMetadata.getLocalId());
                studentEntity.setServerId(existingMetadata.getServerId());
                studentEntity.setCreatedAt(existingMetadata.getCreatedAt());
                studentEntity.setCreatedByUserId(existingMetadata.getCreatedByUserId());
                studentEntity.setLastSyncedAt(existingMetadata.getLastSyncedAt());
            }

            studentEntity.setLeadPhone(leadPhone);
            studentEntity.setName(studentName);
            studentEntity.setClassSeeking(classSeeking);
            if (studentEntity.getCreatedAt() <= 0) {
                studentEntity.setCreatedAt(now);
            }
            studentEntity.setUpdatedAt(now);
            if (TextUtils.isEmpty(studentEntity.getCreatedByUserId())) {
                studentEntity.setCreatedByUserId(currentUserId);
            }
            studentEntity.setUpdatedByUserId(currentUserId);
            studentEntity.setSyncStatus(SyncStatus.PENDING);
            if (studentEntity.getLastSyncedAt() < 0) {
                studentEntity.setLastSyncedAt(0L);
            }
            studentEntity.setDeleted(false);
            students.add(studentEntity);
        }

        if (rowHasValidationError) {
            students.clear();
        }

        return students;
    }

    private void clearInputErrors() {
        parentNameLayout.setError(null);
        phoneLayout.setError(null);
        areaLayout.setError(null);
        addressLayout.setError(null);
        interestedInLayout.setError(null);
        studentsErrorText.setVisibility(View.GONE);
    }

    @NonNull
    private String textOf(@NonNull TextInputEditText editText) {
        return editText.getText() == null ? "" : editText.getText().toString().trim();
    }
}
