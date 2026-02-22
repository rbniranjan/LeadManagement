package com.krishigyan.LeadManagement.ui.performance;

import android.app.DatePickerDialog;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.krishigyan.LeadManagement.MainActivity;
import com.krishigyan.LeadManagement.R;
import com.krishigyan.LeadManagement.data.local.entity.UserEntity;
import com.krishigyan.LeadManagement.data.local.model.PerformanceFilters;
import com.krishigyan.LeadManagement.data.local.model.PerformanceKpi;
import com.krishigyan.LeadManagement.data.local.model.StaffPerformanceItem;
import com.krishigyan.LeadManagement.ui.common.BaseFragment;
import com.krishigyan.LeadManagement.ui.leads.LeadsFilteredFragment;
import com.krishigyan.LeadManagement.utils.DateUtils;
import com.krishigyan.LeadManagement.utils.PerformanceLeadFilterType;
import com.krishigyan.LeadManagement.utils.ValidationUtils;
import com.krishigyan.LeadManagement.utils.UserRoles;
import com.krishigyan.LeadManagement.utils.UserSession;
import com.krishigyan.LeadManagement.viewmodel.PerformanceViewModel;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class PerformanceFragment extends BaseFragment implements PerformanceStaffAdapter.OnStaffActionListener {

    private static final String STAFF_OPTION_ALL = "ALL";

    private PerformanceViewModel performanceViewModel;
    private PerformanceStaffAdapter staffAdapter;

    private TextInputLayout fromDateLayout;
    private TextInputLayout toDateLayout;
    private TextInputLayout areaLayout;
    private TextInputEditText fromDateInput;
    private TextInputEditText toDateInput;
    private TextInputEditText areaInput;
    private AutoCompleteTextView roleDropdown;
    private AutoCompleteTextView staffDropdown;

    private TextView kpiLeadsText;
    private TextView kpiFollowUpsText;
    private TextView kpiConversionsText;
    private TextView kpiOverdueText;
    private View emptyStateLayout;
    private TextView emptyTitleText;
    private TextView emptyMessageText;
    private View progressView;

    private MaterialCardView kpiLeadsCard;
    private MaterialCardView kpiFollowUpsCard;
    private MaterialCardView kpiConversionsCard;
    private MaterialCardView kpiOverdueCard;

    private final Map<String, String> staffDisplayToUserId = new HashMap<>();

    @Nullable
    private Long fromMillis;
    @Nullable
    private Long toMillis;
    @Nullable
    private String pendingStaffUserId;

    @Override
    protected int getLayoutResId() {
        return R.layout.fragment_performance;
    }

    @Override
    protected int getTitleResId() {
        return R.string.title_performance;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        if (!UserRoles.ADMIN.equals(UserSession.getCurrentUserRole())) {
            Toast.makeText(requireContext(), R.string.performance_admin_only, Toast.LENGTH_SHORT).show();
            return;
        }

        performanceViewModel = new ViewModelProvider(this).get(PerformanceViewModel.class);
        bindViews(view);
        setupRoleDropdown();
        setupDatePickers();
        setupButtons(view);
        setupKpiActions();
        setupStaffList(view);
        observeViewModel();
    }

    private void bindViews(@NonNull View root) {
        fromDateLayout = root.findViewById(R.id.til_performance_from_date);
        toDateLayout = root.findViewById(R.id.til_performance_to_date);
        areaLayout = root.findViewById(R.id.til_performance_area);
        fromDateInput = root.findViewById(R.id.et_performance_from_date);
        toDateInput = root.findViewById(R.id.et_performance_to_date);
        areaInput = root.findViewById(R.id.et_performance_area);
        roleDropdown = root.findViewById(R.id.actv_performance_role);
        staffDropdown = root.findViewById(R.id.actv_performance_staff);

        kpiLeadsText = root.findViewById(R.id.tv_kpi_total_leads);
        kpiFollowUpsText = root.findViewById(R.id.tv_kpi_total_followups);
        kpiConversionsText = root.findViewById(R.id.tv_kpi_total_conversions);
        kpiOverdueText = root.findViewById(R.id.tv_kpi_total_overdue);

        kpiLeadsCard = root.findViewById(R.id.card_kpi_total_leads);
        kpiFollowUpsCard = root.findViewById(R.id.card_kpi_total_followups);
        kpiConversionsCard = root.findViewById(R.id.card_kpi_total_conversions);
        kpiOverdueCard = root.findViewById(R.id.card_kpi_total_overdue);

        emptyStateLayout = root.findViewById(R.id.layout_performance_empty_state);
        emptyTitleText = root.findViewById(R.id.tv_empty_title);
        emptyMessageText = root.findViewById(R.id.tv_empty_message);
        progressView = root.findViewById(R.id.progress_performance);
    }

    private void setupRoleDropdown() {
        String[] roleOptions = getResources().getStringArray(R.array.performance_role_options);
        roleDropdown.setAdapter(new ArrayAdapter<>(
                requireContext(),
                android.R.layout.simple_list_item_1,
                roleOptions
        ));
        roleDropdown.setOnItemClickListener((parent, view, position, id) -> {
            String selectedRole = parent.getItemAtPosition(position).toString();
            pendingStaffUserId = null;
            bindStaffOptions(new ArrayList<>());
            performanceViewModel.loadStaffOptions(selectedRole);
        });
    }

    private void setupDatePickers() {
        fromDateInput.setOnClickListener(v -> showDatePicker(true));
        toDateInput.setOnClickListener(v -> showDatePicker(false));
    }

    private void setupButtons(@NonNull View root) {
        MaterialButton applyButton = root.findViewById(R.id.btn_performance_apply);
        MaterialButton resetButton = root.findViewById(R.id.btn_performance_reset);

        applyButton.setText(R.string.label_apply);
        resetButton.setText(R.string.label_reset);

        applyButton.setOnClickListener(v -> onApplyClicked());
        resetButton.setOnClickListener(v -> performanceViewModel.resetFilters());
    }

    private void setupKpiActions() {
        kpiLeadsCard.setOnClickListener(v -> navigateToFilteredLeads(PerformanceLeadFilterType.CREATED_BY, null));
        kpiFollowUpsCard.setOnClickListener(v ->
                navigateToFilteredLeads(PerformanceLeadFilterType.FOLLOWED_UP_BY, null));
        kpiConversionsCard.setOnClickListener(v ->
                navigateToFilteredLeads(PerformanceLeadFilterType.CONVERTED, null));
        kpiOverdueCard.setOnClickListener(v ->
                navigateToFilteredLeads(PerformanceLeadFilterType.OVERDUE, null));
    }

    private void setupStaffList(@NonNull View root) {
        RecyclerView recyclerView = root.findViewById(R.id.recycler_staff_performance);
        recyclerView.setLayoutManager(new LinearLayoutManager(requireContext()));
        staffAdapter = new PerformanceStaffAdapter(this);
        recyclerView.setAdapter(staffAdapter);
    }

    private void observeViewModel() {
        performanceViewModel.getFilterState().observe(getViewLifecycleOwner(), this::bindFilterState);
        performanceViewModel.getKpi().observe(getViewLifecycleOwner(), this::bindKpi);
        performanceViewModel.getStaffPerformance().observe(getViewLifecycleOwner(), this::bindStaffMetrics);
        performanceViewModel.getStaffOptions().observe(getViewLifecycleOwner(), this::bindStaffOptions);
        performanceViewModel.getLoading().observe(getViewLifecycleOwner(), isLoading ->
                progressView.setVisibility(Boolean.TRUE.equals(isLoading) ? View.VISIBLE : View.GONE));
    }

    private void bindFilterState(@NonNull PerformanceFilters filters) {
        fromMillis = filters.getFromMillis();
        toMillis = filters.getToMillis();
        pendingStaffUserId = filters.getStaffUserId();

        fromDateInput.setText(DateUtils.formatIsoDate(DateUtils.toIsoDate(filters.getFromMillis())));
        toDateInput.setText(DateUtils.formatIsoDate(DateUtils.toIsoDate(filters.getToMillis())));
        areaInput.setText(filters.getAreaQuery() == null ? "" : filters.getAreaQuery());
        roleDropdown.setText(filters.getRole(), false);

        performanceViewModel.loadStaffOptions(filters.getRole());
    }

    private void bindKpi(@Nullable PerformanceKpi data) {
        PerformanceKpi kpi = data == null ? new PerformanceKpi() : data;
        kpiLeadsText.setText(String.valueOf(kpi.getTotalLeadsCreated()));
        kpiFollowUpsText.setText(String.valueOf(kpi.getTotalFollowUpsLogged()));
        kpiConversionsText.setText(String.valueOf(kpi.getTotalConversions()));
        kpiOverdueText.setText(String.valueOf(kpi.getTotalOverdueFollowUps()));
    }

    private void bindStaffMetrics(@Nullable List<StaffPerformanceItem> items) {
        List<StaffPerformanceItem> safeItems = items == null ? new ArrayList<>() : items;
        staffAdapter.submitList(safeItems);
        boolean isEmpty = safeItems.isEmpty();
        emptyStateLayout.setVisibility(isEmpty ? View.VISIBLE : View.GONE);
        emptyTitleText.setText(R.string.performance_empty_title);
        emptyMessageText.setText(R.string.performance_empty_message);
    }

    private void bindStaffOptions(@Nullable List<UserEntity> users) {
        List<String> displayValues = new ArrayList<>();
        displayValues.add(STAFF_OPTION_ALL);
        staffDisplayToUserId.clear();
        staffDisplayToUserId.put(STAFF_OPTION_ALL, null);

        if (users != null) {
            for (UserEntity userEntity : users) {
                String displayName = buildStaffDisplayName(userEntity);
                displayValues.add(displayName);
                staffDisplayToUserId.put(displayName, userEntity.getUserId());
            }
        }

        staffDropdown.setAdapter(new ArrayAdapter<>(
                requireContext(),
                android.R.layout.simple_list_item_1,
                displayValues
        ));

        String selectedDisplay = STAFF_OPTION_ALL;
        if (!TextUtils.isEmpty(pendingStaffUserId)) {
            for (Map.Entry<String, String> entry : staffDisplayToUserId.entrySet()) {
                if (pendingStaffUserId.equals(entry.getValue())) {
                    selectedDisplay = entry.getKey();
                    break;
                }
            }
        }
        staffDropdown.setText(selectedDisplay, false);
    }

    @NonNull
    private String buildStaffDisplayName(@NonNull UserEntity userEntity) {
        String name = TextUtils.isEmpty(userEntity.getName()) ? userEntity.getUserId() : userEntity.getName();
        return name + " (" + userEntity.getRole() + ")";
    }

    private void onApplyClicked() {
        clearErrors();
        String selectedRole = roleDropdown.getText() == null
                ? PerformanceFilters.ROLE_ALL
                : roleDropdown.getText().toString().trim();
        if (TextUtils.isEmpty(selectedRole)) {
            selectedRole = PerformanceFilters.ROLE_ALL;
        }

        String staffDisplay = staffDropdown.getText() == null
                ? STAFF_OPTION_ALL
                : staffDropdown.getText().toString().trim();
        String staffUserId = staffDisplayToUserId.get(staffDisplay);
        String area = areaInput.getText() == null ? "" : areaInput.getText().toString().trim();

        if (fromMillis == null || toMillis == null) {
            fromDateLayout.setError(getString(R.string.message_validation_required));
            toDateLayout.setError(getString(R.string.message_validation_required));
            return;
        }

        if (fromMillis > toMillis) {
            toDateLayout.setError(getString(R.string.performance_invalid_date_range));
            return;
        }
        if (!TextUtils.isEmpty(area)
                && ValidationUtils.exceedsMaxLength(area, ValidationUtils.MAX_SHORT_TEXT)) {
            areaLayout.setError(getString(
                    R.string.message_validation_max_length,
                    ValidationUtils.MAX_SHORT_TEXT
            ));
            return;
        }

        PerformanceFilters filters = new PerformanceFilters();
        filters.setFromMillis(fromMillis);
        filters.setToMillis(toMillis);
        filters.setRole(selectedRole);
        filters.setStaffUserId(staffUserId);
        filters.setAreaQuery(TextUtils.isEmpty(area) ? null : area);

        performanceViewModel.applyFilters(filters);
    }

    private void navigateToFilteredLeads(@NonNull String filterType, @Nullable String userIdOverride) {
        PerformanceFilters filters = performanceViewModel.getFilterState().getValue();
        if (filters == null || !(requireActivity() instanceof MainActivity)) {
            return;
        }

        String selectedUserId = userIdOverride != null ? userIdOverride : filters.getStaffUserId();
        ((MainActivity) requireActivity()).navigateToInnerScreen(
                LeadsFilteredFragment.newInstance(
                        filterType,
                        filters.getFromMillis(),
                        filters.getToMillis(),
                        selectedUserId,
                        filters.getAreaQuery()
                ),
                getString(R.string.title_leads)
        );
    }

    @Override
    public void onViewLeads(@NonNull StaffPerformanceItem item) {
        navigateToFilteredLeads(PerformanceLeadFilterType.CREATED_BY, item.getUserId());
    }

    private void showDatePicker(boolean isFromDate) {
        Calendar calendar = Calendar.getInstance();
        Long initialValue = isFromDate ? fromMillis : toMillis;
        if (initialValue != null) {
            calendar.setTimeInMillis(initialValue);
        }

        DatePickerDialog picker = new DatePickerDialog(
                requireContext(),
                (view, year, month, dayOfMonth) -> {
                    Calendar selected = Calendar.getInstance();
                    selected.set(Calendar.YEAR, year);
                    selected.set(Calendar.MONTH, month);
                    selected.set(Calendar.DAY_OF_MONTH, dayOfMonth);
                    selected.set(Calendar.HOUR_OF_DAY, isFromDate ? 0 : 23);
                    selected.set(Calendar.MINUTE, isFromDate ? 0 : 59);
                    selected.set(Calendar.SECOND, isFromDate ? 0 : 59);
                    selected.set(Calendar.MILLISECOND, isFromDate ? 0 : 999);

                    long selectedMillis = selected.getTimeInMillis();
                    if (isFromDate) {
                        fromMillis = selectedMillis;
                        fromDateInput.setText(DateUtils.formatIsoDate(DateUtils.toIsoDate(selectedMillis)));
                    } else {
                        toMillis = selectedMillis;
                        toDateInput.setText(DateUtils.formatIsoDate(DateUtils.toIsoDate(selectedMillis)));
                    }
                },
                calendar.get(Calendar.YEAR),
                calendar.get(Calendar.MONTH),
                calendar.get(Calendar.DAY_OF_MONTH)
        );
        picker.show();
    }

    private void clearErrors() {
        fromDateLayout.setError(null);
        toDateLayout.setError(null);
        areaLayout.setError(null);
    }
}
