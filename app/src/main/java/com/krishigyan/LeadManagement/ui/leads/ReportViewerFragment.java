package com.krishigyan.LeadManagement.ui.leads;

import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.krishigyan.LeadManagement.R;
import com.krishigyan.LeadManagement.ui.common.BaseFragment;
import com.krishigyan.LeadManagement.utils.DateUtils;
import com.google.android.material.button.MaterialButton;

import java.util.Locale;

public class ReportViewerFragment extends BaseFragment {

    private static final String ARG_FILE_URI = "arg_file_uri";
    private static final String ARG_FILE_NAME = "arg_file_name";
    private static final String ARG_MIME_TYPE = "arg_mime_type";
    private static final String ARG_FILE_SIZE_BYTES = "arg_file_size_bytes";
    private static final String ARG_GENERATED_AT_MILLIS = "arg_generated_at_millis";

    @NonNull
    public static ReportViewerFragment newInstance(@NonNull Uri fileUri,
                                                   @NonNull String fileName,
                                                   @NonNull String mimeType,
                                                   long fileSizeBytes,
                                                   long generatedAtMillis) {
        ReportViewerFragment fragment = new ReportViewerFragment();
        Bundle args = new Bundle();
        args.putString(ARG_FILE_URI, fileUri.toString());
        args.putString(ARG_FILE_NAME, fileName);
        args.putString(ARG_MIME_TYPE, mimeType);
        args.putLong(ARG_FILE_SIZE_BYTES, Math.max(0L, fileSizeBytes));
        args.putLong(ARG_GENERATED_AT_MILLIS, generatedAtMillis);
        fragment.setArguments(args);
        return fragment;
    }

    @Override
    protected int getLayoutResId() {
        return R.layout.fragment_report_viewer;
    }

    @Override
    protected int getTitleResId() {
        return R.string.title_report_preview;
    }

    @Override
    protected boolean isTopLevelScreen() {
        return false;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        Bundle args = getArguments();
        if (args == null) {
            Toast.makeText(requireContext(), R.string.message_export_failed, Toast.LENGTH_SHORT).show();
            return;
        }

        String uriString = args.getString(ARG_FILE_URI, "");
        String fileName = args.getString(ARG_FILE_NAME, "");
        String mimeType = args.getString(ARG_MIME_TYPE, "application/octet-stream");
        long fileSizeBytes = args.getLong(ARG_FILE_SIZE_BYTES, 0L);
        long generatedAtMillis = args.getLong(ARG_GENERATED_AT_MILLIS, 0L);
        Uri fileUri = Uri.parse(uriString);

        TextView fileNameText = view.findViewById(R.id.tv_report_file_name);
        TextView fileSizeText = view.findViewById(R.id.tv_report_file_size);
        TextView generatedAtText = view.findViewById(R.id.tv_report_generated_time);
        MaterialButton openButton = view.findViewById(R.id.btn_primary);
        MaterialButton shareButton = view.findViewById(R.id.btn_secondary);

        fileNameText.setText(getString(R.string.report_file_name_label, fileName));
        fileSizeText.setText(getString(R.string.report_file_size_label, formatFileSize(fileSizeBytes)));
        String generatedAt = generatedAtMillis > 0L
                ? DateUtils.formatTimestamp(generatedAtMillis)
                : DateUtils.formatTimestamp(System.currentTimeMillis());
        generatedAtText.setText(getString(R.string.report_generated_time_label, generatedAt));

        openButton.setText(R.string.label_open);
        openButton.setOnClickListener(v -> openFile(fileUri, mimeType));

        shareButton.setText(R.string.label_share);
        shareButton.setOnClickListener(v -> shareFile(fileUri, fileName, mimeType));
    }

    private void openFile(@NonNull Uri fileUri, @NonNull String mimeType) {
        Intent intent = new Intent(Intent.ACTION_VIEW);
        intent.setDataAndType(fileUri, mimeType);
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        intent.setClipData(ClipData.newRawUri("report", fileUri));
        try {
            startActivity(intent);
        } catch (ActivityNotFoundException exception) {
            Toast.makeText(requireContext(), R.string.message_no_app_to_open_file, Toast.LENGTH_SHORT).show();
        }
    }

    private void shareFile(@NonNull Uri fileUri, @NonNull String fileName, @NonNull String mimeType) {
        Intent intent = new Intent(Intent.ACTION_SEND);
        intent.setType(mimeType);
        intent.putExtra(Intent.EXTRA_STREAM, fileUri);
        intent.putExtra(Intent.EXTRA_SUBJECT, fileName);
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        intent.setClipData(ClipData.newRawUri(fileName, fileUri));
        try {
            startActivity(Intent.createChooser(intent, getString(R.string.title_share_export)));
        } catch (ActivityNotFoundException exception) {
            Toast.makeText(requireContext(), R.string.message_no_app_to_open_file, Toast.LENGTH_SHORT).show();
        }
    }

    @NonNull
    private String formatFileSize(long bytes) {
        if (bytes <= 0L) {
            return "0 B";
        }
        if (bytes < 1024L) {
            return bytes + " B";
        }
        double kb = bytes / 1024.0d;
        if (kb < 1024.0d) {
            return String.format(Locale.US, "%.1f KB", kb);
        }
        double mb = kb / 1024.0d;
        return String.format(Locale.US, "%.1f MB", mb);
    }
}
