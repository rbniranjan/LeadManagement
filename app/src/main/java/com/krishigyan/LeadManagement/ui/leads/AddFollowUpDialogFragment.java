package com.krishigyan.LeadManagement.ui.leads;

import android.app.DatePickerDialog;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.DialogFragment;

import com.krishigyan.LeadManagement.R;
import com.krishigyan.LeadManagement.utils.DateUtils;
import com.krishigyan.LeadManagement.utils.ValidationUtils;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.util.Calendar;

public class AddFollowUpDialogFragment extends DialogFragment {

    public interface SaveResultCallback {
        void onSuccess();

        void onError(@Nullable String message);
    }

    public interface OnFollowUpSavedListener {
        void onFollowUpSaved(@NonNull String type,
                             @NonNull String outcome,
                             long nextFollowUpAt,
                             @Nullable String notes,
                             @NonNull SaveResultCallback callback);
    }

    private TextInputLayout nextFollowUpDateLayout;
    private TextInputLayout typeLayout;
    private TextInputLayout outcomeLayout;
    private TextInputLayout notesLayout;
    private AutoCompleteTextView typeDropdown;
    private AutoCompleteTextView outcomeDropdown;
    private TextInputEditText nextFollowUpDateInput;
    private TextInputEditText notesInput;
    private MaterialButton cancelButton;
    private MaterialButton saveButton;
    private View loadingView;
    private TextView loadingMessageText;
    private View errorStateView;
    private TextView errorTitleText;
    private TextView errorMessageText;
    private MaterialButton retryButton;

