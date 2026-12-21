package app.nextset.gym;

import android.content.Context;
import org.json.JSONArray;
import org.json.JSONObject;
import org.json.JSONException;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

final class Catalog {
    static final String[][] EXERCISES = {
        {"Жим штанги лёжа", "Грудь · штанга", "кг с грифом", "Упрись стопами в пол, сведи лопатки. Плавно опусти гриф к нижней части груди и выжми вверх.", "builtin:0"},
        {"Жим гантелей на наклонной", "Грудь · гантели", "кг на гантель", "Прижми верх спины к скамье. Опусти гантели по сторонам груди до комфортной глубины и выжми вверх.", "builtin:1"},
        {"Сведение рук", "Грудь · тренажёр", "кг на тренажёре", "Настрой рукояти на высоту груди. Сведи руки перед собой и плавно верни, сохраняя лёгкий сгиб локтей.", "builtin:2"},
        {"Тяга верхнего блока", "Спина · блок", "кг на стеке", "Зафиксируй бёдра под валиком. Потяни рукоять к верхней части груди, направляя локти вниз.", "builtin:3"},
        {"Горизонтальная тяга", "Спина · блок", "кг на стеке", "Упрись ногами и удерживай корпус. Потяни рукоять к нижним рёбрам, затем плавно выпрями руки.", "builtin:4"},
        {"Тяга гантели одной рукой", "Спина · гантель", "кг на гантель", "Обопрись свободной рукой о скамью. Веди локоть к тазу, сохраняя положение корпуса.", "builtin:5"},
        {"Присед со штангой", "Ноги · штанга", "кг с грифом", "Держи стопы на полу. Сгибай колени и тазобедренные суставы одновременно. Поднимись из контролируемой глубины.", "builtin:6"},
        {"Жим ногами", "Ноги · тренажёр", "кг на тренажёре", "Прижми таз и спину к опоре. Опускай платформу до глубины, на которой таз остаётся на сиденье.", "builtin:7"},
        {"Румынская тяга", "Ноги · штанга", "кг с грифом", "Слегка согни колени и отведи таз назад. Веди гриф вдоль ног, затем вернись в стойку, разгибая таз.", "builtin:8"},
        {"Сгибание ног сидя", "Ноги · тренажёр", "кг на тренажёре", "Совмести колено с осью тренажёра и зафиксируй бёдра. Согни ноги, затем плавно верни валик.", "builtin:9"},
        {"Разгибание ног сидя", "Ноги · тренажёр", "кг на тренажёре", "Совмести колено с осью тренажёра. Плавно выпрями ноги и опусти валик чуть выше голеностопа.", "builtin:10"},
        {"Жим гантелей сидя", "Плечи · гантели", "кг на гантель", "Упрись стопами в пол и держи корпус устойчиво. Выжми гантели от уровня плеч вверх и плавно опусти.", "builtin:11"},
        {"Подъём гантелей в стороны", "Плечи · гантели", "кг на гантель", "Слегка согни локти. Подними руки примерно до уровня плеч и плавно опусти, удерживая корпус.", "builtin:12"},
        {"Сгибание рук с гантелями", "Бицепс · гантели", "кг на гантель", "Держи локти около корпуса. Согни руки и плавно опусти гантели, сохраняя положение плеч.", "builtin:13"},
        {"Разгибание рук на блоке", "Трицепс · блок", "кг на стеке", "Держи локти у корпуса. Опусти рукоять разгибанием рук и плавно верни.", "builtin:14"},
        {"Планка на предплечьях", "Корпус · собственный вес", "", "Поставь локти под плечи. Удерживай корпус и таз в одной линии, дыши ровно.", "builtin:15"},

        {"Жим в тренажёре", "Грудь · тренажёр", "кг на тренажёре", "Установи рукояти на высоту груди. Прижми спину к опоре, выжми рукояти вперёд и плавно верни.", "builtin:16"},
        {"Жим гантелей лёжа", "Грудь · гантели", "кг на гантель", "Упрись стопами в пол. Опусти гантели по сторонам груди, затем выжми вверх.", "builtin:17"},
        {"Кроссовер", "Грудь · блок", "кг на стеке", "Сделай шаг вперёд. Слегка согни локти и сведи рукояти перед грудью по дуге.", "builtin:18"},
        {"Отжимания", "Грудь · собственный вес", "—", "Поставь ладони чуть шире плеч. Опусти грудь, удерживая корпус прямым, и оттолкнись.", "builtin:19"},
        {"Подтягивания", "Спина · турник", "—", "Начни с прямых рук. Веди локти вниз, подними подбородок над перекладиной и опустись без раскачки.", "builtin:20"},
        {"Тяга штанги в наклоне", "Спина · штанга", "кг с грифом", "Отведи таз назад и удерживай угол корпуса. Веди гриф к нижним рёбрам.", "builtin:21"},
        {"Тяга гантелей с опорой грудью", "Спина · гантели", "кг на гантель", "Обопрись грудью о наклонную скамью. Подтяни гантели к бокам и плавно выпрями руки.", "builtin:22"},
        {"Тяга верхнего блока узким хватом", "Спина · блок", "кг на стеке", "Зафиксируй бёдра. Потяни рукоять к верхней части груди, ведя локти вдоль корпуса.", "builtin:23"},
        {"Тяга прямыми руками", "Спина · блок", "кг на стеке", "Слегка согни локти и сохрани этот угол. Опусти рукоять по дуге к бёдрам.", "builtin:24"},
        {"Тяга каната к лицу", "Плечи · блок", "кг на стеке", "Установи блок примерно на высоту лица. Потяни концы каната к вискам, разводя локти.", "builtin:25"},
        {"Обратное разведение в тренажёре", "Плечи · тренажёр", "кг на тренажёре", "Прижми грудь к опоре. Разведи руки назад с небольшим сгибом локтей.", "builtin:26"},
        {"Жим штанги стоя", "Плечи · штанга", "кг с грифом", "Начни с грифа у ключиц. Подними его над головой, удерживая рёбра и таз устойчиво.", "builtin:27"},
        {"Подъём рук в стороны на блоке", "Плечи · блок", "кг на стеке", "Возьми нижнюю рукоять. Подними руку в сторону примерно до плеча, удерживая корпус.", "builtin:28"},
        {"Присед с гантелью у груди", "Ноги · гантель", "кг на гантель", "Удерживай гантель близко к груди. Сгибай колени и отводи таз, сохраняя опору на стопы.", "builtin:29"},
        {"Гакк-присед", "Ноги · тренажёр", "кг на тренажёре", "Упрись спиной и плечами в подушки. Опустись контролируемо и выпрями ноги.", "builtin:30"},
        {"Болгарский сплит-присед", "Ноги · гантели", "кг на гантель", "Поставь заднюю стопу на скамью. Согни переднюю ногу, затем поднимись с опорой на неё. Считай повторы на сторону.", "builtin:31"},
        {"Обратный выпад", "Ноги · гантели", "кг на гантель", "Отступи назад и согни обе ноги. Вернись в стойку через переднюю стопу. Считай повторы на сторону.", "builtin:32"},
        {"Становая тяга", "Ноги и спина · штанга", "кг с грифом", "Подведи гриф к голеням, напряги корпус и встань, ведя гриф близко к ногам. Опусти его контролируемо.", "builtin:33"},
        {"Румынская тяга с гантелями", "Ноги · гантели", "кг на гантель", "Отведи таз назад при слегка согнутых коленях. Веди гантели вдоль ног и выпрямись за счёт движения таза.", "builtin:34"},
        {"Ягодичный мост со штангой", "Ягодицы · штанга", "кг с грифом", "Обопрись верхом спины о скамью. Подними таз, удерживая рёбра над тазом, и плавно опусти.", "builtin:35"},
        {"Сгибание ног лёжа", "Ноги · тренажёр", "кг на тренажёре", "Совмести колени с осью тренажёра. Согни ноги и плавно опусти валик, удерживая таз на опоре.", "builtin:36"},
        {"Подъём на носки стоя", "Икры · тренажёр", "кг на тренажёре", "Поставь переднюю часть стоп на платформу. Поднимись на носки и медленно опусти пятки.", "builtin:37"},
        {"Подъём на носки сидя", "Икры · тренажёр", "кг на тренажёре", "Установи валик над коленями. Подними пятки за счёт движения в голеностопе и плавно опусти.", "builtin:38"},
        {"Молотковые сгибания", "Бицепс · гантели", "кг на гантель", "Разверни ладони друг к другу. Сгибай локти, удерживая плечи у корпуса.", "builtin:39"},
        {"Сгибание рук со штангой", "Бицепс · штанга", "кг с грифом", "Удерживай локти близко к туловищу. Подними гриф сгибанием рук и плавно опусти.", "builtin:40"},
        {"Сгибание рук на блоке", "Бицепс · блок", "кг на стеке", "Возьми нижнюю рукоять. Согни руки, удерживая локти у корпуса, затем выпрями.", "builtin:41"},
        {"Разгибание рук над головой", "Трицепс · блок", "кг на стеке", "Встань спиной к блоку и подними локти. Выпрями руки и плавно верни канат за голову.", "builtin:42"},
        {"Французский жим лёжа", "Трицепс · штанга", "кг с грифом", "Держи плечи устойчиво. Согни локти, опуская гриф за голову, и плавно выпрями руки.", "builtin:43"},
        {"Жим узким хватом", "Трицепс · штанга", "кг с грифом", "Возьми гриф хватом примерно на ширине плеч. Опусти к нижней части груди и выжми вверх.", "builtin:44"},
        {"Скручивания на блоке", "Корпус · блок", "кг на стеке", "Встань на колени, удерживая канат у головы. Подведи рёбра к тазу, затем плавно разогнись.", "builtin:45"},
        {"Подъём коленей в висе", "Корпус · турник", "—", "Подними колени, слегка подкручивая таз. Плавно опусти ноги, сохраняя контроль.", "builtin:46"},
        {"Разгибание корпуса на скамье", "Корпус · собственный вес", "—", "Установи опору под тазовыми костями. Наклонись за счёт таза и поднимись до прямой линии корпуса.", "builtin:47"},
        {"Скручивания лёжа", "Корпус · собственный вес", "—", "Согни ноги и поставь стопы на пол. Подними лопатки, направляя рёбра к тазу, затем опустись.", "builtin:48"},
    };

