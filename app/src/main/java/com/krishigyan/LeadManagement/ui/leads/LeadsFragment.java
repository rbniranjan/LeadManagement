package com.krishigyan.LeadManagement.ui.leads;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.pdf.PdfDocument;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.Filter;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.core.content.FileProvider;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.viewpager2.widget.ViewPager2;

import com.krishigyan.LeadManagement.MainActivity;
import com.krishigyan.LeadManagement.R;
import com.krishigyan.LeadManagement.data.local.entity.LeadEntity;
import com.krishigyan.LeadManagement.data.local.entity.TaskEntity;
import com.krishigyan.LeadManagement.ui.common.BaseFragment;
import com.krishigyan.LeadManagement.ui.tasks.TaskDetailFragment;
import com.krishigyan.LeadManagement.utils.DateUtils;
import com.krishigyan.LeadManagement.utils.LocationProvider;
import com.krishigyan.LeadManagement.utils.LocationSnapshot;
import com.krishigyan.LeadManagement.utils.PermissionUxHelper;
import com.krishigyan.LeadManagement.utils.TaskStatus;
import com.krishigyan.LeadManagement.utils.UserRoles;
import com.krishigyan.LeadManagement.utils.UserSession;
import com.krishigyan.LeadManagement.utils.ValidationUtils;
import com.krishigyan.LeadManagement.viewmodel.LeadsViewModel;
import com.krishigyan.LeadManagement.viewmodel.TasksViewModel;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.android.material.tabs.TabLayout;
import com.google.android.material.tabs.TabLayoutMediator;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class LeadsFragment extends BaseFragment implements LeadListAdapter.OnLeadClickListener {

    private static final class FilterOption {
        @NonNull
        private final String label;
        @NonNull
        private final String value;

        private FilterOption(@NonNull String label, @NonNull String value) {
            this.label = label;
            this.value = value;
        }
    }

    private static final class NoFilterArrayAdapter extends ArrayAdapter<String> {
        @NonNull
        private final List<String> source;
        @NonNull
        private final Filter noOpFilter = new Filter() {
            @Override
            protected FilterResults performFiltering(CharSequence constraint) {
                FilterResults results = new FilterResults();
                results.values = new ArrayList<>(source);
                results.count = source.size();
                return results;
            }

            @Override
            protected void publishResults(CharSequence constraint, FilterResults results) {
                clear();
                addAll(source);
                notifyDataSetChanged();
            }
        };

        private NoFilterArrayAdapter(@NonNull Context context, @NonNull List<String> source) {
            super(context, android.R.layout.simple_list_item_1, new ArrayList<>(source));
            this.source = source;
        }

        @NonNull
        @Override
        public Filter getFilter() {
            return noOpFilter;
        }
    }

    private static final String EXPORT_FORMAT_PDF = "PDF";
    private static final String EXPORT_FORMAT_EXCEL = "EXCEL";
    public static final String ARG_INITIAL_TAB = "arg_initial_tab";
    private static final long ACTION_LOADER_DELAY_MS = 350L;

    private LeadsViewModel leadsViewModel;
    private TasksViewModel tasksViewModel;
    private LocationProvider locationProvider;

    private MaterialCardView activeTaskBanner;
    private TextView activeTaskText;
    private MaterialButton viewTaskButton;
    private MaterialButton stopTaskButton;
    private View progressView;
    private TextView loadingMessageText;
    private View errorStateView;
    private TextView errorTitleText;
    private TextView errorMessageText;
    private MaterialButton errorRetryButton;

    @Nullable
    private TaskEntity activeStartedTask;
    @Nullable
    private MaterialToolbar toolbar;
    @Nullable
    private ViewPager2 leadsViewPager;
    @Nullable
    private AutoCompleteTextView classFilterDropdown;
    @Nullable
    private AutoCompleteTextView statusFilterDropdown;
    @Nullable
    private ArrayAdapter<String> classFilterAdapter;
    @Nullable
    private ArrayAdapter<String> statusFilterAdapter;
    @Nullable
    private AlertDialog reportGenerationDialog;

    private boolean isLocationDialogVisible;
    private boolean taskActionInFlight;
    private boolean reportGenerationInFlight;
    private int initialTab = LeadListPageFragment.TAB_ALL;
    @NonNull
    private String selectedClassValue = LeadsViewModel.CLASS_FILTER_ALL;
    @NonNull
    private String selectedStatusValue = LeadsViewModel.STATUS_FILTER_ALL;
    private final Handler uiHandler = new Handler(Looper.getMainLooper());
    private final Runnable showActionLoaderRunnable = () -> {
        if (taskActionInFlight && progressView != null) {
            progressView.setVisibility(View.VISIBLE);
        }
    };
    private final List<FilterOption> classFilterOptions = new ArrayList<>();
    private final List<String> classFilterLabels = new ArrayList<>();
    private final List<FilterOption> statusFilterOptions = new ArrayList<>();

    public static LeadsFragment newInstance(int initialTab) {
        LeadsFragment fragment = new LeadsFragment();
        Bundle args = new Bundle();
        args.putInt(ARG_INITIAL_TAB, initialTab);
        fragment.setArguments(args);
        return fragment;
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (getArguments() != null) {
            int parsed = getArguments().getInt(ARG_INITIAL_TAB, LeadListPageFragment.TAB_ALL);
            if (parsed < LeadListPageFragment.TAB_ALL || parsed > LeadListPageFragment.TAB_DUE_TODAY) {
                initialTab = LeadListPageFragment.TAB_ALL;
            } else {
                initialTab = parsed;
            }
        }
    }

    @Override
    protected int getLayoutResId() {
        return R.layout.fragment_leads;
    }

    @Override
    protected int getTitleResId() {
        return R.string.title_leads;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        leadsViewModel = new ViewModelProvider(this).get(LeadsViewModel.class);
        tasksViewModel = new ViewModelProvider(requireActivity()).get(TasksViewModel.class);
        locationProvider = new LocationProvider(this);
        toolbar = requireActivity().findViewById(R.id.toolbar);

        setupTabs(view);
        setupSearch(view);
        setupLeadFilters(view);
        observeFilterSelectionState();
        setupFab(view);
        setupTransientUi(view);
        setupActiveTaskBanner(view);
    }

    @Override
    public void onResume() {
        super.onResume();
        setupToolbarMenu();
    }

    @Override
    public void onDestroyView() {
        uiHandler.removeCallbacks(showActionLoaderRunnable);
        hideReportGenerationDialog();
        clearToolbarMenu();
        toolbar = null;
        leadsViewPager = null;
        classFilterDropdown = null;
        statusFilterDropdown = null;
        classFilterAdapter = null;
        statusFilterAdapter = null;
        super.onDestroyView();
    }

    private void setupTransientUi(@NonNull View root) {
        progressView = root.findViewById(R.id.progress_leads);
        loadingMessageText = root.findViewById(R.id.tv_loading_message);
        errorStateView = root.findViewById(R.id.layout_leads_error);
        errorTitleText = root.findViewById(R.id.tv_error_title);
        errorMessageText = root.findViewById(R.id.tv_error_message);
        errorRetryButton = root.findViewById(R.id.btn_error_retry);
        if (loadingMessageText != null) {
            loadingMessageText.setText(R.string.loading_task_action);
        }
        if (errorRetryButton != null) {
            errorRetryButton.setText(R.string.label_retry);
            errorRetryButton.setOnClickListener(v -> stopActiveTaskWithLocation());
        }
        hideError();
        renderTaskActionLoading(false);
    }

    private void setupTabs(@NonNull View root) {
        TabLayout tabLayout = root.findViewById(R.id.tab_layout_leads);
        leadsViewPager = root.findViewById(R.id.viewpager_leads);
        if (leadsViewPager == null) {
            return;
        }

        leadsViewPager.setAdapter(new LeadTabsPagerAdapter(this));

        new TabLayoutMediator(tabLayout, leadsViewPager, (tab, position) -> {
            if (position == LeadListPageFragment.TAB_OVERDUE) {
                tab.setText(R.string.tab_overdue);
            } else if (position == LeadListPageFragment.TAB_DUE_TODAY) {
                tab.setText(R.string.tab_due_today);
            } else {
                tab.setText(R.string.tab_all);
            }
        }).attach();

        leadsViewPager.setCurrentItem(initialTab, false);
    }

    private void setupSearch(@NonNull View root) {
        View searchContainer = root.findViewById(R.id.include_search_input);
        TextInputLayout searchLayout = searchContainer instanceof TextInputLayout
                ? (TextInputLayout) searchContainer
                : root.findViewById(R.id.til_input);
        TextInputEditText searchInput = searchContainer != null
                ? searchContainer.findViewById(R.id.et_input)
                : root.findViewById(R.id.et_input);
        if (searchLayout == null || searchInput == null) {
            return;
        }

        searchLayout.setHint(getString(R.string.hint_search_leads));
        searchInput.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
                // No-op.
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                leadsViewModel.setSearchQuery(ValidationUtils.sanitizeSearchQuery(
                        s == null ? "" : s.toString()
                ));
            }

            @Override
            public void afterTextChanged(Editable s) {
                // No-op.
            }
        });
    }

    private void setupLeadFilters(@NonNull View root) {
        statusFilterOptions.clear();
        statusFilterOptions.add(new FilterOption(
                getString(R.string.lead_filter_all_statuses),
                LeadsViewModel.STATUS_FILTER_ALL
        ));
        statusFilterOptions.add(new FilterOption("NEW", "NEW"));
        statusFilterOptions.add(new FilterOption("ACTIVE", "ACTIVE"));
        statusFilterOptions.add(new FilterOption("CONVERTED", "CONVERTED"));
        statusFilterOptions.add(new FilterOption("LOST", "LOST"));

        View classFilterContainer = root.findViewById(R.id.include_area_filter_dropdown);
        View statusFilterContainer = root.findViewById(R.id.include_status_filter_dropdown);
        if (classFilterContainer == null || statusFilterContainer == null) {
            return;
        }

        TextInputLayout classFilterLayout = classFilterContainer instanceof TextInputLayout
                ? (TextInputLayout) classFilterContainer
                : classFilterContainer.findViewById(R.id.til_dropdown);
        classFilterDropdown = classFilterContainer.findViewById(R.id.actv_dropdown);
        TextInputLayout statusFilterLayout = statusFilterContainer instanceof TextInputLayout
                ? (TextInputLayout) statusFilterContainer
                : statusFilterContainer.findViewById(R.id.til_dropdown);
        statusFilterDropdown = statusFilterContainer.findViewById(R.id.actv_dropdown);
        if (classFilterLayout == null
                || classFilterDropdown == null
                || statusFilterLayout == null
                || statusFilterDropdown == null) {
            return;
        }

        classFilterLayout.setHint(getString(R.string.hint_filter_class));
        statusFilterLayout.setHint(getString(R.string.hint_filter_status));

        classFilterOptions.clear();
        classFilterOptions.add(new FilterOption(
                getString(R.string.lead_filter_all_classes),
                LeadsViewModel.CLASS_FILTER_ALL
        ));
        String[] classOptionsFromForm = getResources().getStringArray(R.array.class_seeking_options);
        for (String className : classOptionsFromForm) {
            if (className == null || className.trim().isEmpty()) {
                continue;
            }
            classFilterOptions.add(new FilterOption(className.trim(), className.trim()));
        }
        classFilterLabels.clear();
        for (FilterOption option : classFilterOptions) {
            classFilterLabels.add(option.label);
        }
        classFilterAdapter = new NoFilterArrayAdapter(requireContext(), classFilterLabels);
        classFilterDropdown.setAdapter(classFilterAdapter);
        classFilterDropdown.setText(classFilterLabels.get(0), false);
        configureDropdownBehavior(classFilterDropdown);
        classFilterDropdown.setOnItemClickListener((parent, view, position, id) -> {
            String value = resolveFilterValue(classFilterOptions, position, LeadsViewModel.CLASS_FILTER_ALL);
            selectedClassValue = value;
            leadsViewModel.setClassFilter(value);
        });

        List<String> statusLabels = new ArrayList<>();
        for (FilterOption option : statusFilterOptions) {
            statusLabels.add(option.label);
        }
        statusFilterAdapter = new NoFilterArrayAdapter(requireContext(), statusLabels);
        statusFilterDropdown.setAdapter(statusFilterAdapter);
        statusFilterDropdown.setText(statusLabels.get(0), false);
        configureDropdownBehavior(statusFilterDropdown);
        statusFilterDropdown.setOnItemClickListener((parent, view, position, id) -> {
            String value = resolveFilterValue(statusFilterOptions, position, LeadsViewModel.STATUS_FILTER_ALL);
            selectedStatusValue = value;
            leadsViewModel.setStatusFilter(value);
        });
    }

    private void observeFilterSelectionState() {
        leadsViewModel.getClassFilter().observe(getViewLifecycleOwner(), selectedClass -> {
            selectedClassValue = selectedClass == null ? LeadsViewModel.CLASS_FILTER_ALL : selectedClass;
            applyDropdownSelection(classFilterDropdown, classFilterOptions, selectedClassValue);
        });

        leadsViewModel.getStatusFilter().observe(getViewLifecycleOwner(), selectedStatus -> {
            selectedStatusValue = selectedStatus == null ? LeadsViewModel.STATUS_FILTER_ALL : selectedStatus;
            applyDropdownSelection(statusFilterDropdown, statusFilterOptions, selectedStatusValue);
        });
    }

    private void applyDropdownSelection(@Nullable AutoCompleteTextView dropdown,
                                        @NonNull List<FilterOption> options,
                                        @NonNull String selectedValue) {
        if (dropdown == null || options.isEmpty()) {
            return;
        }
        String label = options.get(0).label;
        for (FilterOption option : options) {
            if (option.value.equals(selectedValue)) {
                label = option.label;
                break;
            }
        }
        dropdown.setText(label, false);
    }

    private void configureDropdownBehavior(@NonNull AutoCompleteTextView dropdown) {
        int dropDownHeight = getResources().getDimensionPixelSize(R.dimen.dropdown_menu_height);
        dropdown.setThreshold(0);
        dropdown.setDropDownHeight(dropDownHeight);
        dropdown.setOnClickListener(v -> dropdown.showDropDown());
    }

    private boolean containsFilterValue(@NonNull List<FilterOption> options, @NonNull String value) {
        for (FilterOption option : options) {
            if (option.value.equals(value)) {
                return true;
            }
        }
        return false;
    }

    @NonNull
    private String resolveFilterValue(@NonNull List<FilterOption> options,
                                      int position,
                                      @NonNull String fallback) {
        if (position < 0 || position >= options.size()) {
            return fallback;
        }
        return options.get(position).value;
    }

    private void setupFab(@NonNull View root) {
        FloatingActionButton addLeadFab = root.findViewById(R.id.fab_add_lead);
        addLeadFab.setOnClickListener(v -> {
            if (requireActivity() instanceof MainActivity) {
                ((MainActivity) requireActivity()).navigateToInnerScreen(
                        CreateEditLeadFragment.newCreateInstance(),
                        getString(R.string.title_create_lead)
                );
            }
        });
    }

    private void setupActiveTaskBanner(@NonNull View root) {
        activeTaskBanner = root.findViewById(R.id.card_active_task_banner);
        activeTaskText = root.findViewById(R.id.tv_active_task_text);
        viewTaskButton = root.findViewById(R.id.btn_active_task_view);
        stopTaskButton = root.findViewById(R.id.btn_active_task_stop);

        if (!UserRoles.FIELD_STAFF.equals(UserSession.getCurrentUserRole())) {
            activeTaskBanner.setVisibility(View.GONE);
            return;
        }

        tasksViewModel.getActiveStartedTaskForUser(UserSession.getCurrentUserId())
                .observe(getViewLifecycleOwner(), task -> {
                    activeStartedTask = task;
                    boolean hasActiveTask = task != null
                            && TaskStatus.STARTED.equalsIgnoreCase(task.getStatus());
                    activeTaskBanner.setVisibility(hasActiveTask ? View.VISIBLE : View.GONE);

                    if (hasActiveTask) {
                        String areaPlace = task.getAreaPlace();
                        if (areaPlace == null || areaPlace.trim().isEmpty()) {
                            areaPlace = getString(R.string.lead_area_fallback);
                        }
                        activeTaskText.setText(
                                getString(R.string.active_task_banner_format, areaPlace)
                        );
                    }
                });

        viewTaskButton.setOnClickListener(v -> {
            if (activeStartedTask == null || !(requireActivity() instanceof MainActivity)) {
                return;
            }
            ((MainActivity) requireActivity()).navigateToInnerScreen(
                    TaskDetailFragment.newInstance(activeStartedTask.getLocalId()),
                    getString(R.string.title_task_detail)
            );
        });

        stopTaskButton.setOnClickListener(v -> stopActiveTaskWithLocation());
    }

    private void setupToolbarMenu() {
        if (toolbar == null) {
            return;
        }
        toolbar.getMenu().clear();
        toolbar.inflateMenu(R.menu.menu_leads);
        toolbar.setOnMenuItemClickListener(item -> {
            if (item.getItemId() == R.id.action_export_leads) {
                showExportChoiceDialog();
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

    private void showExportChoiceDialog() {
        if (!isAdded()) {
            return;
        }
        if (reportGenerationInFlight) {
            return;
        }
        String[] options = new String[]{
                getString(R.string.export_format_pdf),
                getString(R.string.export_format_excel)
        };
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.label_export)
                .setItems(options, (dialog, which) -> {
                    if (which == 0) {
                        exportCurrentTabAndOpenViewer(EXPORT_FORMAT_PDF);
                    } else if (which == 1) {
                        exportCurrentTabAndOpenViewer(EXPORT_FORMAT_EXCEL);
                    }
                })
                .setNegativeButton(R.string.label_cancel, (dialog, which) -> dialog.dismiss())
                .show();
    }

    private void exportCurrentTabAndOpenViewer(@NonNull String format) {
        if (!isAdded()) {
            return;
        }
        LeadListPageFragment currentPage = findCurrentLeadPageFragment();
        if (currentPage == null) {
            Toast.makeText(requireContext(), R.string.message_export_no_data, Toast.LENGTH_SHORT).show();
            return;
        }
        List<LeadEntity> rows = currentPage.getFilteredLeadsSnapshot();
        if (rows.isEmpty()) {
            Toast.makeText(requireContext(), R.string.message_export_no_data, Toast.LENGTH_SHORT).show();
            return;
        }
        if (reportGenerationInFlight) {
            return;
        }

        final int tabType = currentPage.getTabType();
        final Context appContext = requireContext().getApplicationContext();
        final List<LeadEntity> exportRows = new ArrayList<>(rows);
        reportGenerationInFlight = true;
        showReportGenerationDialog();
        new Thread(() -> {
            try {
                File exportDir = new File(appContext.getCacheDir(), "exports");
                if (!exportDir.exists() && !exportDir.mkdirs()) {
                    throw new IOException("Unable to create export directory.");
                }
                File file = EXPORT_FORMAT_PDF.equals(format)
                        ? writePdfFile(exportRows, tabType, exportDir)
                        : writeCsvFile(exportRows, tabType, exportDir);
                String mimeType = EXPORT_FORMAT_PDF.equals(format)
                        ? "application/pdf"
                        : "text/csv";
                Uri fileUri = FileProvider.getUriForFile(
                        appContext,
                        appContext.getPackageName() + ".fileprovider",
                        file
                );
                uiHandler.post(() -> {
                    reportGenerationInFlight = false;
                    hideReportGenerationDialog();
                    openReportViewer(fileUri, file.getName(), mimeType, file.length(), file.lastModified());
                });
            } catch (Throwable throwable) {
                uiHandler.post(() -> {
                    reportGenerationInFlight = false;
                    hideReportGenerationDialog();
                    if (!isAdded()) {
                        return;
                    }
                    Toast.makeText(
                            requireContext(),
                            getString(R.string.message_export_failed),
                            Toast.LENGTH_SHORT
                    ).show();
                });
            }
        }).start();
    }

    private void showReportGenerationDialog() {
        if (!isAdded()) {
            return;
        }
        if (reportGenerationDialog != null && reportGenerationDialog.isShowing()) {
            return;
        }
        View content = LayoutInflater.from(requireContext())
                .inflate(R.layout.dialog_report_generating, null, false);
        reportGenerationDialog = new MaterialAlertDialogBuilder(requireContext())
                .setView(content)
                .setCancelable(false)
                .create();
        reportGenerationDialog.setCanceledOnTouchOutside(false);
        reportGenerationDialog.show();
    }

    private void hideReportGenerationDialog() {
        if (reportGenerationDialog != null) {
            reportGenerationDialog.dismiss();
            reportGenerationDialog = null;
        }
    }

    private void openReportViewer(@NonNull Uri fileUri,
                                  @NonNull String fileName,
                                  @NonNull String mimeType,
                                  long fileSizeBytes,
                                  long generatedAtMillis) {
        if (!isAdded() || !(requireActivity() instanceof MainActivity)) {
            return;
        }
        ((MainActivity) requireActivity()).navigateToInnerScreen(
                ReportViewerFragment.newInstance(
                        fileUri,
                        fileName,
                        mimeType,
                        fileSizeBytes,
                        generatedAtMillis
                ),
                getString(R.string.title_report_preview)
        );
    }

    @NonNull
    private File writeCsvFile(@NonNull List<LeadEntity> leads,
                              int tabType,
                              @NonNull File exportDir) throws IOException {
        File file = new File(exportDir, buildExportFileName(tabType, "csv"));
        try (OutputStreamWriter writer = new OutputStreamWriter(
                new FileOutputStream(file),
                StandardCharsets.UTF_8
        )) {
            writer.write("parentName,phone,area,status,nextFollowUpDate\n");
            for (LeadEntity lead : leads) {
                writer.write(csvEscape(lead.getParentName()));
                writer.write(',');
                writer.write(csvEscape(lead.getPhone()));
                writer.write(',');
                writer.write(csvEscape(lead.getArea()));
                writer.write(',');
                writer.write(csvEscape(normalizeLeadStatus(lead)));
                writer.write(',');
                writer.write(csvEscape(formatTimestampOrBlank(lead.getNextFollowUpAt())));
                writer.write('\n');
            }
        }
        return file;
    }

    @NonNull
    private File writePdfFile(@NonNull List<LeadEntity> leads,
                              int tabType,
                              @NonNull File exportDir) throws IOException {
        File file = new File(exportDir, buildExportFileName(tabType, "pdf"));

        PdfDocument document = new PdfDocument();
        Paint titlePaint = new Paint();
        titlePaint.setTextSize(14f);
        titlePaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        Paint metaPaint = new Paint();
        metaPaint.setTextSize(10f);
        Paint headerPaint = new Paint();
        headerPaint.setTextSize(9f);
        headerPaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        Paint cellPaint = new Paint();
        cellPaint.setTextSize(9f);
        Paint linePaint = new Paint();
        linePaint.setStrokeWidth(1f);

        final int pageWidth = 595;
        final int pageHeight = 842;
        final int margin = 24;
        final int rowHeight = 18;
        final String[] headers = new String[]{
                "Parent Name", "Phone", "Area", "Status", "Next Follow-up Date"
        };
        final int[] widths = new int[]{120, 88, 95, 84, 165};
        final int[] maxChars = new int[]{23, 15, 16, 12, 29};

        int pageNumber = 1;
        PdfDocument.Page page = document.startPage(new PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create());
        Canvas canvas = page.getCanvas();

        int y = margin + 14;
        canvas.drawText(getString(R.string.export_pdf_title), margin, y, titlePaint);
        y += 14;
        canvas.drawText(getString(R.string.export_scope_current_tab, resolveTabTitle(tabType)), margin, y, metaPaint);
        y += 12;
        canvas.drawText(getString(R.string.export_generated_at, DateUtils.formatTimestamp(System.currentTimeMillis())), margin, y, metaPaint);
        y += 20;
        y = drawPdfHeader(canvas, headers, widths, margin, y, rowHeight, headerPaint, linePaint);

        for (LeadEntity lead : leads) {
            if (y + rowHeight > pageHeight - margin) {
                document.finishPage(page);
                pageNumber++;
                page = document.startPage(
                        new PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
                );
                canvas = page.getCanvas();
                y = margin + 14;
                canvas.drawText(getString(R.string.export_pdf_title), margin, y, titlePaint);
                y += 20;
                y = drawPdfHeader(canvas, headers, widths, margin, y, rowHeight, headerPaint, linePaint);
            }

            String[] rowValues = new String[]{
                    normalizeText(lead.getParentName()),
                    normalizeText(lead.getPhone()),
                    normalizeText(lead.getArea()),
                    normalizeLeadStatus(lead),
                    formatTimestampOrBlank(lead.getNextFollowUpAt())
            };
            y = drawPdfRow(canvas, rowValues, widths, maxChars, margin, y, rowHeight, cellPaint, linePaint);
        }

        document.finishPage(page);
        try (FileOutputStream out = new FileOutputStream(file)) {
            document.writeTo(out);
        } finally {
            document.close();
        }

        return file;
    }

    private int drawPdfHeader(@NonNull Canvas canvas,
                              @NonNull String[] headers,
                              @NonNull int[] widths,
                              int margin,
                              int y,
                              int rowHeight,
                              @NonNull Paint textPaint,
                              @NonNull Paint linePaint) {
        int x = margin;
        for (int i = 0; i < headers.length; i++) {
            canvas.drawText(headers[i], x + 2, y, textPaint);
            x += widths[i];
        }
        int topLine = y - 10;
        int bottomLine = y + 6;
        canvas.drawLine(margin, topLine, margin + totalWidth(widths), topLine, linePaint);
        canvas.drawLine(margin, bottomLine, margin + totalWidth(widths), bottomLine, linePaint);
        return y + rowHeight;
    }

    private int drawPdfRow(@NonNull Canvas canvas,
                           @NonNull String[] values,
                           @NonNull int[] widths,
                           @NonNull int[] maxChars,
                           int margin,
                           int y,
                           int rowHeight,
                           @NonNull Paint textPaint,
                           @NonNull Paint linePaint) {
        int x = margin;
        for (int i = 0; i < values.length; i++) {
            canvas.drawText(truncate(values[i], maxChars[i]), x + 2, y, textPaint);
            x += widths[i];
        }
        canvas.drawLine(margin, y + 6, margin + totalWidth(widths), y + 6, linePaint);
        return y + rowHeight;
    }

    private int totalWidth(@NonNull int[] widths) {
        int total = 0;
        for (int width : widths) {
            total += width;
        }
        return total;
    }

    @NonNull
    private String truncate(@NonNull String value, int maxChars) {
        if (value.length() <= maxChars) {
            return value;
        }
        if (maxChars <= 1) {
            return value.substring(0, maxChars);
        }
        return value.substring(0, maxChars - 1) + "…";
    }

    @NonNull
    private String buildExportFileName(int tabType, @NonNull String extension) {
        String timestamp = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date());
        return "LeadReport_" + timestamp + "." + extension;
    }

    @NonNull
    private String resolveTabTitle(int tabType) {
        if (tabType == LeadListPageFragment.TAB_OVERDUE) {
            return getString(R.string.tab_overdue);
        }
        if (tabType == LeadListPageFragment.TAB_DUE_TODAY) {
            return getString(R.string.tab_due_today);
        }
        return getString(R.string.tab_all);
    }

    @Nullable
    private LeadListPageFragment findCurrentLeadPageFragment() {
        int currentTab = leadsViewPager == null
                ? LeadListPageFragment.TAB_ALL
                : leadsViewPager.getCurrentItem();
        LeadListPageFragment fallback = null;
        List<Fragment> fragments = getChildFragmentManager().getFragments();
        for (Fragment fragment : fragments) {
            if (!(fragment instanceof LeadListPageFragment)) {
                continue;
            }
            LeadListPageFragment page = (LeadListPageFragment) fragment;
            if (page.getTabType() != currentTab) {
                continue;
            }
            if (page.getView() != null) {
                return page;
            }
            fallback = page;
        }
        return fallback;
    }

    @NonNull
    private String normalizeLeadStatus(@NonNull LeadEntity lead) {
        String status = lead.getStatus();
        if (status == null || status.trim().isEmpty()) {
            return "NEW";
        }
        return status.trim().toUpperCase(Locale.US);
    }

    @NonNull
    private String formatTimestampOrBlank(long millis) {
        if (millis <= 0L) {
            return "";
        }
        return DateUtils.formatTimestamp(millis);
    }

    @NonNull
    private String normalizeText(@Nullable String value) {
        return value == null ? "" : value;
    }

    @NonNull
    private String csvEscape(@Nullable String value) {
        String safe = value == null ? "" : value;
        if (safe.contains(",") || safe.contains("\"") || safe.contains("\n")) {
            return "\"" + safe.replace("\"", "\"\"") + "\"";
        }
        return safe;
    }

    private void stopActiveTaskWithLocation() {
        if (activeStartedTask == null || taskActionInFlight) {
            return;
        }
        renderTaskActionLoading(true);
        if (!locationProvider.hasLocationPermission()) {
            handleMissingLocationPermission(() -> completeActiveTask(LocationSnapshot.missingPermission()));
            return;
        }
        locationProvider.fetchBestEffortLocation(this::completeActiveTask);
    }

    private void completeActiveTask(@NonNull LocationSnapshot locationSnapshot) {
        tasksViewModel.stopActiveTask(locationSnapshot, new TasksViewModel.BasicActionListener() {
            @Override
            public void onSuccess() {
                renderTaskActionLoading(false);
                hideError();
                Toast.makeText(requireContext(), R.string.message_task_completed, Toast.LENGTH_SHORT).show();
            }

            @Override
            public void onError(@NonNull String message) {
                renderTaskActionLoading(false);
                showError(message);
                Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void handleMissingLocationPermission(@NonNull Runnable continueWithFallback) {
        if (PermissionUxHelper.shouldShowLocationRationale(requireContext())) {
            PermissionUxHelper.markLocationRationaleShown(requireContext());
            showLocationRationaleDialog();
        } else {
            showLocationSettingsDialog();
        }
        continueWithFallback.run();
    }

    private void showLocationRationaleDialog() {
        if (isLocationDialogVisible) {
            return;
        }
        isLocationDialogVisible = true;
        new AlertDialog.Builder(requireContext())
                .setTitle(R.string.dialog_location_permission_rationale_title)
                .setMessage(R.string.dialog_location_permission_rationale_message)
                .setPositiveButton(R.string.label_allow, (dialog, which) -> {
                    isLocationDialogVisible = false;
                    locationProvider.requestCoarseLocationPermission();
                })
                .setNegativeButton(R.string.label_continue, (dialog, which) -> {
                    isLocationDialogVisible = false;
                    dialog.dismiss();
                })
                .setOnDismissListener(dialog -> isLocationDialogVisible = false)
                .show();
    }

    private void showLocationSettingsDialog() {
        if (isLocationDialogVisible) {
            return;
        }
        isLocationDialogVisible = true;
        new AlertDialog.Builder(requireContext())
                .setTitle(R.string.dialog_location_title)
                .setMessage(R.string.dialog_location_permission_settings_message)
                .setPositiveButton(R.string.label_open_settings, (dialog, which) -> {
                    isLocationDialogVisible = false;
                    PermissionUxHelper.openAppSettings(requireContext());
                })
                .setNegativeButton(R.string.label_continue, (dialog, which) -> {
                    isLocationDialogVisible = false;
                    dialog.dismiss();
                })
                .setOnDismissListener(dialog -> isLocationDialogVisible = false)
                .show();
    }

    private void renderTaskActionLoading(boolean loading) {
        taskActionInFlight = loading;
        uiHandler.removeCallbacks(showActionLoaderRunnable);
        if (loading) {
            uiHandler.postDelayed(showActionLoaderRunnable, ACTION_LOADER_DELAY_MS);
        } else if (progressView != null) {
            progressView.setVisibility(View.GONE);
        }
        if (stopTaskButton != null) {
            stopTaskButton.setEnabled(!loading);
        }
        if (viewTaskButton != null) {
            viewTaskButton.setEnabled(!loading);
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

    @Override
    public void onLeadClick(@NonNull LeadEntity lead) {
        if (requireActivity() instanceof MainActivity) {
            ((MainActivity) requireActivity()).navigateToInnerScreen(
                    LeadDetailFragment.newInstance(lead.getPhone()),
                    getString(R.string.title_lead_detail)
            );
        }
    }
}
