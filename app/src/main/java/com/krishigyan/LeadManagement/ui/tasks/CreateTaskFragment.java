package com.krishigyan.LeadManagement.ui.tasks;

import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.lifecycle.ViewModelProvider;

import com.krishigyan.LeadManagement.R;
import com.krishigyan.LeadManagement.data.local.entity.TaskEntity;
import com.krishigyan.LeadManagement.data.local.entity.UserEntity;
import com.krishigyan.LeadManagement.ui.common.BaseFragment;
import com.krishigyan.LeadManagement.utils.DateUtils;
import com.krishigyan.LeadManagement.utils.SyncStatus;
import com.krishigyan.LeadManagement.utils.TaskStatus;
import com.krishigyan.LeadManagement.utils.ValidationUtils;
import com.krishigyan.LeadManagement.viewmodel.CreateEditTaskMode;
import com.krishigyan.LeadManagement.viewmodel.TasksViewModel;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class CreateTaskFragment extends BaseFragment {

    private static final String ARG_MODE = "arg_mode";
    private static final String ARG_TASK_LOCAL_ID = "arg_task_local_id";

    private String mode = CreateEditTaskMode.CREATE;
    private long taskLocalId = -1L;

    private TasksViewModel tasksViewModel;

    @Nullable
    private TaskEntity existingTask;

    private TextInputLayout dateLayout;
    private TextInputLayout assignLayout;
    private TextInputLayout areaLayout;
    private TextInputLayout notesLayout;

    private TextInputEditText dateInput;
    private AutoCompleteTextView assignDropdown;
    private TextInputEditText areaInput;
    private TextInputEditText startTimeInput;
    private TextInputEditText endTimeInput;
    private TextInputEditText notesInput;
    private MaterialButton deleteButton;

    private final Map<String, String> assignDisplayToUserId = new HashMap<>();

    @Nullable
    private Long selectedDateMillis;
    @Nullable
    private Long selectedStartTimeMillis;
    @Nullable
    private Long selectedEndTimeMillis;

    public static CreateTaskFragment newCreateInstance() {
        Bundle args = new Bundle();
        args.putString(ARG_MODE, CreateEditTaskMode.CREATE);
        CreateTaskFragment fragment = new CreateTaskFragment();
        fragment.setArguments(args);
        return fragment;
    }

    public static CreateTaskFragment newEditInstance(long taskLocalId) {
        Bundle args = new Bundle();
        args.putString(ARG_MODE, CreateEditTaskMode.EDIT);
        args.putLong(ARG_TASK_LOCAL_ID, taskLocalId);
        CreateTaskFragment fragment = new CreateTaskFragment();
        fragment.setArguments(args);
        return fragment;
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (getArguments() != null) {
            String parsedMode = getArguments().getString(ARG_MODE, CreateEditTaskMode.CREATE);
            mode = CreateEditTaskMode.EDIT.equals(parsedMode)
                    ? CreateEditTaskMode.EDIT
                    : CreateEditTaskMode.CREATE;
            taskLocalId = getArguments().getLong(ARG_TASK_LOCAL_ID, -1L);
        }
    }

    @Override
    protected int getLayoutResId() {
        return R.layout.fragment_create_task;
    }

    @Override
    protected int getTitleResId() {
        return CreateEditTaskMode.EDIT.equals(mode)
                ? R.string.title_edit_task
                : R.string.title_create_task;
    }

    @Override
    protected boolean isTopLevelScreen() {
        return false;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        tasksViewModel = new ViewModelProvider(requireActivity()).get(TasksViewModel.class);
        if (!tasksViewModel.isAdmin()) {
            Toast.makeText(requireContext(), R.string.message_task_admin_only, Toast.LENGTH_SHORT).show();
            requireActivity().getOnBackPressedDispatcher().onBackPressed();
            return;
        }

        bindViews(view);
        setupActions(view);
        observeFieldStaff();
        initializeDateDefaults();

        if (CreateEditTaskMode.EDIT.equals(mode) && taskLocalId > 0) {
            loadExistingTask(taskLocalId);
        } else {
            deleteButton.setVisibility(View.GONE);
        }
    }

    private void bindViews(@NonNull View root) {
        dateLayout = root.findViewById(R.id.til_task_date);
        assignLayout = root.findViewById(R.id.til_task_assign_to);
        areaLayout = root.findViewById(R.id.til_task_area_place);
        notesLayout = root.findViewById(R.id.til_task_notes);

        dateInput = root.findViewById(R.id.et_task_date);
        assignDropdown = root.findViewById(R.id.actv_task_assign_to);
        areaInput = root.findViewById(R.id.et_task_area_place);
        startTimeInput = root.findViewById(R.id.et_task_start_time);
        endTimeInput = root.findViewById(R.id.et_task_end_time);
        notesInput = root.findViewById(R.id.et_task_notes);
        deleteButton = root.findViewById(R.id.btn_task_delete);
    }

    private void setupActions(@NonNull View root) {
        MaterialButton cancelButton = root.findViewById(R.id.btn_task_cancel);
        MaterialButton saveButton = root.findViewById(R.id.btn_task_save);

        dateInput.setOnClickListener(v -> showDatePicker());
        startTimeInput.setOnClickListener(v -> showTimePicker(true));
        endTimeInput.setOnClickListener(v -> showTimePicker(false));

        cancelButton.setOnClickListener(v ->
                requireActivity().getOnBackPressedDispatcher().onBackPressed());
        saveButton.setOnClickListener(v -> onSaveClicked());
        deleteButton.setOnClickListener(v -> onDeleteClicked());
    }

    private void observeFieldStaff() {
        tasksViewModel.getFieldStaffUsers().observe(getViewLifecycleOwner(), this::bindAssignOptions);
    }

    private void bindAssignOptions(@Nullable List<UserEntity> fieldStaffUsers) {
        assignDisplayToUserId.clear();
        List<String> displayValues = new ArrayList<>();
        if (fieldStaffUsers != null) {
            for (UserEntity userEntity : fieldStaffUsers) {
                String display = buildDisplayName(userEntity);
                displayValues.add(display);
                assignDisplayToUserId.put(display, userEntity.getUserId());
            }
        }

        if (displayValues.isEmpty()) {
            String fallback = tasksViewModel.getCurrentUserId();
            displayValues.add(fallback);
            assignDisplayToUserId.put(fallback, fallback);
        }

        ArrayAdapter<String> adapter = new ArrayAdapter<>(
                requireContext(),
                android.R.layout.simple_list_item_1,
                displayValues
        );
        assignDropdown.setAdapter(adapter);

        if (TextUtils.isEmpty(assignDropdown.getText())) {
            assignDropdown.setText(displayValues.get(0), false);
        }
    }

    @NonNull
    private String buildDisplayName(@NonNull UserEntity userEntity) {
        String name = TextUtils.isEmpty(userEntity.getName()) ? userEntity.getUserId() : userEntity.getName();
        if (TextUtils.isEmpty(userEntity.getPhone())) {
            return name;
        }
        return name + " (" + userEntity.getPhone() + ")";
    }

    private void initializeDateDefaults() {
        if (selectedDateMillis != null) {
            return;
        }
        selectedDateMillis = DateUtils.todayStartMillis();
        dateInput.setText(DateUtils.formatIsoDate(DateUtils.todayIsoDate()));
    }

    private void loadExistingTask(long localId) {
        tasksViewModel.getTaskByLocalId(localId).observe(getViewLifecycleOwner(), taskEntity -> {
            if (taskEntity == null) {
                return;
            }
            existingTask = taskEntity;
            bindExistingTask(taskEntity);
        });
    }

    private void bindExistingTask(@NonNull TaskEntity taskEntity) {
        dateInput.setText(DateUtils.formatIsoDate(taskEntity.getDate()));
        selectedDateMillis = DateUtils.isoDateToMillis(taskEntity.getDate());

        String assignDisplay = resolveAssigneeDisplay(taskEntity.getAssignedToUserId());
        assignDropdown.setText(assignDisplay, false);
        areaInput.setText(taskEntity.getAreaPlace());
        notesInput.setText(taskEntity.getNotes());

        selectedStartTimeMillis = taskEntity.getStartTime();
        selectedEndTimeMillis = taskEntity.getEndTime();
        startTimeInput.setText(selectedStartTimeMillis == null
                ? ""
                : DateUtils.formatTime(selectedStartTimeMillis));
        endTimeInput.setText(selectedEndTimeMillis == null
                ? ""
                : DateUtils.formatTime(selectedEndTimeMillis));
    }

    @NonNull
    private String resolveAssigneeDisplay(@Nullable String userId) {
        if (TextUtils.isEmpty(userId)) {
            return tasksViewModel.getCurrentUserId();
        }
        for (Map.Entry<String, String> entry : assignDisplayToUserId.entrySet()) {
            if (userId.equals(entry.getValue())) {
                return entry.getKey();
            }
        }
        assignDisplayToUserId.put(userId, userId);
        return userId;
    }

    private void onSaveClicked() {
        clearErrors();
        String dateIso = DateUtils.toIsoDate(selectedDateMillis);
        String assignDisplay = assignDropdown.getText() == null
                ? ""
                : assignDropdown.getText().toString().trim();
        String assignedToUserId = assignDisplayToUserId.get(assignDisplay);
        String areaPlace = textOf(areaInput);
        String notes = textOf(notesInput);

        boolean hasError = false;
        if (TextUtils.isEmpty(dateIso)) {
            dateLayout.setError(getString(R.string.message_validation_required));
            hasError = true;
        }
        if (TextUtils.isEmpty(assignedToUserId)) {
            assignLayout.setError(getString(R.string.message_validation_required));
            hasError = true;
        }
        if (TextUtils.isEmpty(areaPlace)) {
            areaLayout.setError(getString(R.string.message_validation_required));
            hasError = true;
        } else if (ValidationUtils.exceedsMaxLength(areaPlace, ValidationUtils.MAX_SHORT_TEXT)) {
            areaLayout.setError(getString(
                    R.string.message_validation_max_length,
                    ValidationUtils.MAX_SHORT_TEXT
            ));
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

        long now = System.currentTimeMillis();
        String currentUser = tasksViewModel.getCurrentUserId();

        TaskEntity taskEntity = new TaskEntity();
        if (existingTask != null) {
            taskEntity.setLocalId(existingTask.getLocalId());
            taskEntity.setServerId(existingTask.getServerId());
            taskEntity.setStatus(existingTask.getStatus());
            taskEntity.setStartedAt(existingTask.getStartedAt());
            taskEntity.setCompletedAt(existingTask.getCompletedAt());
            taskEntity.setDoneAt(existingTask.getDoneAt());
            taskEntity.setCreatedAt(existingTask.getCreatedAt());
            taskEntity.setCreatedByUserId(existingTask.getCreatedByUserId());
            taskEntity.setLastSyncedAt(existingTask.getLastSyncedAt());
        } else {
            taskEntity.setStatus(TaskStatus.PENDING);
            taskEntity.setCreatedAt(now);
            taskEntity.setCreatedByUserId(currentUser);
            taskEntity.setLastSyncedAt(0L);
        }

        taskEntity.setDate(dateIso);
        taskEntity.setAssignedToUserId(assignedToUserId);
        taskEntity.setAreaPlace(areaPlace);
        taskEntity.setNotes(TextUtils.isEmpty(notes) ? null : notes);
        taskEntity.setStartTime(resolveTimeInput(startTimeInput, selectedStartTimeMillis));
        taskEntity.setEndTime(resolveTimeInput(endTimeInput, selectedEndTimeMillis));
        taskEntity.setUpdatedAt(now);
        taskEntity.setUpdatedByUserId(currentUser);
        taskEntity.setSyncStatus(SyncStatus.PENDING);
        taskEntity.setDeleted(false);

        tasksViewModel.saveTask(taskEntity, new TasksViewModel.BasicActionListener() {
            @Override
            public void onSuccess() {
                Toast.makeText(requireContext(), R.string.message_task_saved, Toast.LENGTH_SHORT).show();
                requireActivity().getOnBackPressedDispatcher().onBackPressed();
            }

            @Override
            public void onError(@NonNull String message) {
                Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void onDeleteClicked() {
        if (existingTask == null) {
            return;
        }
        new AlertDialog.Builder(requireContext())
                .setTitle(R.string.dialog_delete_task_title)
                .setMessage(R.string.dialog_delete_task_message)
                .setNegativeButton(R.string.label_cancel, (dialog, which) -> dialog.dismiss())
                .setPositiveButton(R.string.label_delete, (dialog, which) ->
                        tasksViewModel.deleteTask(existingTask.getLocalId(),
                                new TasksViewModel.BasicActionListener() {
                                    @Override
                                    public void onSuccess() {
                                        Toast.makeText(requireContext(),
                                                R.string.message_task_deleted,
                                                Toast.LENGTH_SHORT).show();
                                        requireActivity().getOnBackPressedDispatcher().onBackPressed();
                                    }

                                    @Override
                                    public void onError(@NonNull String message) {
                                        Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
                                    }
                                }))
                .show();
    }

    private void showDatePicker() {
        Calendar calendar = Calendar.getInstance();
        if (selectedDateMillis != null) {
            calendar.setTimeInMillis(selectedDateMillis);
        }
        DatePickerDialog picker = new DatePickerDialog(
                requireContext(),
                (view, year, month, dayOfMonth) -> {
                    Calendar selected = Calendar.getInstance();
                    selected.set(Calendar.YEAR, year);
                    selected.set(Calendar.MONTH, month);
                    selected.set(Calendar.DAY_OF_MONTH, dayOfMonth);
                    selected.set(Calendar.HOUR_OF_DAY, 0);
                    selected.set(Calendar.MINUTE, 0);
                    selected.set(Calendar.SECOND, 0);
                    selected.set(Calendar.MILLISECOND, 0);
                    selectedDateMillis = selected.getTimeInMillis();
                    dateInput.setText(DateUtils.formatIsoDate(DateUtils.toIsoDate(selectedDateMillis)));
                },
                calendar.get(Calendar.YEAR),
                calendar.get(Calendar.MONTH),
                calendar.get(Calendar.DAY_OF_MONTH)
        );
        picker.show();
    }

    private void showTimePicker(boolean forStart) {
        Calendar calendar = Calendar.getInstance();
        Long initial = forStart ? selectedStartTimeMillis : selectedEndTimeMillis;
        if (initial != null) {
            calendar.setTimeInMillis(initial);
        }
        TimePickerDialog picker = new TimePickerDialog(
                requireContext(),
                (view, hourOfDay, minute) -> {
                    long dateBase = selectedDateMillis != null
                            ? selectedDateMillis
                            : DateUtils.todayStartMillis();
                    Calendar selected = Calendar.getInstance();
                    selected.setTimeInMillis(dateBase);
                    selected.set(Calendar.HOUR_OF_DAY, hourOfDay);
                    selected.set(Calendar.MINUTE, minute);
                    selected.set(Calendar.SECOND, 0);
                    selected.set(Calendar.MILLISECOND, 0);
                    if (forStart) {
                        selectedStartTimeMillis = selected.getTimeInMillis();
                        startTimeInput.setText(DateUtils.formatTime(selectedStartTimeMillis));
                    } else {
                        selectedEndTimeMillis = selected.getTimeInMillis();
                        endTimeInput.setText(DateUtils.formatTime(selectedEndTimeMillis));
                    }
                },
                calendar.get(Calendar.HOUR_OF_DAY),
                calendar.get(Calendar.MINUTE),
                false
        );
        picker.show();
    }

    @Nullable
    private Long resolveTimeInput(@NonNull TextInputEditText input, @Nullable Long selectedTimeMillis) {
        String text = textOf(input);
        if (TextUtils.isEmpty(text)) {
            return null;
        }
        return selectedTimeMillis;
    }

    @NonNull
    private String textOf(@NonNull TextInputEditText editText) {
        return editText.getText() == null ? "" : editText.getText().toString().trim();
    }

    private void clearErrors() {
        dateLayout.setError(null);
        assignLayout.setError(null);
        areaLayout.setError(null);
        notesLayout.setError(null);
    }
}
