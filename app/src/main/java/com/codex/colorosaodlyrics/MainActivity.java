package com.codex.colorosaodlyrics;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;

public final class MainActivity extends Activity {
    private Switch toggle;
    private TextView status;
    private boolean applying;
    private boolean registered;

    private final BroadcastReceiver resultReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            boolean success = intent.getBooleanExtra(AodToggleProtocol.EXTRA_SUCCESS, false);
            applying = true;
            toggle.setChecked(intent.getBooleanExtra(AodToggleProtocol.EXTRA_ENABLED, false));
            toggle.setEnabled(true);
            applying = false;
            String message = intent.getStringExtra(AodToggleProtocol.EXTRA_MESSAGE);
            status.setText(success ? "" : (message == null
                    ? getString(R.string.apply_failed) : message));
        }
    };

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        int pad = (int) (24 * getResources().getDisplayMetrics().density);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER_VERTICAL);
        root.setPadding(pad, pad, pad, pad);
        toggle = new Switch(this);
        toggle.setText(R.string.all_day_aod);
        TextView summary = new TextView(this);
        summary.setText(R.string.all_day_aod_summary);
        status = new TextView(this);
        root.addView(toggle);
        root.addView(summary);
        root.addView(status);
        setContentView(root);
        toggle.setOnCheckedChangeListener((button, checked) -> {
            if (applying) return;
            toggle.setEnabled(false);
            sendCommand(checked ? AodToggleProtocol.ENABLE : AodToggleProtocol.DISABLE);
        });
    }

    @Override protected void onStart() {
        super.onStart();
        IntentFilter filter = new IntentFilter(AodToggleProtocol.ACTION_RESULT);
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(resultReceiver, filter, Context.RECEIVER_EXPORTED);
        } else {
            registerReceiver(resultReceiver, filter);
        }
        registered = true;
    }

    @Override protected void onResume() {
        super.onResume();
        toggle.setEnabled(false);
        sendCommand(AodToggleProtocol.QUERY);
    }

    @Override protected void onStop() {
        if (registered) {
            unregisterReceiver(resultReceiver);
            registered = false;
        }
        super.onStop();
    }

    private void sendCommand(String command) {
        Intent intent = new Intent(AodToggleProtocol.ACTION_COMMAND);
        intent.setPackage("com.android.systemui");
        intent.putExtra(AodToggleProtocol.EXTRA_COMMAND, command);
        sendBroadcast(intent);
        status.setText(R.string.waiting_for_systemui);
    }
}
