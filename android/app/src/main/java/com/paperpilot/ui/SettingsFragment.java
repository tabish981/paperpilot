package com.paperpilot.ui;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.SwitchCompat;
import androidx.fragment.app.Fragment;

import com.paperpilot.R;
import com.paperpilot.network.PaperPilotApi;

import org.json.JSONObject;

public class SettingsFragment extends Fragment {

    private EditText etServerUrl;
    private SwitchCompat swAutoPrint;
    private SwitchCompat swSmartImagePdf;
    private EditText etBatteryCutoff;
    private PaperPilotApi api;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_settings, container, false);
        api = PaperPilotApi.getInstance(requireContext());

        etServerUrl = view.findViewById(R.id.et_server_url);
        swAutoPrint = view.findViewById(R.id.sw_auto_print);
        swSmartImagePdf = view.findViewById(R.id.sw_smart_image_pdf);
        etBatteryCutoff = view.findViewById(R.id.et_battery_cutoff);

        Button btnSaveUrl = view.findViewById(R.id.btn_save_server_url);
        Button btnSaveAuto = view.findViewById(R.id.btn_save_automation);
        Button btnBackup = view.findViewById(R.id.btn_create_backup);

        etServerUrl.setText(api.getServerUrl());

        btnSaveUrl.setOnClickListener(v -> {
            api.setServerUrl(etServerUrl.getText().toString());
            etServerUrl.setText(api.getServerUrl());
            api.get("/server/health", new PaperPilotApi.ApiCallback() {
                @Override
                public void onSuccess(JSONObject response) {
                    if (!isAdded()) return;
                    Toast.makeText(requireContext(), "Connected to PaperPilot server!", Toast.LENGTH_SHORT).show();
                    loadAutomationSettings();
                }

                @Override
                public void onError(String message) {
                    if (!isAdded()) return;
                    Toast.makeText(requireContext(), "Saved URL, but server unreachable: " + message, Toast.LENGTH_LONG).show();
                }
            });
        });

        btnSaveAuto.setOnClickListener(v -> saveAutomationSettings());

        btnBackup.setOnClickListener(v -> api.post("/server/backup", new JSONObject(), new PaperPilotApi.ApiCallback() {
            @Override
            public void onSuccess(JSONObject response) {
                if (!isAdded()) return;
                Toast.makeText(requireContext(), response.optString("message", "Backup created"), Toast.LENGTH_SHORT).show();
            }

            @Override
            public void onError(String message) {
                if (!isAdded()) return;
                Toast.makeText(requireContext(), "Backup failed: " + message, Toast.LENGTH_SHORT).show();
            }
        }));

        loadAutomationSettings();
        return view;
    }

    private void loadAutomationSettings() {
        api.get("/settings/automation", new PaperPilotApi.ApiCallback() {
            @Override
            public void onSuccess(JSONObject response) {
                if (!isAdded()) return;
                swAutoPrint.setChecked(response.optBoolean("auto_print_when_reachable", false));
                swSmartImagePdf.setChecked(response.optBoolean("smart_image_to_pdf", true));
                etBatteryCutoff.setText(String.valueOf(response.optInt("battery_cutoff_percent", 15)));
            }

            @Override
            public void onError(String message) {}
        });
    }

    private void saveAutomationSettings() {
        try {
            int battery = 15;
            try {
                battery = Integer.parseInt(etBatteryCutoff.getText().toString().trim());
            } catch (NumberFormatException ignored) {}

            JSONObject body = new JSONObject();
            body.put("auto_print_when_reachable", swAutoPrint.isChecked());
            body.put("smart_image_to_pdf", swSmartImagePdf.isChecked());
            body.put("battery_cutoff_percent", battery);

            api.put("/settings/automation", body, new PaperPilotApi.ApiCallback() {
                @Override
                public void onSuccess(JSONObject response) {
                    if (!isAdded()) return;
                    Toast.makeText(requireContext(), "Automation settings saved", Toast.LENGTH_SHORT).show();
                }

                @Override
                public void onError(String message) {
                    if (!isAdded()) return;
                    Toast.makeText(requireContext(), "Save failed: " + message, Toast.LENGTH_SHORT).show();
                }
            });
        } catch (Exception ignored) {}
    }
}

