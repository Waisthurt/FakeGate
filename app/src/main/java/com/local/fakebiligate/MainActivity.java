package com.local.fakebiligate;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.text.TextUtils;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.core.content.pm.ShortcutInfoCompat;
import androidx.core.content.pm.ShortcutManagerCompat;
import androidx.core.graphics.Insets;
import androidx.core.graphics.drawable.IconCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import java.util.UUID;

public class MainActivity extends Activity {

    private static final int REQUEST_DISGUISE_APP = 1001;
    private static final int REQUEST_PRIMARY_APP = 1002;

    private SelectedApp disguiseApp;
    private SelectedApp primaryApp;

    private TextView disguiseSummary;
    private TextView primarySummary;
    private EditText windowInput;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        disguiseSummary = findViewById(R.id.disguise_summary);
        primarySummary = findViewById(R.id.primary_summary);
        windowInput = findViewById(R.id.window_input);
        LinearLayout contentContainer = findViewById(R.id.content_container);

        Button disguiseButton = findViewById(R.id.pick_disguise_button);
        Button primaryButton = findViewById(R.id.pick_primary_button);
        Button createButton = findViewById(R.id.create_shortcut_button);

        disguiseButton.setOnClickListener(v -> openPicker(REQUEST_DISGUISE_APP));
        primaryButton.setOnClickListener(v -> openPicker(REQUEST_PRIMARY_APP));
        createButton.setOnClickListener(v -> createPinnedShortcut());

        if (savedInstanceState != null) {
            disguiseApp = restoreSelectedApp(savedInstanceState, "disguise");
            primaryApp = restoreSelectedApp(savedInstanceState, "primary");
            windowInput.setText(String.valueOf(savedInstanceState.getLong("window_ms", 5000L)));
        } else {
            windowInput.setText("5000");
        }

