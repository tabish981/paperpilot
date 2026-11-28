package com.paperpilot.ui;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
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

public class PrintersFragment extends Fragment {

    private SwipeRefreshLayout swipeRefresh;
    private TextView tvEmpty;
    private CardAdapter adapter;
    private PaperPilotApi api;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_list, container, false);
        api = PaperPilotApi.getInstance(requireContext());

        TextView tvTitle = view.findViewById(R.id.tv_list_title);
        Button btnDiscover = view.findViewById(R.id.btn_list_primary);
        swipeRefresh = view.findViewById(R.id.list_swipe_refresh);
        tvEmpty = view.findViewById(R.id.tv_empty_state);
        RecyclerView recyclerView = view.findViewById(R.id.recycler_view);

        tvTitle.setText("Printers");
        btnDiscover.setText("Discover");
        btnDiscover.setOnClickListener(v -> discoverPrinters());

        adapter = new CardAdapter();
        recyclerView.setLayoutManager(new LinearLayoutManager(requireContext()));
        recyclerView.setAdapter(adapter);

        swipeRefresh.setOnRefreshListener(this::loadPrinters);
        loadPrinters();
        return view;
    }

    private void discoverPrinters() {
        Toast.makeText(requireContext(), "Discovering printers...", Toast.LENGTH_SHORT).show();
        api.post("/printers/discover", new JSONObject(), new PaperPilotApi.ApiCallback() {
            @Override
            public void onSuccess(JSONObject response) {
                if (!isAdded())
                    return;
                Toast.makeText(requireContext(), response.optString("message", "Done"), Toast.LENGTH_SHORT).show();
                loadPrinters();
            }

            @Override
            public void onError(String message) {
                if (!isAdded())
                    return;
                Toast.makeText(requireContext(), "Discovery failed: " + message, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void loadPrinters() {
        swipeRefresh.setRefreshing(true);
        api.get("/printers", new PaperPilotApi.ApiCallback() {
            @Override
            public void onSuccess(JSONObject response) {
                if (!isAdded())
                    return;
                swipeRefresh.setRefreshing(false);
                JSONArray printers = response.optJSONArray("printers");
                List<CardAdapter.CardItem> items = new ArrayList<>();
                if (printers != null) {
                    for (int i = 0; i < printers.length(); i++) {
                        JSONObject p = printers.optJSONObject(i);
                        if (p == null)
                            continue;
                        String id = p.optString("id");
                        String name = p.optString("name", "HP Printer");
                        String ip = p.optString("ip_address", "");
                        int port = p.optInt("port", 631);
                        String status = p.optString("status", "UNKNOWN");
                        boolean online = "ONLINE".equalsIgnoreCase(status);
                        int badgeColor = ContextCompat.getColor(
                                requireContext(),
                                online ? R.color.pp_success : R.color.pp_warning);

                        items.add(new CardAdapter.CardItem(
                                name,
                                ip + ":" + port + " • " + p.optString("protocol", "IPP"),
                                status.toUpperCase(),
                                badgeColor,
                                "Test Print",
                                "Ping",
                                () -> testPrinter(id),
                                () -> pingPrinter(id)));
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
                Toast.makeText(requireContext(), "Failed to load printers: " + message, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void testPrinter(String id) {
        api.post("/printers/" + id + "/test", new JSONObject(), new PaperPilotApi.ApiCallback() {
            @Override
            public void onSuccess(JSONObject response) {
                if (!isAdded())
                    return;
                Toast.makeText(requireContext(), response.optString("message", "Test print sent"), Toast.LENGTH_SHORT)
                        .show();
            }

            @Override
            public void onError(String message) {
                if (!isAdded())
                    return;
                Toast.makeText(requireContext(), "Test failed: " + message, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void pingPrinter(String id) {
        api.get("/printers/" + id + "/status", new PaperPilotApi.ApiCallback() {
            @Override
            public void onSuccess(JSONObject response) {
                if (!isAdded())
                    return;
                boolean reachable = response.optBoolean("reachable", false);
                int latency = response.optInt("latencyMs", 0);
                Toast.makeText(
                        requireContext(),
                        reachable ? "Reachable (" + latency + "ms)" : "Unreachable",
                        Toast.LENGTH_SHORT).show();
                loadPrinters();
            }

            @Override
            public void onError(String message) {
                if (!isAdded())
                    return;
                Toast.makeText(requireContext(), "Status check failed: " + message, Toast.LENGTH_SHORT).show();
            }
        });
    }
}
