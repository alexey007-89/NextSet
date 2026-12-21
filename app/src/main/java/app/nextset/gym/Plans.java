package app.nextset.gym;

import org.json.JSONArray;
import org.json.JSONObject;
import org.json.JSONException;

final class Plans {
    static JSONArray builtIn() {
        JSONArray plans = new JSONArray();
        plans.put(plan("Всё тело A", "Базовые движения со штангой и блоком", new int[][] {
            {6, 3, 8, 120}, {0, 3, 8, 120}, {3, 3, 10, 90}, {8, 2, 10, 120}, {15, 2, 30, 60}
        }));
        plans.put(plan("Всё тело B", "Тренажёры и гантели", new int[][] {
            {7, 3, 10, 120}, {1, 3, 10, 90}, {4, 3, 10, 90}, {9, 2, 12, 75}, {12, 2, 12, 60}
        }));
        plans.put(plan("Всё тело · тренажёры", "Пять упражнений на основных тренажёрах", new int[][] {
            {7, 3, 10, 120}, {16, 3, 10, 90}, {3, 3, 10, 90}, {9, 2, 12, 75}, {37, 2, 12, 60}
        }));
        plans.put(plan("Верх тела A", "Горизонтальные жимы и тяги", new int[][] {
            {0, 3, 8, 120}, {4, 3, 10, 90}, {11, 3, 10, 90}, {3, 3, 10, 90}, {13, 2, 12, 60}
        }));
        plans.put(plan("Верх тела B", "Наклонный жим, спина и плечи", new int[][] {
            {1, 3, 10, 90}, {22, 3, 10, 90}, {23, 3, 10, 90}, {12, 2, 12, 60}, {14, 2, 12, 60}
        }));
        plans.put(plan("Низ тела A", "Присед и задняя поверхность бедра", new int[][] {
            {6, 3, 8, 150}, {8, 3, 8, 120}, {10, 2, 12, 75}, {37, 3, 12, 60}
        }));
        plans.put(plan("Низ тела B", "Жим ногами, ягодицы и икры", new int[][] {
            {7, 3, 10, 120}, {35, 3, 10, 120}, {36, 2, 12, 75}, {38, 3, 12, 60}
        }));
        plans.put(plan("Грудь, плечи и трицепс", "Жимовой день", new int[][] {
            {0, 3, 8, 120}, {1, 3, 10, 90}, {11, 3, 10, 90}, {12, 2, 12, 60}, {14, 2, 12, 60}
        }));
        plans.put(plan("Спина и бицепс", "Тяговый день", new int[][] {
            {3, 3, 10, 90}, {21, 3, 8, 120}, {5, 2, 10, 90}, {25, 2, 12, 60}, {39, 2, 12, 60}
        }));
        plans.put(plan("Ноги и корпус", "Тренажёры, выпады и планка", new int[][] {
            {7, 3, 10, 120}, {32, 2, 10, 90}, {9, 3, 12, 75}, {37, 2, 12, 60}, {15, 2, 30, 60}
        }));
        plans.put(plan("Всё тело · гантели", "Вариант со скамьёй и гантелями", new int[][] {
            {29, 3, 10, 90}, {17, 3, 10, 90}, {5, 3, 10, 90}, {34, 3, 10, 90}, {12, 2, 12, 60}
        }));
        plans.put(plan("Короткая тренировка", "Четыре основных движения", new int[][] {
            {7, 2, 10, 90}, {16, 2, 10, 90}, {4, 2, 10, 90}, {15, 2, 30, 60}
        }));
        return plans;
    }

    private static JSONObject plan(String title, String description, int[][] defaults) {
        JSONArray rows = new JSONArray();
        for (int[] line : defaults) {
            rows.put(json("exercise", line[0], "count", line[1], "amount", line[2], "rest", line[3]));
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