        applyWindowInsets(contentContainer);
        refreshSelectedAppViews();
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        saveSelectedApp(outState, "disguise", disguiseApp);
        saveSelectedApp(outState, "primary", primaryApp);
        outState.putLong("window_ms", parseWindowMs());
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null) {
            return;
        }

        SelectedApp selectedApp = new SelectedApp(
                data.getStringExtra(AppPickerActivity.EXTRA_PICKED_LABEL),
                data.getStringExtra(AppPickerActivity.EXTRA_PICKED_PACKAGE),
                data.getStringExtra(AppPickerActivity.EXTRA_PICKED_ACTIVITY)
        );

        if (requestCode == REQUEST_DISGUISE_APP) {
            disguiseApp = selectedApp;
        } else if (requestCode == REQUEST_PRIMARY_APP) {
            primaryApp = selectedApp;
        }

        refreshSelectedAppViews();
    }

    private void openPicker(int requestCode) {
        startActivityForResult(new Intent(this, AppPickerActivity.class), requestCode);
    }

    private void applyWindowInsets(LinearLayout contentContainer) {
        final int baseLeft = contentContainer.getPaddingLeft();
        final int baseTop = contentContainer.getPaddingTop();
        final int baseRight = contentContainer.getPaddingRight();
        final int baseBottom = contentContainer.getPaddingBottom();

        ViewCompat.setOnApplyWindowInsetsListener(contentContainer, (view, windowInsets) -> {
            Insets systemBars = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars());
            view.setPadding(
                    baseLeft,
                    baseTop + systemBars.top,
                    baseRight,
                    baseBottom + systemBars.bottom
            );
            return windowInsets;
        });

        ViewCompat.requestApplyInsets(contentContainer);
    }

    private void refreshSelectedAppViews() {
        disguiseSummary.setText(formatSummary(disguiseApp, "未选择用作伪装和二次点击目标的 App"));
        primarySummary.setText(formatSummary(primaryApp, "未选择首次点击打开的 App"));
    }

    private String formatSummary(SelectedApp app, String emptyText) {
        if (app == null) {
            return emptyText;
        }
        return app.label + "\n" + app.packageName;
    }

    private void createPinnedShortcut() {
        if (disguiseApp == null || primaryApp == null) {
            Toast.makeText(this, "请先选完两个 App", Toast.LENGTH_SHORT).show();
            return;
        }

        long windowMs = parseWindowMs();
        if (windowMs <= 0L) {
            Toast.makeText(this, "时间窗口必须大于 0", Toast.LENGTH_SHORT).show();
            return;
        }

        String shortcutId = "gate_" + UUID.randomUUID();

        Intent shortcutIntent = new Intent(this, ShortcutDispatchActivity.class);
        shortcutIntent.setAction(Intent.ACTION_VIEW);
        shortcutIntent.putExtra(ShortcutDispatchActivity.EXTRA_SHORTCUT_ID, shortcutId);
        shortcutIntent.putExtra(ShortcutDispatchActivity.EXTRA_WINDOW_MS, windowMs);
        shortcutIntent.putExtra(ShortcutDispatchActivity.EXTRA_PRIMARY_PACKAGE, primaryApp.packageName);
        shortcutIntent.putExtra(ShortcutDispatchActivity.EXTRA_PRIMARY_ACTIVITY, primaryApp.activityName);
        shortcutIntent.putExtra(ShortcutDispatchActivity.EXTRA_PRIMARY_LABEL, primaryApp.label);
        shortcutIntent.putExtra(ShortcutDispatchActivity.EXTRA_SECONDARY_PACKAGE, disguiseApp.packageName);
        shortcutIntent.putExtra(ShortcutDispatchActivity.EXTRA_SECONDARY_ACTIVITY, disguiseApp.activityName);
        shortcutIntent.putExtra(ShortcutDispatchActivity.EXTRA_SECONDARY_LABEL, disguiseApp.label);

        ShortcutInfoCompat.Builder builder = new ShortcutInfoCompat.Builder(this, shortcutId)
                .setShortLabel(disguiseApp.label)
                .setIntent(shortcutIntent);

        IconCompat shortcutIcon = loadShortcutIcon(disguiseApp);
        if (shortcutIcon != null) {
            builder.setIcon(shortcutIcon);
        }

        boolean requested = ShortcutManagerCompat.requestPinShortcut(this, builder.build(), null);
        if (requested) {
            Toast.makeText(this, "已请求创建桌面快捷方式", Toast.LENGTH_SHORT).show();
        } else {
            Toast.makeText(this, "当前桌面不支持固定快捷方式", Toast.LENGTH_SHORT).show();
        }
    }

    private long parseWindowMs() {
        String value = windowInput.getText() == null ? "" : windowInput.getText().toString().trim();
        if (TextUtils.isEmpty(value)) {
            return 5000L;
        }

        try {
            return Long.parseLong(value);
        } catch (NumberFormatException e) {
            return -1L;
        }
    }

    private IconCompat loadShortcutIcon(SelectedApp app) {
        try {
            ActivityInfo activityInfo = getPackageManager().getActivityInfo(
                    app.getComponentName(),
                    PackageManager.GET_META_DATA
            );
            Drawable icon = activityInfo.loadIcon(getPackageManager());
            Bitmap bitmap = drawableToBitmap(icon);
            return IconCompat.createWithBitmap(bitmap);
        } catch (PackageManager.NameNotFoundException e) {
            return null;
        }
    }

    private Bitmap drawableToBitmap(Drawable drawable) {
        if (drawable instanceof BitmapDrawable) {
            Bitmap bitmap = ((BitmapDrawable) drawable).getBitmap();
            if (bitmap != null) {
                return bitmap;
            }
        }

        int width = Math.max(drawable.getIntrinsicWidth(), 1);
        int height = Math.max(drawable.getIntrinsicHeight(), 1);

        Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        drawable.setBounds(0, 0, canvas.getWidth(), canvas.getHeight());
        drawable.draw(canvas);
        return bitmap;
    }

    private void saveSelectedApp(Bundle outState, String prefix, SelectedApp app) {
        if (app == null) {
            return;
        }
        outState.putString(prefix + "_label", app.label);
        outState.putString(prefix + "_package", app.packageName);
        outState.putString(prefix + "_activity", app.activityName);
    }

    private SelectedApp restoreSelectedApp(Bundle savedState, String prefix) {
        String packageName = savedState.getString(prefix + "_package");
        String activityName = savedState.getString(prefix + "_activity");
        String label = savedState.getString(prefix + "_label");
        if (TextUtils.isEmpty(packageName) || TextUtils.isEmpty(activityName) || TextUtils.isEmpty(label)) {
            return null;
        }
        return new SelectedApp(label, packageName, activityName);
    }

    private static final class SelectedApp {
        final String label;
        final String packageName;
        final String activityName;

        SelectedApp(String label, String packageName, String activityName) {
            this.label = label == null || label.isEmpty() ? packageName : label;
            this.packageName = packageName;
            this.activityName = activityName;
        }

        ComponentName getComponentName() {
            return new ComponentName(packageName, activityName);
        }
    }
}