    private final JSONArray imported;
    private final String[][] entries;
    private final String[] ids;
    private final int[] primaryGroups;
    private final Map<String, Integer> indices = new HashMap<>();
    private static final String[] UNKNOWN = {"Неизвестное упражнение", "Нет в каталоге", "—", ""};
    static final String DEFAULT_EXERCISE = "builtin:0";

    Catalog(Context context) {
        try (InputStream input = context.getAssets().open("free-exercise-db.json");
             ByteArrayOutputStream contents = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[8192];
            int read;
            while ((read = input.read(buffer)) != -1) contents.write(buffer, 0, read);
            imported = new JSONArray(new String(contents.toByteArray(), StandardCharsets.UTF_8));
        } catch (IOException | JSONException error) {
            throw new IllegalStateException("Unable to load the bundled exercise database", error);
        }
        entries = new String[EXERCISES.length + imported.length()][];
        System.arraycopy(EXERCISES, 0, entries, 0, EXERCISES.length);
        ids = new String[entries.length];
        primaryGroups = new int[entries.length];
        for (int i = 0; i < entries.length; i++) {
            if (i < EXERCISES.length) {
                ids[i] = EXERCISES[i][4];
                primaryGroups[i] = MuscleGroup.builtIn(entries[i][1]);
            } else {
                entries[i] = importedExercise(i);
                String sourceId = entry(i).optString("id");
                if (sourceId.isEmpty()) throw new IllegalStateException("Exercise is missing its source ID");
                ids[i] = "free:" + sourceId;
                JSONArray primary = entry(i).optJSONArray("primaryMuscles");
                if (primary != null) {
                    for (int j = 0; j < primary.length(); j++) {
                        primaryGroups[i] |= MuscleGroup.primary(primary.optString(j));
                    }
                }
            }
            if (indices.put(ids[i], i) != null) {
                throw new IllegalStateException("Duplicate exercise ID: " + ids[i]);
            }
        }
    }

