package com.local.fakebiligate;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.widget.Toast;

public class ShortcutDispatchActivity extends Activity {

    public static final String EXTRA_SHORTCUT_ID = "shortcut_id";
    public static final String EXTRA_WINDOW_MS = "window_ms";
    public static final String EXTRA_PRIMARY_PACKAGE = "primary_package";
    public static final String EXTRA_PRIMARY_ACTIVITY = "primary_activity";
    public static final String EXTRA_PRIMARY_LABEL = "primary_label";
    public static final String EXTRA_SECONDARY_PACKAGE = "secondary_package";
    public static final String EXTRA_SECONDARY_ACTIVITY = "secondary_activity";
    public static final String EXTRA_SECONDARY_LABEL = "secondary_label";

    private static final String PREFS_NAME = "shortcut_click_state";
    private static final String KEY_LAST_PREFIX = "last_click_";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        Intent sourceIntent = getIntent();
        String shortcutId = sourceIntent.getStringExtra(EXTRA_SHORTCUT_ID);
        long windowMs = sourceIntent.getLongExtra(EXTRA_WINDOW_MS, 5000L);

        AppTarget primary = new AppTarget(
                sourceIntent.getStringExtra(EXTRA_PRIMARY_PACKAGE),
                sourceIntent.getStringExtra(EXTRA_PRIMARY_ACTIVITY),
                sourceIntent.getStringExtra(EXTRA_PRIMARY_LABEL)
        );
        AppTarget secondary = new AppTarget(
                sourceIntent.getStringExtra(EXTRA_SECONDARY_PACKAGE),
                sourceIntent.getStringExtra(EXTRA_SECONDARY_ACTIVITY),
                sourceIntent.getStringExtra(EXTRA_SECONDARY_LABEL)
        );

        if (shortcutId == null || primary.packageName == null || secondary.packageName == null) {
            Toast.makeText(this, "快捷方式配置无效", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        String clickKey = KEY_LAST_PREFIX + shortcutId;
        long now = System.currentTimeMillis();
        long lastClickAt = prefs.getLong(clickKey, 0L);
        boolean withinWindow = lastClickAt > 0L && now - lastClickAt <= windowMs;

        if (withinWindow) {
            prefs.edit().remove(clickKey).apply();
            openTarget(secondary);
        } else {
            prefs.edit().putLong(clickKey, now).apply();
            openTarget(primary);
        }

        finish();
    }

    private void openTarget(AppTarget target) {
        Intent intent = getPackageManager().getLaunchIntentForPackage(target.packageName);

        if (intent == null && target.activityName != null && !target.activityName.isEmpty()) {
            intent = new Intent(Intent.ACTION_MAIN);
            intent.addCategory(Intent.CATEGORY_LAUNCHER);
            intent.setComponent(new ComponentName(target.packageName, target.activityName));
        }

        if (intent == null) {
            Toast.makeText(this, "找不到目标 App：" + target.displayName, Toast.LENGTH_SHORT).show();
            return;
        }

        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);

        try {
            startActivity(intent);
        } catch (ActivityNotFoundException | SecurityException e) {
            Toast.makeText(this, "无法打开：" + target.displayName, Toast.LENGTH_SHORT).show();
        }
    }

    private static final class AppTarget {
        final String packageName;
        final String activityName;
        final String displayName;

        AppTarget(String packageName, String activityName, String displayName) {
            this.packageName = packageName;
            this.activityName = activityName;
            this.displayName = displayName == null || displayName.isEmpty() ? packageName : displayName;
        }
    }
}
