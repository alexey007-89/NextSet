package app.nextset.gym;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.text.InputType;
import android.view.View;
import android.view.Gravity;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import org.json.*;
import java.text.DateFormat;
import java.util.Date;
import java.util.Locale;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.HashSet;
import java.util.Set;

public final class GymActivity extends Activity {
    private static final int HEALTH_PERMISSION_REQUEST = 2;
    private static final int BG = 0xff111a19, CARD = 0xff1d2b29, TEXT = 0xfff2f7f4,
            MUTED = 0xffb4c8c2, GREEN = 0xffd1f497, FIELD = 0xff2a3b37;
    // A failed preference commit may still change Android's in-process snapshot.
    private static boolean migrationPendingRetry;
    private boolean dataBlocked;
    private boolean resumed, interactedThisResume;
    private String pendingUpdateName, pendingUpdateUrl;
    private SharedPreferences prefs;
    private SharedPreferences healthExports;
    private int requestedExport = -1;
    private Catalog exerciseCatalog;
    private JSONArray sets, history, customPlans;
    private JSONObject activePlan, draft;
    private int planStep, editing = -1;
    private LinearLayout root, body, restActions, timerAccess;
    private LinearLayout workoutFooter;
    private LinearLayout timerPanel;
    private TextView clock;
    private EditText weight, reps, rest;
    private CheckBox setWarmup;
    private TextView weightIssue, amountIssue, restIssue;
    private Bundle setDraft;
    private String selected;
    private Object invalidSelected;
    private int page;
    private LocalDate historyDay;
    private YearMonth historyMonth;
    private boolean selectingExercise;
    private long started, end;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable tick = new Runnable() {
        public void run() {
            if (clock != null) {
                long seconds = Math.max(0, (end - RestAlarm.now() + 999) / 1000);
                String label = seconds > 0
                        ? String.format(Locale.ROOT, "Отдых  %d:%02d", seconds / 60, seconds % 60)
                        : end != 0 ? "Отдых окончен" : "Таймер отдыха";
                if (!label.contentEquals(clock.getText())) clock.setText(label);
                restActions.setVisibility(seconds > 0 ? View.VISIBLE : View.GONE);
                timerPanel.setVisibility(end != 0 ? View.VISIBLE : View.GONE);
            }
            handler.postDelayed(this, 250);
        }
    };

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        prefs = getSharedPreferences("gym", MODE_PRIVATE);
        healthExports = getSharedPreferences("healthExports", MODE_PRIVATE);
        if (state != null) requestedExport = state.getInt("requestedExport", -1);
        if (state != null && state.containsKey("historyDay")) {
            historyDay = LocalDate.ofEpochDay(state.getLong("historyDay"));
            historyMonth = YearMonth.parse(state.getString("historyMonth"));
        }
        openWorkout(state);
    }

    private void openWorkout(Bundle state) {
        try {
            readWorkout(state);
        } catch (IllegalStateException | ClassCastException error) {
            showDataError("Не удалось прочитать данные Next Set. Записи не изменены.", null);
        }
    }

    private void readWorkout(Bundle state) {
        exerciseCatalog = new Catalog(this);
        Object canonicalSelected = prefs.getAll().get("selectedExerciseId");
        selected = LegacyExerciseMigration.stableId(canonicalSelected) ? (String) canonicalSelected : null;
        invalidSelected = selected == null ? canonicalSelected : null;
        sets = read("sets");
        history = read("history");
        customPlans = read("customPlans");
        try {
            String storedPlan = prefs.getString("activePlan", null);
            activePlan = storedPlan == null ? null : new JSONObject(storedPlan);
        } catch (JSONException error) {
            throw new IllegalStateException(error);
        }
        boolean migrate = migrationPendingRetry || invalidSelected != null
                || prefs.getInt("exerciseIdSchema", 0) < LegacyExerciseMigration.SCHEMA;
        if (migrate) {
            LegacyExerciseMigration migration = new LegacyExerciseMigration(getAssets());
            if (selected == null) {
                Object oldSelected = prefs.getAll().get("selected");
                selected = oldSelected == null && !prefs.contains("selected")
                        ? Catalog.DEFAULT_EXERCISE : migration.idFor(oldSelected);
            }
            migration.update(sets, history, customPlans, activePlan);

        }
        if (selected == null || selected.isEmpty()) selected = LegacyExerciseMigration.UNKNOWN;
        planStep = prefs.getInt("planStep", 0);
        if (activePlan != null) {
            selected = LegacyExerciseMigration.reference(childArray(activePlan, "rows").optJSONObject(planStep));
        }
        started = prefs.getLong("started", 0);
        int boot = Settings.Global.getInt(getContentResolver(), Settings.Global.BOOT_COUNT, -1);
        end = prefs.getInt("boot", -2) == boot ? prefs.getLong("end", 0) : 0;
        if (state != null) {
            Bundle restored = state.getBundle("setEntry");
            setDraft = restored != null && selected.equals(restored.getString("exerciseId"))
                    && restored.getInt("planStep", -2) == (activePlan == null ? -1 : planStep)
                    ? restored : null;
        }
        int firstPage = state == null ? 0 : state.getInt("page", 0);
        if (!migrate || completeExerciseMigration()) {
            dataBlocked = false;
            show(firstPage);
        }
    }

    private void showDataError(String message, Runnable retry) {
        dataBlocked = true;
        LinearLayout errorView = column();
        errorView.setBackgroundColor(BG);
        errorView.setPadding(dp(16), dp(16), dp(16), dp(16));
        add(errorView, text(message, 17, TEXT, false), 12);
        if (retry != null) add(errorView, button("Повторить", true, retry), 0);
        setContentView(errorView);
    }


    @Override protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        captureSetDraft();
        if (setDraft != null) state.putBundle("setEntry", setDraft);
        state.putInt("requestedExport", requestedExport);
        state.putInt("page", page == 2 ? 2 : 0);
        if (historyDay != null) {
            state.putLong("historyDay", historyDay.toEpochDay());
            state.putString("historyMonth", historyMonth.toString());
        }
    }

    @Override protected void onResume() {
        super.onResume();
        resumed = true;
        interactedThisResume = false;
        if (canOfferUpdate()) {
            offerPendingUpdate();
            UpdateCheck.launch(getApplicationContext(), this::receiveUpdate);
        }
        if (timerAccess != null) accessButtons();
        handler.post(tick);
    }

    @Override protected void onPause() {
        resumed = false;
        handler.removeCallbacks(tick);
        super.onPause();
    }

    private boolean canOfferUpdate() {
        return resumed && !isFinishing() && !isDestroyed() && !dataBlocked
                && page == 0 && sets != null && sets.length() == 0 && activePlan == null && started == 0
                && setDraft == null;
    }

    private void receiveUpdate(String name, String releaseUrl) {
        pendingUpdateName = name;
        pendingUpdateUrl = releaseUrl;
        offerPendingUpdate();
    }

    @Override public void onUserInteraction() {
        super.onUserInteraction();
        interactedThisResume = true;
    }

    @Override public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) offerPendingUpdate();
    }

    private void offerPendingUpdate() {
        if (pendingUpdateUrl == null || interactedThisResume || !canOfferUpdate() || !hasWindowFocus()
                || getCurrentFocus() instanceof EditText) return;
        String name = pendingUpdateName;
        String releaseUrl = pendingUpdateUrl;
        pendingUpdateName = null;
        pendingUpdateUrl = null;
        new AlertDialog.Builder(this).setTitle("Доступна новая версия")
                .setMessage("Next Set " + name + ". Открыть страницу обновления в браузере?")
                .setPositiveButton("Открыть", (dialog, which) -> {
                    try {
                        startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(releaseUrl)));
                    } catch (ActivityNotFoundException ignored) {
                        Toast.makeText(this, "Не нашёл приложение для открытия страницы", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Позже", null).show();
    }

    @Override public void onBackPressed() {
        if (page == 1 && (selectingExercise || draft != null)) {
            show(draft == null ? 0 : 4);
            selectingExercise = false;
        }
        else if (page == 4) {
            draft = null;
            show(3);
        } else if (page != 0) show(0);
        else super.onBackPressed();
    }

    private JSONArray read(String key) {
        try { return new JSONArray(prefs.getString(key, "[]")); }
        catch (JSONException error) { throw new IllegalStateException(error); }
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private LinearLayout column() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }

    private GradientDrawable background(int color) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(dp(12));
        return shape;
    }

    private void add(LinearLayout parent, View view, int gap) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.bottomMargin = dp(gap);
        parent.addView(view, params);
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        if (bold) view.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return view;
    }

    private Button button(String value, boolean primary, Runnable action) {
        Button view = new Button(this);
        view.setAllCaps(false);
        view.setText(value);
        view.setTextColor(primary ? BG : TEXT);
        view.setTextSize(15);
        view.setMinHeight(dp(48));
        view.setMinimumHeight(dp(48));
        view.setPadding(dp(10), dp(7), dp(10), dp(7));
        view.setStateListAnimator(null);
        view.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        view.setBackground(new RippleDrawable(ColorStateList.valueOf(0x22000000),
                background(primary ? GREEN : FIELD), null));
        view.setOnClickListener(v -> action.run());
        return view;
    }

    private LinearLayout card(LinearLayout parent) {
        LinearLayout panel = column();
        panel.setBackground(background(CARD));
        panel.setPadding(dp(16), dp(14), dp(16), dp(14));
        add(parent, panel, 12);
        return panel;
    }

    private void row(LinearLayout parent, View... children) {
        LinearLayout line = new LinearLayout(this);
        for (View child : children) {
            LinearLayout.LayoutParams item = new LinearLayout.LayoutParams(0, -2, 1);
            item.setMarginEnd(dp(4));
            line.addView(child, item);
        }
        add(parent, line, 8);
    }

    private void captureSetDraft() {
        if (setWarmup == null) return;
        Bundle entry = new Bundle();
        entry.putString("exerciseId", selected);
        entry.putInt("planStep", activePlan == null ? -1 : planStep);
        if (weight != null) entry.putString("weight", weight.getText().toString());
        entry.putString("amount", reps.getText().toString());
        entry.putString("rest", rest.getText().toString());
        entry.putBoolean("warmup", setWarmup.isChecked());
        entry.putBoolean("weightIssue", isIssueVisible(weightIssue));
        entry.putBoolean("amountIssue", isIssueVisible(amountIssue));
        entry.putBoolean("restIssue", isIssueVisible(restIssue));
        setDraft = entry;
    }

    private void discardSetDraft() {
        setDraft = null;
        setWarmup = null;
    }

    private void show(int destination) {
        captureSetDraft();
        setWarmup = null;
        page = destination;
        clock = null;
        timerAccess = null;
        root = column();
        root.setBackgroundColor(BG);
        root.setFocusableInTouchMode(true);
        LinearLayout header = column();
        header.setPadding(dp(18), dp(13), dp(18), dp(8));
        String[] titles = {"Тренировка", "Упражнения", "История", "Шаблоны", "Редактор шаблона"};
        add(header, text(getString(R.string.app_name), 14, GREEN, true), 2);
        add(header, text(titles[page], 28, TEXT, true), 0);
        add(root, header, 0);
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        body = column();
        body.setPadding(dp(16), dp(4), dp(16), dp(12));
        scroll.addView(body);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        workoutFooter = column();
        workoutFooter.setPadding(dp(16), 0, dp(16), dp(4));
        add(root, workoutFooter, 0);
        if (page != 4 && !selectingExercise && !(page == 1 && draft != null)) addNavigation();
        setContentView(root);
        root.requestFocus();
        if (page == 0) workout();
        if (page == 1) catalog();
        if (page == 2) history();
        if (page == 3) plans();
        if (page == 4) editor();
    }

    private void addNavigation() {
        LinearLayout navigation = new LinearLayout(this);
        navigation.setPadding(dp(6), dp(5), dp(6), dp(6));
        navigation.setBackgroundColor(CARD);
        add(root, navigation, 0);
        navigationItem(navigation, 0, "Зал", R.drawable.tab_gym);
        navigationItem(navigation, 3, "Шаблоны", R.drawable.tab_plans);
        navigationItem(navigation, 1, "Каталог", R.drawable.tab_catalog);
        navigationItem(navigation, 2, "История", R.drawable.tab_history);
    }

    private void navigationItem(LinearLayout navigation, int destination, String label, int icon) {
        boolean selectedTab = page == destination;
        LinearLayout tab = column();
        tab.setGravity(Gravity.CENTER);
        tab.setMinimumHeight(dp(56));
        tab.setContentDescription(label);
        tab.setSelected(selectedTab);
        tab.setFocusable(true);
        tab.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33d1f497),
                background(selectedTab ? FIELD : CARD), null));
        ImageView symbol = new ImageView(this);
        symbol.setImageResource(icon);
        symbol.setColorFilter(selectedTab ? GREEN : MUTED);
        tab.addView(symbol, new LinearLayout.LayoutParams(dp(22), dp(22)));
        TextView caption = text(label, 12, selectedTab ? GREEN : MUTED, selectedTab);
        caption.setGravity(Gravity.CENTER);
        tab.addView(caption, new LinearLayout.LayoutParams(-1, -2));
        tab.setOnClickListener(view -> {
            selectingExercise = false;
            show(destination == 3 && draft != null ? 4 : destination);
        });
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, -2, 1);
        params.setMargins(dp(2), 0, dp(2), 0);
        navigation.addView(tab, params);
    }

    private void catalog() {
        boolean choosingForPlan = draft != null && !selectingExercise;
        if (choosingForPlan || selectingExercise) add(body, button("Назад", false, () -> {
            selectingExercise = false;
            show(choosingForPlan ? 4 : 0);
        }), 8);
        EditText search = new EditText(this);
        search.setHint("Название, мышцы или оборудование");
        search.setSingleLine(true);
        search.setTextSize(16);
        search.setPadding(dp(14), dp(10), dp(14), dp(10));
        search.setBackground(background(FIELD));
        add(body, search, 8);
        Spinner equipment = filterSpinner("Оборудование",
                new String[]{"Всё оборудование", "Штанга", "Гантели", "Блоки и тренажёры", "Собственный вес"});
        MuscleGroup[] groups = MuscleGroup.values();
        String[] muscleLabels = new String[groups.length];
        for (int i = 0; i < groups.length; i++) muscleLabels[i] = groups[i].label;
        Spinner muscles = filterSpinner("Мышцы", muscleLabels);
        row(body, equipment, muscles);
        LinearLayout results = column();
        add(body, results, 0);
        Runnable update = () -> {
            int equipmentIndex = Math.max(0, equipment.getSelectedItemPosition());
            MuscleGroup group = groups[Math.max(0, muscles.getSelectedItemPosition())];
            Runnable reset = () -> {
                if (equipmentIndex != 0 || group != MuscleGroup.ALL) {
                    equipment.setSelection(0);
                    muscles.setSelection(0);
                } else {
                    search.setText("");
                }
            };
            catalogResults(results, search.getText().toString(), equipmentIndex, group, choosingForPlan, 30, reset);
        };
        search.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            public void onTextChanged(CharSequence s, int start, int before, int count) { update.run(); }
            public void afterTextChanged(android.text.Editable value) {}
        });
        AdapterView.OnItemSelectedListener updateFilter = new AdapterView.OnItemSelectedListener() {
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) { update.run(); }
            public void onNothingSelected(AdapterView<?> parent) {}
        };
        equipment.setOnItemSelectedListener(updateFilter);
        muscles.setOnItemSelectedListener(updateFilter);
        update.run();
    }

    private Spinner filterSpinner(String description, String[] labels) {
        Spinner spinner = new Spinner(this);
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, labels);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinner.setAdapter(adapter);
        spinner.setContentDescription(description);
        spinner.setMinimumHeight(dp(48));
        return spinner;
    }

    private boolean matchEquipment(String details, int filter) {
        String info = details.toLowerCase(Locale.ROOT).replace('ё', 'е');
        switch (filter) {
            case 1: return info.contains("штанга") || info.contains("barbell") || info.contains("e-z curl bar");
            case 2: return info.contains("гантел") || info.contains("dumbbell");
            case 3: return info.contains("блок") || info.contains("тренажер") || info.contains("cable") || info.contains("machine");
            case 4: return info.contains("собственный вес") || info.contains("турник") || info.contains("body only");
            default: return true;
        }
    }

    private void catalogResults(LinearLayout results, String query, int equipment, MuscleGroup group,
                                boolean choosingForPlan, int limit, Runnable reset) {
        results.removeAllViews();
        String filter = query.trim().toLowerCase(Locale.ROOT).replace('ё', 'е');
        TextView total = text("", 14, MUTED, false);
        add(results, total, 8);
        int matches = 0;
        for (int i = 0; i < exerciseCatalog.size(); i++) {
            String id = exerciseCatalog.idAt(i);
            String[] exercise = exerciseCatalog.exercise(id);
            String keywords = (exercise[0] + " " + exercise[1]).toLowerCase(Locale.ROOT).replace('ё', 'е');
            if (!keywords.contains(filter) || !matchEquipment(exercise[1], equipment)
                    || !exerciseCatalog.matchesMuscle(i, group)) continue;
            if (++matches > limit) continue;
            LinearLayout panel = card(results);
            add(panel, text(exercise[0], 17, TEXT, true), 3);
            add(panel, text(exercise[1], 13, MUTED, false), 0);
            panel.setMinimumHeight(dp(58));
            panel.setFocusable(true);
            panel.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33d1f497), background(CARD), null));
            panel.setOnClickListener(view -> exerciseDetails(id, () -> {
                if (choosingForPlan) configureRow(id, -1);
                else {
                    if (activePlan == null) {
                        if (!selected.equals(id)) discardSetDraft();
                        selected = id;
                        persist();
                    }
                    selectingExercise = false;
                    show(0);
                }
            }, choosingForPlan ? "Добавить" : activePlan == null ? "Выбрать" : null));
        }
        if (matches == 0) {
            total.setText("Нет упражнений по этим условиям");
            if (equipment != 0 || group != MuscleGroup.ALL) {
                add(results, button("Сбросить фильтры", false, reset), 8);
            } else if (!filter.isEmpty()) {
                add(results, button("Очистить поиск", false, reset), 8);
            }
        } else {
            total.setText("Показано " + Math.min(limit, matches) + " из " + matches);
            if (limit < matches) add(results, button("Показать ещё", false,
                    () -> catalogResults(results, query, equipment, group, choosingForPlan, limit + 30, reset)), 8);
        }
    }

    private void exerciseDetails(String index) {
        exerciseDetails(index, null, null);
    }

    private void exerciseDetails(String index, Runnable choose, String action) {
        String[] exercise = exerciseCatalog.exercise(index);
        String technique = exercise[3].isEmpty() ? "В исходном каталоге нет описания техники." : exercise[3];
        String photo = exerciseCatalog.photo(index);
        AlertDialog.Builder details = new AlertDialog.Builder(this).setTitle(exercise[0])
                .setMessage(technique + (exerciseCatalog.isImported(index) ? "\n\nFree Exercise DB · Unlicense" : ""))
                .setPositiveButton(action == null ? "Готово" : action,
                        action == null ? null : (dialog, which) -> choose.run());
        if (action != null) details.setNegativeButton("Назад", null);
        if (!photo.isEmpty()) details.setNeutralButton("Фото из каталога", (dialog, which) -> {
            Uri uri = Uri.parse("https://github.com/yuhonas/free-exercise-db/blob/main/exercises/")
                    .buildUpon().appendEncodedPath(Uri.encode(photo, "/")).build();
            try { startActivity(new Intent(Intent.ACTION_VIEW, uri)); }
            catch (ActivityNotFoundException error) {
                Toast.makeText(this, "Для просмотра фото нужен браузер", Toast.LENGTH_SHORT).show();
            }
        });
        details.show();
    }

    private EditText field(LinearLayout box, String label, String value, boolean decimal) {
        add(box, text(label, 13, MUTED, false), 0);
        EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setTextColor(TEXT);
        input.setInputType(InputType.TYPE_CLASS_NUMBER | (decimal ? InputType.TYPE_NUMBER_FLAG_DECIMAL : 0));
        input.setText(value);
        input.setSelectAllOnFocus(true);
        input.setContentDescription(label);
        input.setPadding(dp(10), dp(9), dp(10), dp(9));
        input.setBackground(background(FIELD));
        input.setMinimumHeight(dp(48));
        add(box, input, 0);
        return input;
    }

    private EditText setField(LinearLayout panel, String label, String value,
                              String increment, int minimum, int maximum) {
        add(panel, text(label, 14, MUTED, true), 4);
        LinearLayout controls = new LinearLayout(this);
        controls.setGravity(Gravity.CENTER_VERTICAL);
        EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setInputType(InputType.TYPE_CLASS_NUMBER |
                (increment.contains(".") ? InputType.TYPE_NUMBER_FLAG_DECIMAL : 0));
        input.setText(value);
        input.setHint("—");
        input.setTextColor(TEXT);
        input.setTextSize(26);
        input.setGravity(Gravity.CENTER);
        input.setSelectAllOnFocus(true);
        input.setContentDescription(label);
        input.setBackground(background(BG));
        Button less = stepButton("−", "Уменьшить: " + label,
                () -> step(input, "-" + increment, minimum, maximum));
        Button more = stepButton("+", "Увеличить: " + label,
                () -> step(input, increment, minimum, maximum));
        controls.addView(less, new LinearLayout.LayoutParams(dp(52), dp(52)));
        LinearLayout.LayoutParams amount = new LinearLayout.LayoutParams(0, dp(52), 1);
        amount.setMargins(dp(8), 0, dp(8), 0);
        controls.addView(input, amount);
        controls.addView(more, new LinearLayout.LayoutParams(dp(52), dp(52)));
        add(panel, controls, 10);
        return input;
    }

    private Button stepButton(String label, String description, Runnable action) {
        Button control = button(label, false, action);
        control.setTextSize(24);
        control.setContentDescription(description);
        return control;
    }

    private void step(EditText input, String increment, int minimum, int maximum) {
        java.math.BigDecimal value;
        try { value = new java.math.BigDecimal(input.getText().toString().trim().replace(',', '.')); }
        catch (NumberFormatException error) { value = java.math.BigDecimal.ZERO; }
        value = value.add(new java.math.BigDecimal(increment))
                .max(java.math.BigDecimal.valueOf(minimum)).min(java.math.BigDecimal.valueOf(maximum));
        input.setText(value.stripTrailingZeros().toPlainString());
    }

    private JSONObject last(String id) {
        JSONObject recent = lastIn(sets, id);
        if (recent != null) return recent;
        JSONObject previous = lastCompleted(id);
        return previous == null ? new JSONObject() : previous;
    }

    private JSONArray childArray(JSONObject parent, String key) {
        JSONArray value = parent == null ? null : parent.optJSONArray(key);
        return value == null ? new JSONArray() : value;
    }

    private JSONObject lastCompleted(String id) {
        for (int i = history.length() - 1; i >= 0; i--) {
            JSONObject session = history.optJSONObject(i);
            JSONObject recent = lastIn(childArray(session, "sets"), id);
            if (recent != null) return recent;
        }
        return null;
    }

    private JSONObject lastIn(JSONArray entries, String id) {
        for (int i = entries.length() - 1; i >= 0; i--) {
            JSONObject entry = entries.optJSONObject(i);
            if (entry != null && id.equals(LegacyExerciseMigration.reference(entry))) return entry;
        }
        return null;
    }

    private void plans() {
        add(body, button("Создать свой шаблон", true, () -> editPlan(null, -1)), 12);
        if (customPlans.length() > 0) add(body, text("Мои шаблоны", 20, TEXT, true), 8);
        for (int i = 0; i < customPlans.length(); i++) {
            JSONObject plan = customPlans.optJSONObject(i);
            if (plan != null && plan.optJSONArray("rows") != null) planCard(plan, i);
        }
        add(body, text("Готовые тренировки", 20, TEXT, true), 8);
        JSONArray builtIn = Plans.builtIn();
        planShelf(builtIn, "Всё тело", 0, 1, 2, 10, 11);
        planShelf(builtIn, "Верх тела", 3, 4, 7, 8);
        planShelf(builtIn, "Низ тела", 5, 6, 9);
    }

    private void planShelf(JSONArray plans, String heading, int... indices) {
        add(body, text(heading, 16, MUTED, true), 8);
        HorizontalScrollView scroll = new HorizontalScrollView(this);
        scroll.setHorizontalScrollBarEnabled(false);
        LinearLayout line = new LinearLayout(this);
        scroll.addView(line);
        for (int index : indices) {
            JSONObject plan = plans.optJSONObject(index);
            LinearLayout tile = column();
            tile.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33d1f497), background(CARD), null));
            tile.setPadding(dp(14), dp(12), dp(14), dp(12));
            ImageView icon = new ImageView(this);
            icon.setImageResource(R.drawable.tab_gym);
            icon.setColorFilter(GREEN);
            tile.addView(icon, new LinearLayout.LayoutParams(dp(24), dp(24)));
            TextView title = text(plan.optString("title"), 18, TEXT, true);
            title.setPadding(0, dp(8), 0, 0);
            title.setMinHeight(dp(57));
            add(tile, title, 4);
            add(tile, text(childArray(plan, "rows").length() + " упр.", 13, MUTED, false), 0);
            tile.setFocusable(true);
            tile.setOnClickListener(view -> previewPlan(plan));
            LinearLayout.LayoutParams item = new LinearLayout.LayoutParams(dp(166), -1);
            item.setMarginEnd(dp(8));
            line.addView(tile, item);
        }
        add(body, scroll, 14);
    }

    private void previewPlan(JSONObject plan) {
        StringBuilder description = new StringBuilder(plan.optString("description"));
        JSONArray rows = childArray(plan, "rows");
        for (int i = 0; i < rows.length(); i++) {
            description.append("\n\n").append(rowLabel(rows.optJSONObject(i)));
        }
        new AlertDialog.Builder(this).setTitle(plan.optString("title")).setMessage(description)
                .setPositiveButton("Начать", (dialog, which) -> startPlan(plan))
                .setNeutralButton("Сделать копию", (dialog, which) -> editPlan(plan, -1))
                .setNegativeButton("Закрыть", null).show();
    }

    private void planCard(JSONObject plan, int index) {
        LinearLayout panel = card(body);
        add(panel, text(plan.optString("title"), 19, TEXT, true), 5);
        String description = plan.optString("description");
        if (!description.isEmpty()) add(panel, text(description, 14, MUTED, false), 6);
        JSONArray rows = childArray(plan, "rows");
        add(panel, text(rows.length() + " упр.", 13, GREEN, true), 8);
        LinearLayout exercises = column();
        exercises.setVisibility(View.GONE);
        for (int i = 0; i < rows.length(); i++) {
            add(exercises, text(rowLabel(rows.optJSONObject(i)), 14, TEXT, false), 5);
        }
        add(panel, exercises, 0);
        disclose(panel, exercises, "Состав тренировки");
        row(panel, button("Начать", true, () -> startPlan(plan)),
                button(index < 0 ? "Сделать копию" : "Изменить", false, () -> editPlan(plan, index)));
    }

    private void disclose(LinearLayout parent, LinearLayout contents, String title) {
        Button toggle = button(title + "  ▾", false, () -> {});
        toggle.setOnClickListener(view -> {
            boolean expand = contents.getVisibility() != View.VISIBLE;
            contents.setVisibility(expand ? View.VISIBLE : View.GONE);
            toggle.setText(title + (expand ? "  ▴" : "  ▾"));
        });
        add(parent, toggle, 8);
    }

    private String rowLabel(JSONObject item) {
        if (item == null) return "Неизвестное упражнение · запись сохранена";
        String id = LegacyExerciseMigration.reference(item);
        String[] exercise = exerciseCatalog.exercise(id);
        if (!exerciseCatalog.contains(id)) {
            return exercise[0] + " · подходы: " + item.optString("count") + " · значение: "
                    + item.optString("amount") + " · вес: " + item.optString("weight")
                    + " · отдых: " + item.optString("rest") + " сек";
        }
        String weightLabel = item.optString("weight");
        return exercise[0] + " · " + item.optInt("count") + " × " + item.optInt("amount")
                + (exercise[2].isEmpty() ? " сек" : " повт.")
                + (weightLabel.isEmpty() ? "" : " · " + weightLabel + " " + exercise[2])
                + " · отдых " + item.optInt("rest") + " сек";
    }

    private void startPlan(JSONObject plan) {
        if (childArray(plan, "rows").length() == 0) return;
        if (sets.length() > 0) {
            new AlertDialog.Builder(this).setMessage("Сначала заверши текущую тренировку.")
                    .setPositiveButton("К тренировке", (dialog, which) -> show(0))
                    .setNegativeButton("Закрыть", null).show();
            return;
        }
        discardSetDraft();
        draft = null;
        activePlan = Plans.copy(plan);
        planStep = 0;
        movePlanStep(0);
    }

    private void movePlanStep(int offset) {
        selectPlanStep(planStep + offset);
    }

    private void selectPlanStep(int next) {
        JSONArray rows = childArray(activePlan, "rows");
        if (next < 0 || next >= rows.length()) return;
        if (next != planStep) discardSetDraft();
        planStep = next;
        selected = LegacyExerciseMigration.reference(rows.optJSONObject(next));
        persist();
        show(0);
    }

    private int workingSetsFor(int step) {
        int count = 0;
        for (int i = 0; i < sets.length(); i++) {
            JSONObject set = sets.optJSONObject(i);
            if (set == null) continue;
            boolean matches = step < 0 ? selected.equals(LegacyExerciseMigration.reference(set))
                    : set.optInt("step", -1) == step;
            if (matches && !set.optBoolean("warmup")) count++;
        }
        return count;
    }

    private void showWorkoutPlan() {
        JSONArray rows = childArray(activePlan, "rows");
        String[] exercises = new String[rows.length()];
        for (int i = 0; i < exercises.length; i++) {
            JSONObject item = rows.optJSONObject(i);
            exercises[i] = item == null ? rowLabel(null)
                    : exerciseCatalog.exercise(LegacyExerciseMigration.reference(item))[0] + " · "
                    + workingSetsFor(i) + "/" + item.optInt("count");
        }
        new AlertDialog.Builder(this).setTitle(activePlan.optString("title"))
                .setSingleChoiceItems(exercises, planStep, (dialog, index) -> {
                    dialog.dismiss();
                    if (index != planStep) selectPlanStep(index);
                }).setNegativeButton("Закрыть", null).show();
    }

    private void editPlan(JSONObject source, int index) {
        draft = source == null ? record("title", "", "rows", new JSONArray()) : Plans.copy(source);
        editing = index;
        if (source != null && index < 0) put(draft, "title", source.optString("title") + " · копия");
        show(4);
    }

    private void editor() {
        if (draft == null) {
            show(3);
            return;
        }
        EditText name = new EditText(this);
        name.setSingleLine(true);
        name.setHint("Название тренировки");
        name.setText(draft.optString("title"));
        add(body, name, 12);
        JSONArray rows = draft.optJSONArray("rows");
        add(body, button("Добавить из каталога", false, () -> {
            put(draft, "title", name.getText().toString().trim());
            show(1);
        }), 8);
        for (int i = 0; i < rows.length(); i++) {
            int position = i;
            JSONObject item = rows.optJSONObject(i);
            LinearLayout panel = card(body);
            add(panel, text(rowLabel(item), 16, TEXT, true), 4);
            row(panel, button("Изменить", false, () -> configureRow(LegacyExerciseMigration.reference(item), position)),
                    button("Выше", false, () -> {
                        if (position == 0) return;
                        put(draft, "title", name.getText().toString().trim());
                        Object current = rows.opt(position);
                        writeRow(rows, position, rows.opt(position - 1));
                        writeRow(rows, position - 1, current);
                        show(4);
                    }), button("Убрать", false, () -> {
                        put(draft, "title", name.getText().toString().trim());
                        rows.remove(position);
                        show(4);
                    }));
        }
        row(body, button("Отмена", false, () -> {
            draft = null;
            show(3);
        }), button("Сохранить шаблон", true, () -> {
            String title = name.getText().toString().trim();
            if (title.isEmpty() || rows.length() == 0) {
                Toast.makeText(this, "Введи название и добавь упражнение", Toast.LENGTH_SHORT).show();
                return;
            }
            put(draft, "title", title);
            if (editing < 0) customPlans.put(draft);
            else writeRow(customPlans, editing, draft);
            persist();
            draft = null;
            show(3);
        }));
    }

    private void configureRow(String exerciseId, int position) {
        if (!exerciseCatalog.contains(exerciseId)) {
            Toast.makeText(this, "Этого упражнения нет в каталоге", Toast.LENGTH_LONG).show();
            return;
        }
        JSONArray rows = draft.optJSONArray("rows");
        JSONObject item = position < 0 ? new JSONObject() : rows.optJSONObject(position);
        String[] exercise = exerciseCatalog.exercise(exerciseId);
        boolean timed = exercise[2].isEmpty();
        LinearLayout fields = column();
        fields.setPadding(dp(22), dp(8), dp(22), dp(4));
        EditText count = field(fields, "Подходов", item.optString("count", "3"), false);
        EditText amount = field(fields, timed ? "Секунд за подход" : "Повторов за подход",
                item.optString("amount", timed ? "30" : "10"), false);
        EditText pause = field(fields, "Отдых, сек", item.optString("rest", "90"), false);
        EditText load = timed || exercise[2].equals("—") ? null :
                field(fields, exercise[2] + " (по желанию)", item.optString("weight", ""), true);
        boolean adding = position < 0;
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle(exercise[0]).setView(fields)
                .setNegativeButton("Отмена", null).setPositiveButton(adding ? "Добавить" : "Готово", null).create();
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> {
            try {
                int countValue = positive(count, 99);
                int amountValue = positive(amount, 3600);
                int restValue = positive(pause, 3600);
                String weightValue = load == null ? "" : load.getText().toString().trim().replace(',', '.');
                if (!weightValue.isEmpty()) {
                    java.math.BigDecimal parsed = new java.math.BigDecimal(weightValue);
                    if (parsed.signum() < 0 || parsed.compareTo(java.math.BigDecimal.valueOf(9999)) > 0)
                        throw new NumberFormatException();
                    weightValue = parsed.stripTrailingZeros().toPlainString();
                }
                JSONObject replacement = record("exerciseId", exerciseId, "count", countValue,
                        "amount", amountValue, "rest", restValue, "weight", weightValue);
                if (adding) rows.put(replacement); else writeRow(rows, position, replacement);
                dialog.dismiss();
                if (adding) show(4);
                else refreshEditor();
            } catch (NumberFormatException error) {
                Toast.makeText(this, "Проверь подходы, повторы, вес и отдых", Toast.LENGTH_LONG).show();
            }
        });
    }

    private void refreshEditor() {
        EditText name = (EditText) body.getChildAt(0);
        put(draft, "title", name.getText().toString().trim());
        show(4);
    }

    private int positive(EditText field, int max) {
        int value = Integer.parseInt(field.getText().toString().trim());
        if (value < 1 || value > max) throw new NumberFormatException();
        return value;
    }

    private void put(JSONObject object, String key, String value) {
        try { object.put(key, value); }
        catch (JSONException error) { throw new IllegalStateException(error); }
    }

    private void writeRow(JSONArray array, int index, Object value) {
        try { array.put(index, value); }
        catch (JSONException error) { throw new IllegalStateException(error); }
    }

    private void workout() {
        JSONObject target = activePlan == null ? null : childArray(activePlan, "rows").optJSONObject(planStep);
        if (sets.length() == 0 && activePlan == null) workoutBanner();
        int recordedForExercise = workingSetsFor(activePlan == null ? -1 : planStep);
        if (activePlan != null) {
            JSONArray rows = childArray(activePlan, "rows");
            LinearLayout planCard = card(body);
            add(planCard, text(activePlan.optString("title"), 18, TEXT, true), 4);
            add(planCard, text("Упражнение " + (planStep + 1) + " из " + rows.length()
                    + " · подходы " + recordedForExercise + "/" + (target == null ? "—" : target.optInt("count")), 14, GREEN, false), 4);
            Button previous = button("‹ Назад", false, () -> movePlanStep(-1));
            Button next = button("Дальше ›", false, () -> movePlanStep(1));
            previous.setEnabled(planStep > 0);
            next.setEnabled(planStep + 1 < rows.length());
            row(planCard, previous, next);
            add(planCard, button("Все упражнения", false, this::showWorkoutPlan), 4);
            if (sets.length() == 0) add(planCard, button("Выйти из шаблона", false, () -> {
                discardSetDraft();
                activePlan = null;
                persist();
                show(0);
            }), 0);
        }
        timerPanel = card(workoutFooter);
        timerPanel.setVisibility(end != 0 ? View.VISIBLE : View.GONE);
        clock = text("Отдых", 23, GREEN, true);
        add(timerPanel, clock, 0);
        restActions = column();
        restActions.setVisibility(View.GONE);
        add(timerPanel, restActions, 0);
        row(restActions, button("+30 секунд", false, () -> {
            if (end > RestAlarm.now()) changeTimer(end + 30_000);
        }), button("Закончить отдых", false, () -> changeTimer(0)));
        LinearLayout panel = card(body);
        String[] exercise = exerciseCatalog.exercise(selected);
        boolean timed = exercise[2].isEmpty();
        add(panel, text(exercise[0], 23, TEXT, true), 4);
        add(panel, text(exercise[1], 14, MUTED, false), 8);
        boolean knownExercise = exerciseCatalog.contains(selected) && (activePlan == null || target != null);
        if (knownExercise) {
            Button technique = button("Техника", false, () -> exerciseDetails(selected));
            if (activePlan == null) row(panel, technique, button("Сменить", false, () -> {
                selectingExercise = true;
                show(1);
            }));
            else add(panel, technique, 8);
        } else if (activePlan == null) {
            add(panel, button("Выбрать упражнение", false, () -> {
                selectingExercise = true;
                show(1);
            }), 8);
        }
        JSONObject last = knownExercise ? last(selected) : new JSONObject();
        JSONObject previousSession = knownExercise ? lastCompleted(selected) : null;
        if (previousSession != null) {
            add(panel, text("Прошлая тренировка · " + setResult(previousSession), 14, GREEN, true), 9);
        }
        LinearLayout entry = card(body);
        add(entry, text("Подход " + (recordedForExercise + 1), 20, TEXT, true), 12);
        boolean weighted = !timed && !exercise[2].equals("—");
        String defaultWeight = target == null ? "" : target.optString("weight", "");
        weight = weighted ? setField(entry, exercise[2], defaultWeight.isEmpty()
                ? last.optString("weight", "") : defaultWeight, "2.5", 0, 9999) : null;
        if (weight != null) {
            weight.setKeyListener(android.text.method.DigitsKeyListener.getInstance("0123456789.,+-"));
            weight.setRawInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        }
        weightIssue = weight == null ? null : entryIssue(entry, "Вес: от 0 до 9999.");
        reps = setField(entry, timed ? "Длительность, сек" : "Повторы",
                target == null ? last.optString("amount", timed ? "30" : "10") : target.optString("amount"),
                timed ? "5" : "1", 1, 3600);
        amountIssue = entryIssue(entry, timed ? "Длительность: от 1 до 3600 целых секунд."
                : "Повторы: целое число от 1 до 3600.");
        LinearLayout rests = column();
        rest = field(rests, "Отдых, сек", target == null ? last.optString("rest", "90") : target.optString("rest"), false);
        restIssue = entryIssue(rests, "Отдых: от 1 до 3600 целых секунд.");
        CheckBox warmup = new CheckBox(this);
        warmup.setText("Разминка");
        if (setDraft != null) {
            if (weight != null && setDraft.containsKey("weight")) {
                weight.setText(setDraft.getString("weight"));
            }
            reps.setText(setDraft.getString("amount"));
            rest.setText(setDraft.getString("rest"));
            warmup.setChecked(setDraft.getBoolean("warmup"));
            showIssue(weightIssue, setDraft.getBoolean("weightIssue"));
            showIssue(amountIssue, setDraft.getBoolean("amountIssue"));
            showIssue(restIssue, setDraft.getBoolean("restIssue"));
        }
        if (weight != null) clearIssueWhenCorrected(weight, weightIssue, true);
        clearIssueWhenCorrected(reps, amountIssue, false);
        clearIssueWhenCorrected(rest, restIssue, false);
        setWarmup = warmup;
        row(entry, rests, warmup);
        Button save = button("✓  Подход готов", true, () -> saveSet(warmup.isChecked()));
        save.setEnabled(knownExercise);
        add(workoutFooter, save, 4);

        if (sets.length() > 0) {
            add(body, text("Записанные подходы · " + sets.length(), 18, TEXT, true), 8);
            row(body, button("Отменить подход", false, () -> {
                discardSetDraft();
                sets.remove(sets.length() - 1);
                if (sets.length() == 0) started = 0;
                changeTimer(0);
                show(0);
            }), button("Завершить", false, this::requestFinishWorkout));
            showSets(card(body), sets);
        }
        timerAccess = column();
        add(body, timerAccess, 0);
        accessButtons();
    }

    private void workoutBanner() {
        TextView banner = text("Быстрая запись", 22, TEXT, true);
        banner.setBackgroundResource(R.drawable.next_set_banner);
        banner.setGravity(Gravity.CENTER_VERTICAL);
        banner.setPadding(dp(14), 0, dp(14), 0);
        banner.setMinHeight(dp(76));
        add(body, banner, 12);
    }

    private void accessButtons() {
        timerAccess.removeAllViews();
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            add(timerAccess, button("Разрешить сигнал таймера", false, () ->
                    requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1)), 0);
        }
        if (Build.VERSION.SDK_INT >= 31 && !RestAlarm.exact(this)) {
            add(timerAccess, button("Разрешить точный сигнал в фоне", false, () ->
                    startActivity(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                            Uri.parse("package:" + getPackageName())))), 0);
        } else if (end > RestAlarm.now()) {
            RestAlarm.schedule(this, end);
        }
    }

    @Override public void onRequestPermissionsResult(int code, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(code, permissions, results);
        if (code == HEALTH_PERMISSION_REQUEST) {
            int index = requestedExport;
            requestedExport = -1;
            if (index >= 0 && results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED) {
                exportWorkout(index, null);
            } else {
                Toast.makeText(this, "Для выгрузки нужен доступ на запись тренировок", Toast.LENGTH_LONG).show();
            }
            return;
        }
        if (timerAccess != null) accessButtons();
    }

    private TextView entryIssue(LinearLayout parent, String message) {
        TextView issue = text(message, 13, 0xffffb4a9, false);
        issue.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        issue.setVisibility(View.GONE);
        add(parent, issue, 4);
        return issue;
    }

    private boolean isIssueVisible(TextView issue) {
        return issue != null && issue.getVisibility() == View.VISIBLE;
    }

    private void showIssue(TextView issue, boolean invalid) {
        if (issue != null) issue.setVisibility(invalid ? View.VISIBLE : View.GONE);
    }

    private void clearIssueWhenCorrected(EditText field, TextView issue, boolean decimal) {
        field.setAccessibilityDelegate(new View.AccessibilityDelegate() {
            @Override public void onInitializeAccessibilityNodeInfo(View host,
                    android.view.accessibility.AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                boolean invalid = isIssueVisible(issue);
                info.setContentInvalid(invalid);
                info.setError(invalid ? issue.getText() : null);
            }
        });
        field.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence value, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence value, int start, int before, int count) {
                if (isIssueVisible(issue) && (decimal ? SetEntryInput.weight(value.toString()) != null
                        : SetEntryInput.whole(value.toString()) != null)) showIssue(issue, false);
            }
            @Override public void afterTextChanged(android.text.Editable value) {}
        });
    }

    private void saveSet(boolean warmup) {
        if (!exerciseCatalog.contains(selected)
                || (activePlan != null && childArray(activePlan, "rows").optJSONObject(planStep) == null)) return;
        String load = weight == null ? "0" : SetEntryInput.weight(weight.getText().toString());
        Integer amount = SetEntryInput.whole(reps.getText().toString());
        Integer seconds = SetEntryInput.whole(rest.getText().toString());
        showIssue(weightIssue, load == null);
        showIssue(amountIssue, amount == null);
        showIssue(restIssue, seconds == null);
        EditText firstInvalid = load == null ? weight : amount == null ? reps : seconds == null ? rest : null;
        if (firstInvalid != null) {
            TextView firstIssue = load == null ? weightIssue : amount == null ? amountIssue : restIssue;
            firstInvalid.requestFocus();
            firstInvalid.post(() -> {
                android.graphics.Rect bounds = new android.graphics.Rect();
                firstInvalid.getDrawingRect(bounds);
                int[] fieldLocation = new int[2];
                int[] issueLocation = new int[2];
                firstInvalid.getLocationInWindow(fieldLocation);
                firstIssue.getLocationInWindow(issueLocation);
                bounds.bottom = Math.max(bounds.bottom + dp(28),
                        issueLocation[1] + firstIssue.getHeight() - fieldLocation[1] + dp(4));
                firstInvalid.requestRectangleOnScreen(bounds);
            });
            return;
        }
        discardSetDraft();
        if (started == 0) started = System.currentTimeMillis();
        sets.put(record("exerciseId", selected, "amount", amount, "weight", load,
                "rest", seconds, "warmup", warmup, "step", activePlan == null ? -1 : planStep));
        changeTimer(RestAlarm.now() + seconds * 1000L);
        getSystemService(InputMethodManager.class).hideSoftInputFromWindow(reps.getWindowToken(), 0);
        show(0);
    }

    private void requestFinishWorkout() {
        int remaining = 0;
        if (activePlan != null) {
            JSONArray rows = childArray(activePlan, "rows");
            for (int i = 0; i < rows.length(); i++) {
                JSONObject row = rows.optJSONObject(i);
                if (row != null) remaining += Math.max(0, row.optInt("count") - workingSetsFor(i));
            }
        }
        if (remaining == 0) {
            finishWorkout();
            return;
        }
        new AlertDialog.Builder(this).setTitle("Завершить раньше?")
                .setMessage("Осталось рабочих подходов по плану: " + remaining + ". Выполненные подходы сохранятся.")
                .setPositiveButton("Завершить", (dialog, which) -> finishWorkout())
                .setNegativeButton("Продолжить тренировку", null).show();
    }

    private void finishWorkout() {
        discardSetDraft();
        long finished = System.currentTimeMillis();
        history.put(record("started", started, "finished", finished, "sets", sets,
                "title", activePlan == null ? "" : activePlan.optString("title")));
        sets = new JSONArray();
        activePlan = null;
        started = 0;
        changeTimer(0);
        historyDay = dayAt(finished);
        historyMonth = YearMonth.from(historyDay);
        show(2);
    }

    private LocalDate dayAt(long millis) {
        return Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate();
    }

    private void history() {
        if (historyDay == null) {
            JSONObject latest = history.optJSONObject(history.length() - 1);
            historyDay = latest == null ? LocalDate.now() : dayAt(latest.optLong("finished"));
            historyMonth = YearMonth.from(historyDay);
        }
        Set<LocalDate> workoutDays = new HashSet<>();
        for (int i = 0; i < history.length(); i++) {
            JSONObject session = history.optJSONObject(i);
            if (session != null) workoutDays.add(dayAt(session.optLong("finished")));
        }
        calendar(workoutDays);
        add(body, text(historyDay.format(DateTimeFormatter.ofPattern("d MMMM yyyy", new Locale("ru"))),
                19, TEXT, true), 8);
        if (!workoutDays.contains(historyDay)) {
            add(body, text("В этот день нет завершённых тренировок.", 15, MUTED, false), 12);
        }
        for (int i = history.length() - 1; i >= 0; i--) {
            int index = i;
            JSONObject session = history.optJSONObject(i);
            if (session == null || !dayAt(session.optLong("finished")).equals(historyDay)) continue;
            LinearLayout panel = card(body);
            String date = DateFormat.getTimeInstance(DateFormat.SHORT)
                    .format(new Date(session.optLong("finished")));
            String title = session.optString("title");
            add(panel, text(title.isEmpty() ? "Тренировка в зале" : title, 19, TEXT, true), 4);
            JSONArray sessionSets = childArray(session, "sets");
            add(panel, text(date + " · " + sessionSets.length() + " подх.", 14, MUTED, false), 10);
            if (Build.VERSION.SDK_INT >= 34) {
                if (healthExports.getBoolean(exportId(index, session), false)) {
                    add(panel, text("Выгружено в Health Connect", 14, GREEN, false), 0);
                } else {
                    Button export = button("Выгрузить в Health Connect", true, () -> {});
                    export.setOnClickListener(view -> exportWorkout(index, export));
                    add(panel, export, 0);
                }
            } else {
                add(panel, text("Выгрузка в Health Connect доступна с Android 14.", 14, MUTED, false), 8);
            }
            LinearLayout details = column();
            details.setVisibility(View.GONE);
            showSets(details, sessionSets);
            add(panel, details, 0);
            disclose(panel, details, "Подходы");
        }
        if (Build.VERSION.SDK_INT >= 34 && !workoutDays.contains(historyDay)) {
            add(body, text("Health Connect: выбери отмеченный день, чтобы выгрузить тренировку.",
                    14, MUTED, false), 12);
        }
    }

    private void calendar(Set<LocalDate> workoutDays) {
        LinearLayout calendar = card(body);
        calendar.setPadding(dp(8), dp(8), dp(8), dp(8));
        LinearLayout heading = new LinearLayout(this);
        heading.setGravity(Gravity.CENTER_VERTICAL);
        Button earlier = button("‹", false, () -> changeHistoryMonth(-1));
        earlier.setContentDescription("Предыдущий месяц");
        heading.addView(earlier, new LinearLayout.LayoutParams(dp(48), dp(48)));
        String month = historyMonth.format(DateTimeFormatter.ofPattern("LLLL yyyy", new Locale("ru")));
        TextView label = text(month, 17, TEXT, true);
        label.setGravity(Gravity.CENTER);
        heading.addView(label, new LinearLayout.LayoutParams(0, -2, 1));
        Button later = button("›", false, () -> changeHistoryMonth(1));
        later.setContentDescription("Следующий месяц");
        heading.addView(later, new LinearLayout.LayoutParams(dp(48), dp(48)));
        add(calendar, heading, 8);

        LinearLayout weekdays = new LinearLayout(this);
        for (String name : new String[]{"Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс"}) {
            TextView weekday = text(name, 12, MUTED, true);
            weekday.setGravity(Gravity.CENTER);
            weekdays.addView(weekday, new LinearLayout.LayoutParams(0, dp(24), 1));
        }
        add(calendar, weekdays, 2);
        int offset = historyMonth.atDay(1).getDayOfWeek().getValue() - 1;
        int length = historyMonth.lengthOfMonth();
        for (int first = 1 - offset; first <= length; first += 7) {
            LinearLayout week = new LinearLayout(this);
            for (int number = first; number < first + 7; number++) {
                LinearLayout.LayoutParams width = new LinearLayout.LayoutParams(0, dp(44), 1);
                width.setMargins(dp(1), dp(1), dp(1), dp(1));
                if (number < 1 || number > length) {
                    week.addView(new View(this), width);
                    continue;
                }
                LocalDate date = historyMonth.atDay(number);
                boolean trained = workoutDays.contains(date);
                boolean chosen = date.equals(historyDay);
                TextView day = text(number + (trained ? "\n•" : ""), 14,
                        chosen ? BG : trained ? GREEN : TEXT, trained || chosen);
                day.setGravity(Gravity.CENTER);
                day.setIncludeFontPadding(false);
                day.setLineSpacing(0, 0.85f);
                day.setSelected(chosen);
                day.setFocusable(true);
                day.setContentDescription(date.format(DateTimeFormatter.ofPattern("d MMMM yyyy",
                        new Locale("ru"))) + (trained ? ", есть тренировка" : ""));
                day.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33d1f497),
                        background(chosen ? GREEN : trained ? FIELD : CARD), null));
                day.setOnClickListener(view -> {
                    historyDay = date;
                    show(2);
                });
                week.addView(day, width);
            }
            add(calendar, week, 0);
        }
    }

    private void changeHistoryMonth(int delta) {
        historyMonth = historyMonth.plusMonths(delta);
        historyDay = historyMonth.atDay(Math.min(historyDay.getDayOfMonth(), historyMonth.lengthOfMonth()));
        show(2);
    }

    private String exportId(int index, JSONObject session) {
        // History is append-only, so older workouts can receive stable IDs without migration.
        return "nextset:" + session.optLong("started") + ":" + session.optLong("finished") + ":" + index;
    }

    private void exportWorkout(int index, Button button) {
        if (dataBlocked || migrationPendingRetry) return;
        if (Build.VERSION.SDK_INT < 34) return;
        JSONObject session = history.optJSONObject(index);
        if (session == null) return;
        if (checkSelfPermission(HealthExport.WRITE_EXERCISE) != PackageManager.PERMISSION_GRANTED) {
            requestedExport = index;
            requestPermissions(new String[]{HealthExport.WRITE_EXERCISE}, HEALTH_PERMISSION_REQUEST);
            return;
        }
        if (button != null) button.setEnabled(false);
        String id = exportId(index, session);
        String title = session.optString("title").trim();
        HealthExport.write(this, id, title.isEmpty() ? "Тренировка в зале" : title,
                session.optLong("started"), session.optLong("finished"), error -> {
                    if (error == null) healthExports.edit().putBoolean(id, true).apply();
                    if (isDestroyed()) return;
                    if (button != null) button.setEnabled(true);
                    Toast.makeText(this, error == null ? "Выгружено в Health Connect" : error,
                            error == null ? Toast.LENGTH_SHORT : Toast.LENGTH_LONG).show();
                    if (error == null && page == 2) show(2);
                });
    }

    private void showSets(LinearLayout container, JSONArray entries) {
        for (int i = 0; i < entries.length(); i++) {
            JSONObject entry = entries.optJSONObject(i);
            if (entry == null) {
                add(container, text("Неизвестный подход · запись сохранена", 14, MUTED, false), 8);
                continue;
            }
            String[] exercise = exerciseCatalog.exercise(LegacyExerciseMigration.reference(entry));
            String warmup = entry.optBoolean("warmup") ? " · разминка" : "";
            LinearLayout line = new LinearLayout(this);
            line.setGravity(Gravity.CENTER_VERTICAL);
            TextView number = text(String.valueOf(i + 1), 14, GREEN, true);
            number.setGravity(Gravity.CENTER);
            line.addView(number, new LinearLayout.LayoutParams(dp(28), dp(34)));
            TextView entryText = text(exercise[0] + "\n" + setResult(entry) + warmup, 14, TEXT, false);
            line.addView(entryText, new LinearLayout.LayoutParams(0, -2, 1));
            add(container, line, 10);
        }
    }

    private String setResult(JSONObject entry) {
        String id = LegacyExerciseMigration.reference(entry);
        if (!exerciseCatalog.contains(id)) {
            return "Значение: " + entry.optString("amount") + " · вес: " + entry.optString("weight")
                    + " · отдых: " + entry.optString("rest") + " сек";
        }
        String unit = exerciseCatalog.exercise(id)[2];
        String amount = entry.optString("amount");
        if (unit.isEmpty()) return amount + " сек";
        if (unit.equals("—")) return amount + " повт.";
        return entry.optString("weight").replace('.', ',') + " " + unit + " × " + amount;
    }

    private void changeTimer(long deadline) {
        end = deadline;
        persist();
        RestAlarm.schedule(this, end);
    }

    private SharedPreferences.Editor exercisePreferences() {
        SharedPreferences.Editor change = prefs.edit();
        if (invalidSelected != null) {
            String backup = "legacySelectedExerciseId";
            while (prefs.contains(backup)) backup += "_";
            change.putString(backup, invalidSelected.getClass().getName() + ": " + invalidSelected);
        }
        return change.putString("sets", sets.toString()).putString("history", history.toString())
                .putString("customPlans", customPlans.toString())
                .putString("activePlan", activePlan == null ? null : activePlan.toString())
                .putString("selectedExerciseId", selected)
                .putInt("exerciseIdSchema", LegacyExerciseMigration.SCHEMA);
    }

    private boolean completeExerciseMigration() {
        migrationPendingRetry = true;
        if (exercisePreferences().commit()) {
            migrationPendingRetry = false;
            invalidSelected = null;
            return true;
        }
        showDataError("Не удалось сохранить обновление данных. Освободи место и повтори.",
                () -> openWorkout(null));
        return false;
    }

    private void persist() {
        exercisePreferences()
                .putInt("planStep", planStep)
                .putLong("started", started).putLong("end", end)
                .putInt("boot", Settings.Global.getInt(getContentResolver(), Settings.Global.BOOT_COUNT, -1))
                .commit();
    }

    private JSONObject record(Object... pairs) {
        JSONObject json = new JSONObject();
        try {
            for (int i = 0; i < pairs.length; i += 2) json.put((String) pairs[i], pairs[i + 1]);
            return json;
        } catch (JSONException error) {
            throw new IllegalStateException(error);
        }
    }
}

