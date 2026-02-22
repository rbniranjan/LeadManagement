package com.krishigyan.LeadManagement.ui.leads;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.krishigyan.LeadManagement.MainActivity;
import com.krishigyan.LeadManagement.R;
import com.krishigyan.LeadManagement.data.local.entity.LeadEntity;
import com.krishigyan.LeadManagement.ui.common.BaseFragment;
import com.krishigyan.LeadManagement.utils.PerformanceLeadFilterType;
import com.krishigyan.LeadManagement.utils.ValidationUtils;
import com.krishigyan.LeadManagement.viewmodel.PerformanceLeadsViewModel;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class LeadsFilteredFragment extends BaseFragment implements LeadListAdapter.OnLeadClickListener {

    private static final String ARG_FILTER_TYPE = "arg_filter_type";
    private static final String ARG_FROM_MILLIS = "arg_from_millis";
    private static final String ARG_TO_MILLIS = "arg_to_millis";
    private static final String ARG_USER_ID = "arg_user_id";
    private static final String ARG_AREA_QUERY = "arg_area_query";

    private String filterType = "";
    private long fromMillis;
    private long toMillis;
    @Nullable
    private String userId;
    @Nullable
    private String areaQuery;

    private PerformanceLeadsViewModel leadsViewModel;
    private LeadListAdapter leadListAdapter;
    private View emptyStateLayout;
    private TextView emptyTitleText;
    private TextView emptyMessageText;
    private TextView contextText;

    private final List<LeadEntity> sourceLeads = new ArrayList<>();
    private String query = "";

    public static LeadsFilteredFragment newInstance(@NonNull String filterType,
                                                    long fromMillis,
                                                    long toMillis,
                                                    @Nullable String userId,
                                                    @Nullable String areaQuery) {
        LeadsFilteredFragment fragment = new LeadsFilteredFragment();
        Bundle args = new Bundle();
        args.putString(ARG_FILTER_TYPE, filterType);
        args.putLong(ARG_FROM_MILLIS, fromMillis);
        args.putLong(ARG_TO_MILLIS, toMillis);
        args.putString(ARG_USER_ID, userId);
        args.putString(ARG_AREA_QUERY, areaQuery);
        fragment.setArguments(args);
        return fragment;
    }

    @Override
    protected int getLayoutResId() {
        return R.layout.fragment_leads_filtered;
    }

    @Override
    protected int getTitleResId() {
        return R.string.title_leads;
    }

    @Override
    protected boolean isTopLevelScreen() {
        return false;
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (getArguments() != null) {
            filterType = getArguments().getString(ARG_FILTER_TYPE, "");
            fromMillis = getArguments().getLong(ARG_FROM_MILLIS, 0L);
            toMillis = getArguments().getLong(ARG_TO_MILLIS, 0L);
            userId = getArguments().getString(ARG_USER_ID);
            areaQuery = getArguments().getString(ARG_AREA_QUERY);
        }
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        leadsViewModel = new ViewModelProvider(this).get(PerformanceLeadsViewModel.class);

        contextText = view.findViewById(R.id.tv_filtered_context);
        setupContextText();
        setupSearch(view);
        setupList(view);
        observeLeads();
        leadsViewModel.loadLeads(filterType, fromMillis, toMillis, userId, areaQuery);
    }

    private void setupContextText() {
        contextText.setText(getFilterContextText(filterType));
    }

    private void setupSearch(@NonNull View root) {
        View searchContainer = root.findViewById(R.id.include_filtered_search);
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
                query = ValidationUtils.sanitizeSearchQuery(s == null ? "" : s.toString());
                applyFilter();
            }

            @Override
            public void afterTextChanged(Editable s) {
                // No-op.
            }
        });
    }

    private void setupList(@NonNull View root) {
        RecyclerView recyclerView = root.findViewById(R.id.recycler_filtered_leads);
        emptyStateLayout = root.findViewById(R.id.layout_empty_state);
        emptyTitleText = root.findViewById(R.id.tv_empty_title);
        emptyMessageText = root.findViewById(R.id.tv_empty_message);

        leadListAdapter = new LeadListAdapter(this);
        recyclerView.setLayoutManager(new LinearLayoutManager(requireContext()));
        recyclerView.setAdapter(leadListAdapter);
    }

    private void observeLeads() {
        leadsViewModel.getLeads().observe(getViewLifecycleOwner(), leads -> {
            sourceLeads.clear();
            if (leads != null) {
                sourceLeads.addAll(leads);
            }
            applyFilter();
        });
    }

    private void applyFilter() {
        List<LeadEntity> filtered = new ArrayList<>();
        if (TextUtils.isEmpty(query)) {
            filtered.addAll(sourceLeads);
        } else {
            String needle = query.toLowerCase(Locale.US);
            for (LeadEntity lead : sourceLeads) {
                if (matches(needle, lead)) {
                    filtered.add(lead);
                }
            }
        }

        leadListAdapter.submitList(filtered);
        updateEmptyState(filtered.isEmpty());
    }

    private boolean matches(@NonNull String needle, @NonNull LeadEntity lead) {
        return contains(lead.getParentName(), needle)
                || contains(lead.getPhone(), needle)
                || contains(lead.getArea(), needle);
    }

    private boolean contains(@Nullable String value, @NonNull String needle) {
        return value != null && value.toLowerCase(Locale.US).contains(needle);
    }

    private void updateEmptyState(boolean isEmpty) {
        emptyStateLayout.setVisibility(isEmpty ? View.VISIBLE : View.GONE);
        emptyTitleText.setText(R.string.empty_leads_title);
        emptyMessageText.setText(R.string.empty_leads_message);
    }

    @NonNull
    private String getFilterContextText(@NonNull String type) {
        if (PerformanceLeadFilterType.FOLLOWED_UP_BY.equals(type)) {
            return getString(R.string.performance_drilldown_followups);
        }
        if (PerformanceLeadFilterType.CONVERTED.equals(type)) {
            return getString(R.string.performance_drilldown_conversions);
        }
        if (PerformanceLeadFilterType.OVERDUE.equals(type)) {
            return getString(R.string.performance_drilldown_overdue);
        }
        return getString(R.string.performance_drilldown_created);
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
