package com.paperpilot.ui;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.LinkProperties;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.RouteInfo;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.paperpilot.R;
import com.paperpilot.network.PaperPilotApi;
import com.paperpilot.notifications.NotificationHelper;

import org.json.JSONArray;
import org.json.JSONObject;

public class HomeFragment extends Fragment {

    private SwipeRefreshLayout swipeRefresh;
    private TextView tvServerStatus;
    private TextView tvServerDetails;
    private TextView tvSummaryStats;
    private PaperPilotApi api;

    private int docsCount = 0;
    private int queueCount = 0;
    private int printersCount = 0;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_home, container, false);
        api = PaperPilotApi.getInstance(requireContext());

        swipeRefresh = view.findViewById(R.id.home_swipe_refresh);
        tvServerStatus = view.findViewById(R.id.tv_server_status);
        tvServerDetails = view.findViewById(R.id.tv_server_details);
        tvSummaryStats = view.findViewById(R.id.tv_summary_stats);

        Button btnDiscover = view.findViewById(R.id.btn_quick_discover);
        Button btnWifiDirect = view.findViewById(R.id.btn_quick_wifi_direct);
        Button btnTestNotif = view.findViewById(R.id.btn_quick_test_notif);

        swipeRefresh.setOnRefreshListener(this::refreshAll);

        btnDiscover.setOnClickListener(v -> {
            Toast.makeText(requireContext(), "Scanning for printers...", Toast.LENGTH_SHORT).show();
            api.post("/printers/discover", new JSONObject(), new PaperPilotApi.ApiCallback() {
                @Override
                public void onSuccess(JSONObject response) {
                    if (!isAdded())
                        return;
                    JSONArray found = response.optJSONArray("discovered");
                    int count = found != null ? found.length() : 0;
                    Toast.makeText(requireContext(), "Discovery complete: " + count + " printer(s)", Toast.LENGTH_SHORT)
                            .show();
                    refreshAll();
                }

                @Override
                public void onError(String message) {
                    if (!isAdded())
                        return;
                    Toast.makeText(requireContext(), "Discover failed: " + message, Toast.LENGTH_LONG).show();
                }
            });
        });

        btnWifiDirect.setOnClickListener(v -> showWifiStatusDialog());

        btnTestNotif.setOnClickListener(v -> {
            NotificationHelper.showAlert(
                    requireContext(),
                    "PaperPilot Ready",
                    "Native Android notifications are active!");
            Toast.makeText(requireContext(), "Test notification sent", Toast.LENGTH_SHORT).show();
        });

        refreshAll();
        return view;
    }

    private void refreshAll() {
        swipeRefresh.setRefreshing(true);
        tvServerDetails.setText(api.getServerUrl());

        api.get("/server/health", new PaperPilotApi.ApiCallback() {
            @Override
            public void onSuccess(JSONObject response) {
                if (!isAdded())
                    return;
                swipeRefresh.setRefreshing(false);
                tvServerStatus.setText("Online");
                tvServerStatus.setTextColor(ContextCompat.getColor(requireContext(), R.color.pp_success));
                String status = response.optString("status", "ok");
                long uptime = response.optLong("uptimeSeconds", 0);
                tvServerDetails.setText(api.getServerUrl() + " • Status: " + status + " • Uptime: " + uptime + "s");
            }

            @Override
            public void onError(String message) {
                if (!isAdded())
                    return;
                swipeRefresh.setRefreshing(false);
                tvServerStatus.setText("Offline / Unreachable");
                tvServerStatus.setTextColor(ContextCompat.getColor(requireContext(), R.color.pp_error));
                tvServerDetails.setText(api.getServerUrl() + "\n" + message);
            }
        });

        api.get("/documents", new PaperPilotApi.ApiCallback() {
            @Override
            public void onSuccess(JSONObject response) {
                if (!isAdded())
                    return;
                docsCount = response.optInt("count", 0);
                updateStatsText();
            }

            @Override
            public void onError(String message) {
            }
        });

        api.get("/queue", new PaperPilotApi.ApiCallback() {
            @Override
            public void onSuccess(JSONObject response) {
                if (!isAdded())
                    return;
                queueCount = response.optInt("count", 0);
                updateStatsText();
            }

            @Override
            public void onError(String message) {
            }
        });

        api.get("/printers", new PaperPilotApi.ApiCallback() {
            @Override
            public void onSuccess(JSONObject response) {
                if (!isAdded())
                    return;
                printersCount = response.optInt("count", 0);
                updateStatsText();
            }

            @Override
            public void onError(String message) {
            }
        });
    }

    private void updateStatsText() {
        tvSummaryStats
                .setText("Documents: " + docsCount + "  |  Queue: " + queueCount + "  |  Printers: " + printersCount);
    }

    private void showWifiStatusDialog() {
        ConnectivityManager cm = (ConnectivityManager) requireContext().getSystemService(Context.CONNECTIVITY_SERVICE);
        StringBuilder sb = new StringBuilder();
        if (cm != null) {
            Network active = cm.getActiveNetwork();
            if (active != null) {
                NetworkCapabilities caps = cm.getNetworkCapabilities(active);
                boolean isWifi = caps != null && caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI);
                sb.append("Active Wi-Fi: ").append(isWifi ? "Connected" : "Not Wi-Fi").append("\n");
                LinkProperties lp = cm.getLinkProperties(active);
                if (lp != null) {
                    sb.append("Interface: ").append(lp.getInterfaceName()).append("\n");
                    for (RouteInfo route : lp.getRoutes()) {
                        if (route.isDefaultRoute() && route.getGateway() != null) {
                            sb.append("Gateway: ").append(route.getGateway().getHostAddress()).append("\n");
                        }
                    }
                }
            } else {
                sb.append("No active network detected.");
            }
        }
        new AlertDialog.Builder(requireContext())
                .setTitle("Wi-Fi Direct / Network Status")
                .setMessage(sb.toString().trim())
                .setPositiveButton("OK", null)
                .show();
    }
}
