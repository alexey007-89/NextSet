package app.nextset.gym;

public final class MuscleGroupTest {
    private static void check(boolean condition, String detail) {
        if (!condition) throw new AssertionError(detail);
    }

    public static void main(String[] args) {
        String[] tags = {"abdominals", "hamstrings", "adductors", "quadriceps", "biceps",
                "shoulders", "chest", "middle back", "calves", "glutes", "lower back", "lats",
                "triceps", "traps", "forearms", "neck", "abductors"};
        MuscleGroup[] expected = {MuscleGroup.CORE, MuscleGroup.LEGS, MuscleGroup.LEGS, MuscleGroup.LEGS,
                MuscleGroup.BICEPS, MuscleGroup.SHOULDERS, MuscleGroup.CHEST, MuscleGroup.BACK,
                MuscleGroup.LEGS, MuscleGroup.GLUTES, MuscleGroup.BACK, MuscleGroup.BACK,
                MuscleGroup.TRICEPS, MuscleGroup.BACK, MuscleGroup.FOREARMS, MuscleGroup.NECK, MuscleGroup.LEGS};
        for (int i = 0; i < tags.length; i++) {
            for (MuscleGroup group : MuscleGroup.values()) {
                check(group.matches(MuscleGroup.primary(tags[i])) == (group == MuscleGroup.ALL || group == expected[i]),
                        "Unexpected category " + group + " for " + tags[i]);
            }
        }

        // Kettlebell_Halo_With_Overhead_Extension declares both as primary.
        int halo = MuscleGroup.primary("shoulders") | MuscleGroup.primary("triceps");
        check(MuscleGroup.SHOULDERS.matches(halo) && MuscleGroup.TRICEPS.matches(halo), "both primary tags match");
        check(!MuscleGroup.BICEPS.matches(halo), "unrelated group must not match");

        int deadlift = MuscleGroup.builtIn("Ноги и спина · штанга");
        check(MuscleGroup.LEGS.matches(deadlift) && MuscleGroup.BACK.matches(deadlift), "built-in two groups");
        check(!MuscleGroup.SHOULDERS.matches(deadlift), "don't infer a group from equipment");
        check(MuscleGroup.LEGS.matches(MuscleGroup.builtIn("Икры · тренажёр")), "calves remain in legs");
        check(MuscleGroup.GLUTES.matches(MuscleGroup.builtIn("Ягодицы · штанга")), "glutes group");
        check(MuscleGroup.ALL.matches(MuscleGroup.primary("future unknown tag")), "unknown kept in All");
        check(!MuscleGroup.CHEST.matches(MuscleGroup.primary("future unknown tag")), "unknown not reassigned");
        for (String details : args) {
            check(MuscleGroup.builtIn(details) != 0, "unmapped built-in muscle label: " + details);
        }
        check(args.length == 49, "expected every shipped built-in");
        System.out.println("MuscleGroup checks passed: 17 imported primary tags, all 49 built-ins, and multi-primary membership");
    }
}