    private long selectedNextFollowUpAt;
    private boolean submitting;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.dialog_add_follow_up, container, false);
    }

    @Override
    public void onStart() {
        super.onStart();
        if (getDialog() != null && getDialog().getWindow() != null) {
            int width = (int) (getResources().getDisplayMetrics().widthPixels * 0.92f);
            getDialog().getWindow().setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT);
        }
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        nextFollowUpDateLayout = view.findViewById(R.id.til_next_follow_up_date);
        typeLayout = view.findViewById(R.id.til_follow_up_type);
        outcomeLayout = view.findViewById(R.id.til_follow_up_outcome);
        notesLayout = view.findViewById(R.id.til_notes);
        typeDropdown = view.findViewById(R.id.actv_follow_up_type);
        outcomeDropdown = view.findViewById(R.id.actv_follow_up_outcome);
        nextFollowUpDateInput = view.findViewById(R.id.et_next_follow_up_date);
        notesInput = view.findViewById(R.id.et_notes);

        setupDropdowns();
        setupDatePicker();

        cancelButton = view.findViewById(R.id.btn_cancel_follow_up);
        saveButton = view.findViewById(R.id.btn_save_follow_up);
        loadingView = view.findViewById(R.id.progress_follow_up);
        loadingMessageText = view.findViewById(R.id.tv_loading_message);
        errorStateView = view.findViewById(R.id.layout_follow_up_error);
        errorTitleText = view.findViewById(R.id.tv_error_title);
        errorMessageText = view.findViewById(R.id.tv_error_message);
        retryButton = view.findViewById(R.id.btn_error_retry);

        if (loadingMessageText != null) {
            loadingMessageText.setText(R.string.message_follow_up_saving);
        }
        if (retryButton != null) {
            retryButton.setText(R.string.label_retry);
            retryButton.setOnClickListener(v -> {
                hideError();
                submit();
            });
        }

        cancelButton.setOnClickListener(v -> dismiss());
        saveButton.setOnClickListener(v -> submit());
        setSubmitting(false);
        hideError();
    }

    private void setupDropdowns() {
        ArrayAdapter<CharSequence> typeAdapter = ArrayAdapter.createFromResource(
                requireContext(),
                R.array.follow_up_type_options,
                android.R.layout.simple_list_item_1
        );
        typeDropdown.setAdapter(typeAdapter);
        typeDropdown.setText(getResources().getStringArray(R.array.follow_up_type_options)[0], false);

        ArrayAdapter<CharSequence> outcomeAdapter = ArrayAdapter.createFromResource(
                requireContext(),
                R.array.follow_up_outcome_options,
                android.R.layout.simple_list_item_1
        );
        outcomeDropdown.setAdapter(outcomeAdapter);
        outcomeDropdown.setText(getResources().getStringArray(R.array.follow_up_outcome_options)[0], false);
    }

    private void setupDatePicker() {
        nextFollowUpDateInput.setOnClickListener(v -> openDatePicker());
        nextFollowUpDateInput.setOnFocusChangeListener((v, hasFocus) -> {
            if (hasFocus) {
                openDatePicker();
            }
        });
    }

    private void openDatePicker() {
        final Calendar calendar = Calendar.getInstance();
        if (selectedNextFollowUpAt > 0) {
            calendar.setTimeInMillis(selectedNextFollowUpAt);
        }

        DatePickerDialog datePickerDialog = new DatePickerDialog(
                requireContext(),
                (view, year, month, dayOfMonth) -> {
                    Calendar selected = Calendar.getInstance();
                    selected.set(Calendar.YEAR, year);
                    selected.set(Calendar.MONTH, month);
                    selected.set(Calendar.DAY_OF_MONTH, dayOfMonth);
                    selected.set(Calendar.HOUR_OF_DAY, 10);
                    selected.set(Calendar.MINUTE, 0);
                    selected.set(Calendar.SECOND, 0);
                    selected.set(Calendar.MILLISECOND, 0);

                    selectedNextFollowUpAt = selected.getTimeInMillis();
                    nextFollowUpDateInput.setText(DateUtils.formatTimestamp(selectedNextFollowUpAt));
                    nextFollowUpDateLayout.setError(null);
                },
                calendar.get(Calendar.YEAR),
                calendar.get(Calendar.MONTH),
                calendar.get(Calendar.DAY_OF_MONTH)
        );
        datePickerDialog.show();
    }

    private void submit() {
        if (submitting) {
            return;
        }
        typeLayout.setError(null);
        outcomeLayout.setError(null);
        nextFollowUpDateLayout.setError(null);
        notesLayout.setError(null);

        if (selectedNextFollowUpAt <= 0L) {
            nextFollowUpDateLayout.setError(getString(R.string.message_validation_next_follow_up_required));
            return;
        }

        String type = typeDropdown.getText() == null ? "" : typeDropdown.getText().toString().trim();
        String outcome = outcomeDropdown.getText() == null ? "" : outcomeDropdown.getText().toString().trim();
        String notes = notesInput.getText() == null ? null : notesInput.getText().toString().trim();

        boolean hasError = false;
        if (TextUtils.isEmpty(type)) {
            typeLayout.setError(getString(R.string.message_validation_required));
            hasError = true;
        }
        if (TextUtils.isEmpty(outcome)) {
            outcomeLayout.setError(getString(R.string.message_validation_required));
            hasError = true;
        }
        if (!TextUtils.isEmpty(notes)
                && ValidationUtils.exceedsMaxLength(notes, ValidationUtils.MAX_NOTES_TEXT)) {
            notesLayout.setError(getString(
                    R.string.message_validation_max_length,
                    ValidationUtils.MAX_NOTES_TEXT
            ));
            hasError = true;
        }
        if (hasError) {
            return;
        }

        if (getParentFragment() instanceof OnFollowUpSavedListener) {
            setSubmitting(true);
            hideError();
            ((OnFollowUpSavedListener) getParentFragment()).onFollowUpSaved(
                    type,
                    outcome,
                    selectedNextFollowUpAt,
                    TextUtils.isEmpty(notes) ? null : notes,
                    new SaveResultCallback() {
                        @Override
                        public void onSuccess() {
                            if (!isAdded()) {
                                return;
                            }
                            setSubmitting(false);
                            dismissAllowingStateLoss();
                        }

                        @Override
                        public void onError(@Nullable String message) {
                            if (!isAdded()) {
                                return;
                            }
                            setSubmitting(false);
                            showError(TextUtils.isEmpty(message)
                                    ? getString(R.string.message_save_failed)
                                    : message);
                        }
                    }
            );
            return;
        }
        dismissAllowingStateLoss();
    }

    private void setSubmitting(boolean isSubmitting) {
        submitting = isSubmitting;
        if (loadingView != null) {
            loadingView.setVisibility(submitting ? View.VISIBLE : View.GONE);
        }
        if (saveButton != null) {
            saveButton.setEnabled(!submitting);
        }
        if (cancelButton != null) {
            cancelButton.setEnabled(!submitting);
        }
    }

    private void showError(@NonNull String message) {
        if (errorStateView == null) {
            return;
        }
        errorStateView.setVisibility(View.VISIBLE);
        if (errorTitleText != null) {
            errorTitleText.setText(getString(R.string.error_title_generic));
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
}
