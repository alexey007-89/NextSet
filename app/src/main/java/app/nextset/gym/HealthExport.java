package app.nextset.gym;

import android.content.Context;
import android.health.connect.HealthConnectManager;
import android.health.connect.HealthConnectException;
import android.health.connect.InsertRecordsResponse;
import android.health.connect.datatypes.ExerciseSessionRecord;
import android.health.connect.datatypes.ExerciseSessionType;
import android.health.connect.datatypes.Metadata;
import android.os.OutcomeReceiver;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Collections;

final class HealthExport {
    static final String WRITE_EXERCISE = "android.permission.health.WRITE_EXERCISE";

    interface Result {
        void complete(String error);
    }

    // Only call on Android 14 and later.
    static void write(Context context, String id, String title, long started, long finished, Result result) {
        HealthConnectManager manager = context.getSystemService(HealthConnectManager.class);
        if (manager == null) {
            result.complete("Health Connect недоступен. Проверь обновления системы.");
            return;
        }
        if (started <= 0 || finished < started) {
            result.complete("В этой тренировке указаны некорректные дата или время.");
            return;
        }
        Instant start = Instant.ofEpochMilli(started);
        Instant end = Instant.ofEpochMilli(Math.max(finished, started + 1));
        ZoneId zone = ZoneId.systemDefault();
        Metadata metadata = new Metadata.Builder()
                .setClientRecordId(id)
                .setClientRecordVersion(1)
                .setRecordingMethod(Metadata.RECORDING_METHOD_MANUAL_ENTRY)
                .build();
        ExerciseSessionRecord workout = new ExerciseSessionRecord.Builder(metadata, start, end,
                ExerciseSessionType.EXERCISE_SESSION_TYPE_STRENGTH_TRAINING)
                .setTitle(title)
                .setStartZoneOffset(zone.getRules().getOffset(start))
                .setEndZoneOffset(zone.getRules().getOffset(end))
                .build();
        try {
            manager.insertRecords(Collections.singletonList(workout), context.getMainExecutor(),
                    new OutcomeReceiver<InsertRecordsResponse, HealthConnectException>() {
                        @Override public void onResult(InsertRecordsResponse response) {
                            result.complete(null);
                        }

                        @Override public void onError(HealthConnectException error) {
                            if (error.getErrorCode() == HealthConnectException.ERROR_SECURITY) {
                                result.complete("Разреши Next Set записывать тренировки в Health Connect.");
                            } else {
                                result.complete("Запись в Health Connect не удалась. Код "
                                        + error.getErrorCode() + ". Можно повторить.");
                            }
                        }
                    });
        } catch (SecurityException error) {
            result.complete("Разреши Next Set записывать тренировки в Health Connect.");
        } catch (IllegalArgumentException | IllegalStateException error) {
            result.complete("Health Connect не принял запись. Проверь дату тренировки и повтори.");
        }
    }

    private HealthExport() {}
}

