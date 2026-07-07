package com.local.fakebiligate;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public class AppPickerActivity extends Activity {

    public static final String EXTRA_PICKED_PACKAGE = "picked_package";
    public static final String EXTRA_PICKED_ACTIVITY = "picked_activity";
    public static final String EXTRA_PICKED_LABEL = "picked_label";

    private final List<AppEntry> allApps = new ArrayList<>();
    private final List<AppEntry> filteredApps = new ArrayList<>();

    private AppListAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_app_picker);

        LinearLayout contentContainer = findViewById(R.id.content_container);
        ListView listView = findViewById(R.id.app_list);
        EditText searchInput = findViewById(R.id.search_input);

        applyWindowInsets(contentContainer);

        adapter = new AppListAdapter();
        listView.setAdapter(adapter);
        listView.setOnItemClickListener(this::onAppSelected);

        loadLaunchableApps();

        searchInput.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                filterApps(s == null ? "" : s.toString());
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });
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

    private void loadLaunchableApps() {
        PackageManager packageManager = getPackageManager();
        Intent launcherIntent = new Intent(Intent.ACTION_MAIN);
        launcherIntent.addCategory(Intent.CATEGORY_LAUNCHER);

        List<ResolveInfo> resolveInfos = packageManager.queryIntentActivities(launcherIntent, 0);
        Collator collator = Collator.getInstance(Locale.getDefault());

        for (ResolveInfo resolveInfo : resolveInfos) {
            CharSequence label = resolveInfo.loadLabel(packageManager);
            String packageName = resolveInfo.activityInfo.packageName;
            String activityName = resolveInfo.activityInfo.name;

            if (packageName.equals(getPackageName())) {
                continue;
            }

            allApps.add(new AppEntry(
                    label == null ? packageName : label.toString(),
                    packageName,
                    activityName
            ));
        }

        Collections.sort(allApps, (left, right) -> {
            int labelCompare = collator.compare(left.label, right.label);
            if (labelCompare != 0) {
                return labelCompare;
            }
            return left.packageName.compareToIgnoreCase(right.packageName);
        });

        filterApps("");
    }

    private void filterApps(String query) {
        String normalized = query.trim().toLowerCase(Locale.getDefault());
        filteredApps.clear();

        for (AppEntry app : allApps) {
            if (normalized.isEmpty()
                    || app.label.toLowerCase(Locale.getDefault()).contains(normalized)
                    || app.packageName.toLowerCase(Locale.getDefault()).contains(normalized)) {
                filteredApps.add(app);
            }
        }

        adapter.notifyDataSetChanged();
    }

    private void onAppSelected(AdapterView<?> parent, View view, int position, long id) {
        AppEntry selected = filteredApps.get(position);
        Intent result = new Intent();
        result.putExtra(EXTRA_PICKED_PACKAGE, selected.packageName);
        result.putExtra(EXTRA_PICKED_ACTIVITY, selected.activityName);
        result.putExtra(EXTRA_PICKED_LABEL, selected.label);
        setResult(RESULT_OK, result);
        finish();
    }

    private final class AppListAdapter extends BaseAdapter {
        @Override
        public int getCount() {
            return filteredApps.size();
        }

        @Override
        public Object getItem(int position) {
            return filteredApps.get(position);
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            View view = convertView;
            if (view == null) {
                view = LayoutInflater.from(AppPickerActivity.this)
                        .inflate(android.R.layout.simple_list_item_2, parent, false);
            }

            TextView title = view.findViewById(android.R.id.text1);
            TextView summary = view.findViewById(android.R.id.text2);

            AppEntry item = filteredApps.get(position);
            title.setText(item.label);
            summary.setText(item.packageName);

            return view;
        }
    }

    public static final class AppEntry {
        public final String label;
        public final String packageName;
        public final String activityName;

        public AppEntry(String label, String packageName, String activityName) {
            this.label = label;
            this.packageName = packageName;
            this.activityName = activityName;
        }
    }
}
