package com.krishigyan.LeadManagement.ui.leads;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.krishigyan.LeadManagement.R;
import com.krishigyan.LeadManagement.data.local.entity.LeadEntity;
import com.krishigyan.LeadManagement.data.local.entity.StudentEntity;
import com.krishigyan.LeadManagement.data.repository.LeadRepository;
import com.krishigyan.LeadManagement.viewmodel.LeadsViewModel;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Locale;

public class LeadListPageFragment extends Fragment {

    private static final String ARG_TAB_TYPE = "arg_tab_type";

    public static final int TAB_ALL = 0;
    public static final int TAB_OVERDUE = 1;
    public static final int TAB_DUE_TODAY = 2;

    private int tabType;
    private LeadsViewModel leadsViewModel;
    private LeadRepository leadRepository;
    private LeadListAdapter leadListAdapter;
    private View emptyStateLayout;
    private TextView emptyTitle;
    private TextView emptyMessage;

    private final List<LeadEntity> sourceLeads = new ArrayList<>();
    private final List<LeadEntity> filteredLeads = new ArrayList<>();
    private final Map<String, StudentEntity> primaryStudentByLeadPhone = new HashMap<>();
    private final Map<String, List<StudentEntity>> studentsByLeadPhone = new HashMap<>();
    private String query = "";
    private String classFilter = LeadsViewModel.CLASS_FILTER_ALL;
    private String statusFilter = LeadsViewModel.STATUS_FILTER_ALL;
    private int studentLookupVersion = 0;

    public static LeadListPageFragment newInstance(int tabType) {
        LeadListPageFragment fragment = new LeadListPageFragment();
        Bundle args = new Bundle();
        args.putInt(ARG_TAB_TYPE, tabType);
        fragment.setArguments(args);
        return fragment;
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        tabType = getArguments() != null ? getArguments().getInt(ARG_TAB_TYPE, TAB_ALL) : TAB_ALL;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_lead_list_page, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        RecyclerView recyclerView = view.findViewById(R.id.recycler_leads);
        emptyStateLayout = view.findViewById(R.id.layout_empty_state);
        emptyTitle = view.findViewById(R.id.tv_empty_title);
        emptyMessage = view.findViewById(R.id.tv_empty_message);

        leadListAdapter = new LeadListAdapter(lead -> {
            if (getParentFragment() instanceof LeadListAdapter.OnLeadClickListener) {
                ((LeadListAdapter.OnLeadClickListener) getParentFragment()).onLeadClick(lead);
            }
        });

        recyclerView.setLayoutManager(new LinearLayoutManager(requireContext()));
        recyclerView.setAdapter(leadListAdapter);

        leadsViewModel = new ViewModelProvider(requireParentFragment()).get(LeadsViewModel.class);
        leadRepository = new LeadRepository(requireActivity().getApplication());
        observeSource();
        leadsViewModel.getSearchQuery().observe(getViewLifecycleOwner(), search -> {
            query = search == null ? "" : search;
            applyFilter();
        });
        leadsViewModel.getClassFilter().observe(getViewLifecycleOwner(), selectedClass -> {
            classFilter = selectedClass == null ? LeadsViewModel.CLASS_FILTER_ALL : selectedClass;
            applyFilter();
        });
        leadsViewModel.getStatusFilter().observe(getViewLifecycleOwner(), selectedStatus -> {
            statusFilter = selectedStatus == null ? LeadsViewModel.STATUS_FILTER_ALL : selectedStatus;
            applyFilter();
        });
    }

    private void observeSource() {
        LiveData<List<LeadEntity>> source;

        if (tabType == TAB_OVERDUE) {
            source = leadsViewModel.getOverdueLeads();
        } else if (tabType == TAB_DUE_TODAY) {
            source = leadsViewModel.getDueTodayLeads();
        } else {
            source = leadsViewModel.getAllLeads();
        }

        source.observe(getViewLifecycleOwner(), leads -> {
            sourceLeads.clear();
            if (leads != null) {
                sourceLeads.addAll(leads);
            }
            lookupStudents(sourceLeads);
            applyFilter();
        });
    }

