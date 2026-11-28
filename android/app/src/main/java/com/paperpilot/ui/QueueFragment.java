package com.paperpilot.ui;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.paperpilot.R;
import com.paperpilot.network.PaperPilotApi;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

public class QueueFragment extends Fragment {

    private SwipeRefreshLayout swipeRefresh;
    private TextView tvEmpty;
    private Button btnPauseResumeAll;
    private CardAdapter adapter;
    private PaperPilotApi api;
    private boolean isQueuePaused = false;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_list, container, false);
        api = PaperPilotApi.getInstance(requireContext());

        TextView tvTitle = view.findViewById(R.id.tv_list_title);
        Button btnRefresh = view.findViewById(R.id.btn_list_primary);
        LinearLayout secondaryBar = view.findViewById(R.id.layout_secondary_actions);
        btnPauseResumeAll = view.findViewById(R.id.btn_list_secondary_1);
        Button btnClearDone = view.findViewById(R.id.btn_list_secondary_2);
        swipeRefresh = view.findViewById(R.id.list_swipe_refresh);
        tvEmpty = view.findViewById(R.id.tv_empty_state);
        RecyclerView recyclerView = view.findViewById(R.id.recycler_view);

        tvTitle.setText("Print Queue");
        btnRefresh.setText("Refresh");
        btnRefresh.setOnClickListener(v -> loadQueue());

        secondaryBar.setVisibility(View.VISIBLE);
        btnPauseResumeAll.setOnClickListener(v -> {
            String endpoint = isQueuePaused ? "/queue/resume-all" : "/queue/pause-all";
            api.post(endpoint, new JSONObject(), new PaperPilotApi.ApiCallback() {
                @Override
                public void onSuccess(JSONObject response) {
                    if (!isAdded()) return;
                    loadQueue();
                }

                @Override
                public void onError(String message) {
                    if (!isAdded()) return;
                    Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
                }
            });
        });

        btnClearDone.setOnClickListener(v -> api.post("/queue/clear-completed", new JSONObject(), new PaperPilotApi.ApiCallback() {
            @Override
            public void onSuccess(JSONObject response) {
                if (!isAdded()) return;
                Toast.makeText(requireContext(), "Cleared completed jobs", Toast.LENGTH_SHORT).show();
                loadQueue();
            }

            @Override
            public void onError(String message) {
                if (!isAdded()) return;
                Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
            }
        }));

        adapter = new CardAdapter();
        recyclerView.setLayoutManager(new LinearLayoutManager(requireContext()));
        recyclerView.setAdapter(adapter);

        swipeRefresh.setOnRefreshListener(this::loadQueue);
        loadQueue();
        return view;
    }

    private void loadQueue() {
        swipeRefresh.setRefreshing(true);
        api.get("/queue", new PaperPilotApi.ApiCallback() {
            @Override
            public void onSuccess(JSONObject response) {
                if (!isAdded()) return;
                swipeRefresh.setRefreshing(false);
                isQueuePaused = response.optBoolean("isQueuePaused", false);
                btnPauseResumeAll.setText(isQueuePaused ? "Resume All" : "Pause All");

                JSONArray queue = response.optJSONArray("queue");
                List<CardAdapter.CardItem> items = new ArrayList<>();
                if (queue != null) {
                    for (int i = 0; i < queue.length(); i++) {
                        JSONObject job = queue.optJSONObject(i);
                        if (job == null) continue;
                        String id = job.optString("id");
                        String docName = job.optString("document_name", "Print Job");
                        String status = job.optString("status", "QUEUED");
                        int copies = job.optInt("copies", 1);
                        String color = job.optString("color_mode", "bw");
                        String duplex = job.optString("duplex_mode", "simplex");

                        int badgeColor = ContextCompat.getColor(requireContext(), R.color.pp_primary);
                        if ("COMPLETED".equals(status)) {
                            badgeColor = ContextCompat.getColor(requireContext(), R.color.pp_success);
                        } else if ("FAILED".equals(status) || "CANCELLED".equals(status)) {
                            badgeColor = ContextCompat.getColor(requireContext(), R.color.pp_error);
                        } else if ("AWAITING_DUPLEX".equals(status) || "PAUSED".equals(status)) {
                            badgeColor = ContextCompat.getColor(requireContext(), R.color.pp_warning);
                        }

                        String primaryLabel = null;
                        Runnable primaryAction = null;
                        String secondaryLabel = "Cancel";
                        Runnable secondaryAction = () -> postAction("/queue/" + id + "/cancel");

                        if ("AWAITING_DUPLEX".equals(status)) {
                            primaryLabel = "Confirm Duplex";
                            primaryAction = () -> postAction("/queue/" + id + "/confirm-duplex");
                        } else if ("PAUSED".equals(status)) {
                            primaryLabel = "Resume";
                            primaryAction = () -> postAction("/queue/" + id + "/resume");
                        } else if ("FAILED".equals(status)) {
                            primaryLabel = "Retry";
                            primaryAction = () -> postAction("/queue/" + id + "/retry");
                            secondaryLabel = null;
                            secondaryAction = null;
                        } else if ("PRINTING".equals(status) || "QUEUED".equals(status)) {
                            primaryLabel = "Pause";
                            primaryAction = () -> postAction("/queue/" + id + "/pause");
                        } else {
                            secondaryLabel = null;
                            secondaryAction = null;
                        }

                        items.add(new CardAdapter.CardItem(
                                docName,
                                "Copies: " + copies + " • " + color.toUpperCase() + " • " + duplex,
                                status,
                                badgeColor,
                                primaryLabel,
                                secondaryLabel,
                                primaryAction,
                                secondaryAction
                        ));
                    }
                }
                adapter.setItems(items);
                tvEmpty.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
            }

            @Override
            public void onError(String message) {
                if (!isAdded()) return;
                swipeRefresh.setRefreshing(false);
                Toast.makeText(requireContext(), "Failed to load queue: " + message, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void postAction(String path) {
        api.post(path, new JSONObject(), new PaperPilotApi.ApiCallback() {
            @Override
            public void onSuccess(JSONObject response) {
                if (!isAdded()) return;
                loadQueue();
            }

            @Override
            public void onError(String message) {
                if (!isAdded()) return;
                Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
            }
        });
    }
}

