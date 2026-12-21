package app.nextset.gym;

import android.content.res.AssetManager;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** Maps Next Set 0.8 catalog positions independently of the current catalog. */
final class LegacyExerciseMigration {
    static final int SCHEMA = 1;
    static final String UNKNOWN = "legacy:unknown";
    private static final String ID = "exerciseId";
    private final List<String> legacyIds = new ArrayList<>();

    LegacyExerciseMigration(AssetManager assets) {
        try (BufferedReader input = new BufferedReader(new InputStreamReader(
                assets.open("legacy-exercise-ids-v0.8.txt"), StandardCharsets.UTF_8))) {
            for (String line; (line = input.readLine()) != null;) legacyIds.add(line);
        } catch (IOException error) {
            throw new IllegalStateException("Unable to read Next Set 0.8 exercise mapping", error);
        }
    }

    String idFor(Object value) {
        if (value instanceof Integer || value instanceof Long) {
            long index = ((Number) value).longValue();
            if (index >= 0 && index < legacyIds.size()) return legacyIds.get((int) index);
            return "legacy:" + index;
        }
        return stableId(value) ? (String) value : UNKNOWN;
    }

    static boolean stableId(Object value) {
        if (!(value instanceof String)) return false;
        String id = (String) value;
        return id.matches("builtin:[0-9]+") || (id.startsWith("free:") && id.length() > 5)
                || id.matches("legacy:(unknown|-?[0-9]+)");
    }

    static String reference(JSONObject row) {
        if (row == null) return UNKNOWN;
        Object value = row.opt(ID);
        return stableId(value) ? (String) value : UNKNOWN;
    }

    void update(JSONArray sets, JSONArray history, JSONArray plans, JSONObject activePlan) {
        updateRows(sets);
        updateChildren(history, "sets");
        updateChildren(plans, "rows");
        if (activePlan != null) updateRows(activePlan.optJSONArray("rows"));
    }

    private void updateChildren(JSONArray containers, String key) {
        if (containers == null) return;
        for (int i = 0; i < containers.length(); i++) {
            JSONObject container = containers.optJSONObject(i);
            if (container != null) updateRows(container.optJSONArray(key));
        }
    }

    private void updateRows(JSONArray rows) {
        if (rows == null) return;
        for (int i = 0; i < rows.length(); i++) {
            JSONObject row = rows.optJSONObject(i);
            if (row == null || stableId(row.opt(ID))) continue;
            try {
                if (row.has(ID)) {
                    String backup = "legacyExerciseId";
                    while (row.has(backup)) backup += "_";
                    row.put(backup, row.opt(ID));
                }
                row.put(ID, idFor(row.opt("exercise")));
            } catch (JSONException error) {
                throw new IllegalStateException(error);
            }
        }
    }
}