    private void applyFilter() {
        List<LeadEntity> filtered = new ArrayList<>();
        String normalizedQuery = query == null ? "" : query.trim().toLowerCase(Locale.US);
        String normalizedClassFilter = normalizeFilterValue(classFilter);
        String normalizedStatusFilter = normalizeFilterValue(statusFilter);
        boolean hasQuery = !normalizedQuery.isEmpty();

        for (LeadEntity lead : sourceLeads) {
            StudentEntity primaryStudent = primaryStudentByLeadPhone.get(lead.getPhone());
            if (!matchesStatusFilter(lead, normalizedStatusFilter)) {
                continue;
            }
            if (!matchesClassFilter(lead, normalizedClassFilter)) {
                continue;
            }
            if (hasQuery && !matchesSearch(normalizedQuery, lead, primaryStudent)) {
                continue;
            }
            filtered.add(lead);
        }

        filteredLeads.clear();
        filteredLeads.addAll(filtered);
        leadListAdapter.submitList(filtered);
        leadListAdapter.updatePrimaryStudents(primaryStudentByLeadPhone);
        updateEmptyState(filtered.isEmpty());
    }

    private void lookupStudents(@NonNull List<LeadEntity> leads) {
        studentLookupVersion++;
        final int lookupVersion = studentLookupVersion;

        List<String> leadPhones = new ArrayList<>();
        for (LeadEntity lead : leads) {
            if (lead == null || lead.getPhone() == null || lead.getPhone().trim().isEmpty()) {
                continue;
            }
            leadPhones.add(lead.getPhone());
        }

        if (leadPhones.isEmpty()) {
            primaryStudentByLeadPhone.clear();
            studentsByLeadPhone.clear();
            applyFilter();
            return;
        }

        leadRepository.getStudentsByLeadPhones(leadPhones, studentsMap -> {
            if (!isAdded() || lookupVersion != studentLookupVersion) {
                return;
            }
            studentsByLeadPhone.clear();
            studentsByLeadPhone.putAll(studentsMap);

            primaryStudentByLeadPhone.clear();
            for (Map.Entry<String, List<StudentEntity>> entry : studentsByLeadPhone.entrySet()) {
                List<StudentEntity> students = entry.getValue();
                if (students == null || students.isEmpty()) {
                    continue;
                }
                primaryStudentByLeadPhone.put(entry.getKey(), students.get(0));
            }
            applyFilter();
        });
    }

    private void updateEmptyState(boolean isEmpty) {
        if (emptyStateLayout == null) {
            return;
        }

        emptyStateLayout.setVisibility(isEmpty ? View.VISIBLE : View.GONE);
        if (emptyTitle != null) {
            emptyTitle.setText(R.string.empty_leads_title);
        }
        if (emptyMessage != null) {
            emptyMessage.setText(R.string.empty_leads_message);
        }
    }

    private boolean matchesSearch(@NonNull String needle,
                                  @NonNull LeadEntity lead,
                                  @Nullable StudentEntity primaryStudent) {
        return contains(lead.getParentName(), needle)
                || contains(lead.getPhone(), needle)
                || (primaryStudent != null && contains(primaryStudent.getName(), needle));
    }

    private boolean matchesClassFilter(@NonNull LeadEntity lead,
                                       @NonNull String normalizedClassFilter) {
        if (isAllFilter(normalizedClassFilter)) {
            return true;
        }
        List<StudentEntity> students = studentsByLeadPhone.get(lead.getPhone());
        if (students == null || students.isEmpty()) {
            return false;
        }
        for (StudentEntity student : students) {
            if (student == null) {
                continue;
            }
            String classSeeking = student.getClassSeeking();
            if (classSeeking == null) {
                continue;
            }
            if (classSeeking.trim().toLowerCase(Locale.US).equals(normalizedClassFilter)) {
                return true;
            }
        }
        return false;
    }

    private boolean matchesStatusFilter(@NonNull LeadEntity lead,
                                        @NonNull String normalizedStatusFilter) {
        if (isAllFilter(normalizedStatusFilter)) {
            return true;
        }
        String status = lead.getStatus() == null ? "" : lead.getStatus().trim().toLowerCase(Locale.US);
        return status.equals(normalizedStatusFilter);
    }

    @NonNull
    private String normalizeFilterValue(@Nullable String value) {
        if (value == null) {
            return "all";
        }
        return value.trim().toLowerCase(Locale.US);
    }

    private boolean isAllFilter(@NonNull String normalizedFilter) {
        return "all".equals(normalizedFilter);
    }

    private boolean contains(@Nullable String value, @NonNull String needle) {
        return value != null && value.toLowerCase(Locale.US).contains(needle);
    }

    public int getTabType() {
        return tabType;
    }

    @NonNull
    public List<LeadEntity> getFilteredLeadsSnapshot() {
        return new ArrayList<>(filteredLeads);
    }
}
