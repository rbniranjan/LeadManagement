package com.krishigyan.LeadManagement.ui.leads;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.krishigyan.LeadManagement.R;
import com.krishigyan.LeadManagement.data.local.entity.StudentEntity;

import java.util.ArrayList;
import java.util.List;

public class LeadStudentsAdapter extends RecyclerView.Adapter<LeadStudentsAdapter.StudentViewHolder> {

    private final List<StudentEntity> items = new ArrayList<>();

    public void submitList(@NonNull List<StudentEntity> students) {
        items.clear();
        items.addAll(students);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public StudentViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View itemView = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_student_summary, parent, false);
        return new StudentViewHolder(itemView);
    }

    @Override
    public void onBindViewHolder(@NonNull StudentViewHolder holder, int position) {
        StudentEntity student = items.get(position);
        holder.studentNameText.setText(student.getName());
        holder.studentClassText.setText(student.getClassSeeking());
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class StudentViewHolder extends RecyclerView.ViewHolder {

        private final TextView studentNameText;
        private final TextView studentClassText;

        StudentViewHolder(@NonNull View itemView) {
            super(itemView);
            studentNameText = itemView.findViewById(R.id.tv_student_name);
            studentClassText = itemView.findViewById(R.id.tv_student_class);
        }
    }
}