    int size() { return entries.length; }

    boolean matchesMuscle(int index, MuscleGroup group) { return group.matches(primaryGroups[index]); }

    String idAt(int index) { return ids[index]; }

    boolean contains(String id) { return indices.containsKey(id); }

    boolean isImported(String id) {
        Integer index = indices.get(id);
        return index != null && isImported(index);
    }

    private boolean isImported(int index) { return index >= EXERCISES.length; }

    private JSONObject entry(int index) { return imported.optJSONObject(index - EXERCISES.length); }

    String[] exercise(String id) {
        Integer index = indices.get(id);
        return index == null ? UNKNOWN : entries[index];
    }

    private String[] importedExercise(int index) {
        JSONObject record = entry(index);
        String category = record.optString("category");
        String equipment = record.isNull("equipment") ? "" : record.optString("equipment");
        String details = join(record.optJSONArray("primaryMuscles"), ", ");
        if (!equipment.isEmpty()) details += " · " + equipment;
        if (!category.isEmpty()) details += " · " + category;
        return new String[] {record.optString("name"), details,
                loadLabel(category, equipment), join(record.optJSONArray("instructions"), "\n\n")};
    }

    String photo(String id) {
        Integer index = indices.get(id);
        if (index == null || !isImported(index)) return "";
        JSONArray images = entry(index).optJSONArray("images");
        return images == null ? "" : images.optString(0);
    }

    private static String loadLabel(String category, String equipment) {
        if (category.equals("stretching") || category.equals("cardio")) return "";
        switch (equipment) {
            case "barbell":
            case "e-z curl bar": return "кг с грифом";
            case "cable": return "кг на стеке";
            case "dumbbell": return "кг на гантель";
            case "kettlebells": return "кг на гирю";
            case "machine": return "кг на тренажёре";
            case "body only":
            case "bands":
            case "exercise ball":
            case "foam roll": return "—";
            default: return "кг";
        }
    }

    private static String join(JSONArray values, String separator) {
        if (values == null) return "";
        StringBuilder text = new StringBuilder();
        for (int i = 0; i < values.length(); i++) {
            if (i != 0) text.append(separator);
            text.append(values.optString(i));
        }
        return text.toString();
    }
}

