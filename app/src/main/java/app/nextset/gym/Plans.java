package app.nextset.gym;

import org.json.JSONArray;
import org.json.JSONObject;
import org.json.JSONException;

final class Plans {
    static JSONArray builtIn() {
        JSONArray plans = new JSONArray();
        plans.put(plan("Всё тело A", "Базовые движения со штангой и блоком", new Object[][] {
            {"builtin:6", 3, 8, 120}, {"builtin:0", 3, 8, 120}, {"builtin:3", 3, 10, 90}, {"builtin:8", 2, 10, 120}, {"builtin:15", 2, 30, 60}
        }));
        plans.put(plan("Всё тело B", "Тренажёры и гантели", new Object[][] {
            {"builtin:7", 3, 10, 120}, {"builtin:1", 3, 10, 90}, {"builtin:4", 3, 10, 90}, {"builtin:9", 2, 12, 75}, {"builtin:12", 2, 12, 60}
        }));
        plans.put(plan("Всё тело · тренажёры", "Пять упражнений на основных тренажёрах", new Object[][] {
            {"builtin:7", 3, 10, 120}, {"builtin:16", 3, 10, 90}, {"builtin:3", 3, 10, 90}, {"builtin:9", 2, 12, 75}, {"builtin:37", 2, 12, 60}
        }));
        plans.put(plan("Верх тела A", "Горизонтальные жимы и тяги", new Object[][] {
            {"builtin:0", 3, 8, 120}, {"builtin:4", 3, 10, 90}, {"builtin:11", 3, 10, 90}, {"builtin:3", 3, 10, 90}, {"builtin:13", 2, 12, 60}
        }));
        plans.put(plan("Верх тела B", "Наклонный жим, спина и плечи", new Object[][] {
            {"builtin:1", 3, 10, 90}, {"builtin:22", 3, 10, 90}, {"builtin:23", 3, 10, 90}, {"builtin:12", 2, 12, 60}, {"builtin:14", 2, 12, 60}
        }));
        plans.put(plan("Низ тела A", "Присед и задняя поверхность бедра", new Object[][] {
            {"builtin:6", 3, 8, 150}, {"builtin:8", 3, 8, 120}, {"builtin:10", 2, 12, 75}, {"builtin:37", 3, 12, 60}
        }));
        plans.put(plan("Низ тела B", "Жим ногами, ягодицы и икры", new Object[][] {
            {"builtin:7", 3, 10, 120}, {"builtin:35", 3, 10, 120}, {"builtin:36", 2, 12, 75}, {"builtin:38", 3, 12, 60}
        }));
        plans.put(plan("Грудь, плечи и трицепс", "Жимовой день", new Object[][] {
            {"builtin:0", 3, 8, 120}, {"builtin:1", 3, 10, 90}, {"builtin:11", 3, 10, 90}, {"builtin:12", 2, 12, 60}, {"builtin:14", 2, 12, 60}
        }));
        plans.put(plan("Спина и бицепс", "Тяговый день", new Object[][] {
            {"builtin:3", 3, 10, 90}, {"builtin:21", 3, 8, 120}, {"builtin:5", 2, 10, 90}, {"builtin:25", 2, 12, 60}, {"builtin:39", 2, 12, 60}
        }));
        plans.put(plan("Ноги и корпус", "Тренажёры, выпады и планка", new Object[][] {
            {"builtin:7", 3, 10, 120}, {"builtin:32", 2, 10, 90}, {"builtin:9", 3, 12, 75}, {"builtin:37", 2, 12, 60}, {"builtin:15", 2, 30, 60}
        }));
        plans.put(plan("Всё тело · гантели", "Вариант со скамьёй и гантелями", new Object[][] {
            {"builtin:29", 3, 10, 90}, {"builtin:17", 3, 10, 90}, {"builtin:5", 3, 10, 90}, {"builtin:34", 3, 10, 90}, {"builtin:12", 2, 12, 60}
        }));
        plans.put(plan("Короткая тренировка", "Четыре основных движения", new Object[][] {
            {"builtin:7", 2, 10, 90}, {"builtin:16", 2, 10, 90}, {"builtin:4", 2, 10, 90}, {"builtin:15", 2, 30, 60}
        }));
        return plans;
    }

    private static JSONObject plan(String title, String description, Object[][] defaults) {
        JSONArray rows = new JSONArray();
        for (Object[] line : defaults) {
            rows.put(json("exerciseId", line[0], "count", line[1], "amount", line[2], "rest", line[3]));
        }
        return json("title", title, "description", description, "rows", rows);
    }

    static JSONObject json(Object... pairs) {
        JSONObject object = new JSONObject();
        try {
            for (int i = 0; i < pairs.length; i += 2) {
                object.put((String) pairs[i], pairs[i + 1]);
            }
        } catch (JSONException error) {
            throw new IllegalStateException(error);
        }
        return object;
    }

    static JSONObject copy(JSONObject source) {
        if (source == null) return null;
        try { return new JSONObject(source.toString()); }
        catch (JSONException error) { throw new IllegalStateException(error); }
    }
}
