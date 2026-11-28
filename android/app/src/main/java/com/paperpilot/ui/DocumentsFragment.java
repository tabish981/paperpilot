package com.paperpilot.ui;

import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.widget.SwitchCompat;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.paperpilot.R;
import com.paperpilot.network.PaperPilotApi;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

public class DocumentsFragment extends Fragment {

    private SwipeRefreshLayout swipeRefresh;
    private TextView tvEmpty;
    private CardAdapter adapter;
    private PaperPilotApi api;

    private final ActivityResultLauncher<String[]> filePickerLauncher = registerForActivityResult(
            new ActivityResultContracts.OpenDocument(), this::handlePickedFile);

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_list, container, false);
        api = PaperPilotApi.getInstance(requireContext());

        TextView tvTitle = view.findViewById(R.id.tv_list_title);
        Button btnPrimary = view.findViewById(R.id.btn_list_primary);
        swipeRefresh = view.findViewById(R.id.list_swipe_refresh);
        tvEmpty = view.findViewById(R.id.tv_empty_state);
        RecyclerView recyclerView = view.findViewById(R.id.recycler_view);

        tvTitle.setText("Documents");
        btnPrimary.setText("Upload");
        btnPrimary.setOnClickListener(v -> filePickerLauncher.launch(new String[] { "application/pdf", "image/*" }));

        adapter = new CardAdapter();
        recyclerView.setLayoutManager(new LinearLayoutManager(requireContext()));
        recyclerView.setAdapter(adapter);

        swipeRefresh.setOnRefreshListener(this::loadDocuments);
        loadDocuments();
        return view;
    }

    private void loadDocuments() {
        swipeRefresh.setRefreshing(true);
        api.get("/documents", new PaperPilotApi.ApiCallback() {
            @Override
            public void onSuccess(JSONObject response) {
                if (!isAdded())
                    return;
                swipeRefresh.setRefreshing(false);
                JSONArray docs = response.optJSONArray("documents");
                List<CardAdapter.CardItem> items = new ArrayList<>();
                if (docs != null) {
                    int badgeColor = ContextCompat.getColor(requireContext(), R.color.pp_primary);
                    for (int i = 0; i < docs.length(); i++) {
                        JSONObject doc = docs.optJSONObject(i);
                        if (doc == null)
                            continue;
                        String id = doc.optString("id");
                        String name = doc.optString("original_name", "Document");
                        int pages = doc.optInt("page_count", 1);
                        long sizeBytes = doc.optLong("file_size", 0);
                        String type = doc.optString("mime_type", "pdf");
                        String sizeKb = String.format("%.1f KB", sizeBytes / 1024.0);

                        items.add(new CardAdapter.CardItem(
                                name,
                                pages + " page(s) • " + sizeKb,
                                type.contains("pdf") ? "PDF" : "IMG",
                                badgeColor,
                                "Print",
                                "Delete",
                                () -> showPrintDialog(id, name),
                                () -> deleteDocument(id, name)));
                    }
                }
                adapter.setItems(items);
                tvEmpty.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
            }

            @Override
            public void onError(String message) {
                if (!isAdded())
                    return;
                swipeRefresh.setRefreshing(false);
                Toast.makeText(requireContext(), "Failed to load docs: " + message, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void showPrintDialog(String docId, String docName) {
        View dialogView = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_print_options, null);
        EditText etCopies = dialogView.findViewById(R.id.et_copies);
        EditText etPageRange = dialogView.findViewById(R.id.et_page_range);
        SwitchCompat swColor = dialogView.findViewById(R.id.sw_color_mode);
        SwitchCompat swDuplex = dialogView.findViewById(R.id.sw_manual_duplex);

        new AlertDialog.Builder(requireContext())
                .setTitle("Print: " + docName)
                .setView(dialogView)
                .setPositiveButton("Add to Queue", (d, w) -> {
                    int copies = 1;
                    try {
                        copies = Math.max(1, Integer.parseInt(etCopies.getText().toString().trim()));
                    } catch (NumberFormatException ignored) {
                    }
                    String pageRange = etPageRange.getText().toString().trim();
                    if (pageRange.isEmpty())
                        pageRange = "all";

                    try {
                        JSONObject payload = new JSONObject();
                        payload.put("document_id", docId);
                        payload.put("copies", copies);
                        payload.put("page_range", pageRange);
                        payload.put("color_mode", swColor.isChecked() ? "color" : "bw");
                        payload.put("duplex_mode", swDuplex.isChecked() ? "manual_long_edge" : "simplex");

                        api.post("/queue", payload, new PaperPilotApi.ApiCallback() {
                            @Override
                            public void onSuccess(JSONObject response) {
                                if (!isAdded())
                                    return;
                                Toast.makeText(requireContext(), "Added to print queue!", Toast.LENGTH_SHORT).show();
                            }

                            @Override
                            public void onError(String message) {
                                if (!isAdded())
                                    return;
                                Toast.makeText(requireContext(), "Enqueue failed: " + message, Toast.LENGTH_LONG)
                                        .show();
                            }
                        });
                    } catch (Exception ignored) {
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void deleteDocument(String id, String name) {
        new AlertDialog.Builder(requireContext())
                .setTitle("Delete Document")
                .setMessage("Delete \"" + name + "\"?")
                .setPositiveButton("Delete", (d, w) -> api.delete("/documents/" + id, new PaperPilotApi.ApiCallback() {
                    @Override
                    public void onSuccess(JSONObject response) {
                        if (!isAdded())
                            return;
                        Toast.makeText(requireContext(), "Deleted", Toast.LENGTH_SHORT).show();
                        loadDocuments();
                    }

                    @Override
                    public void onError(String message) {
                        if (!isAdded())
                            return;
                        Toast.makeText(requireContext(), "Delete failed: " + message, Toast.LENGTH_SHORT).show();
                    }
                }))
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void handlePickedFile(Uri uri) {
        if (uri == null || !isAdded())
            return;
        String filename = getFileName(uri);
        String mimeType = requireContext().getContentResolver().getType(uri);
        Toast.makeText(requireContext(), "Uploading " + filename + "...", Toast.LENGTH_SHORT).show();

        new Thread(() -> {
            try (InputStream is = requireContext().getContentResolver().openInputStream(uri)) {
                if (is == null)
                    return;
                ByteArrayOutputStream buffer = new ByteArrayOutputStream();
                byte[] chunk = new byte[8192];
                int read;
                while ((read = is.read(chunk)) != -1) {
                    buffer.write(chunk, 0, read);
                }
                api.uploadDocument(filename, mimeType, buffer.toByteArray(), new PaperPilotApi.ApiCallback() {
                    @Override
                    public void onSuccess(JSONObject response) {
                        if (!isAdded())
                            return;
                        Toast.makeText(requireContext(), "Uploaded: " + filename, Toast.LENGTH_SHORT).show();
                        loadDocuments();
                    }

                    @Override
                    public void onError(String message) {
                        if (!isAdded())
                            return;
                        Toast.makeText(requireContext(), "Upload failed: " + message, Toast.LENGTH_LONG).show();
                    }
                });
            } catch (Exception e) {
                if (isAdded()) {
                    requireActivity().runOnUiThread(() -> Toast
                            .makeText(requireContext(), "Read error: " + e.getMessage(), Toast.LENGTH_SHORT).show());
                }
            }
        }).start();
    }

    private String getFileName(Uri uri) {
        String name = "document.pdf";
        try (Cursor cursor = requireContext().getContentResolver().query(uri, null, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                int idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (idx >= 0) {
                    name = cursor.getString(idx);
                }
            }
        } catch (Exception ignored) {
        }
        return name;
    }
}
