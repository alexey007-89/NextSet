package app.nextset.gym;

enum MuscleGroup {
    ALL("Все группы мышц"), CHEST("Грудь"), BACK("Спина"), SHOULDERS("Плечи"),
    BICEPS("Бицепс"), TRICEPS("Трицепс"), FOREARMS("Предплечья"), LEGS("Ноги"),
    GLUTES("Ягодицы"), CORE("Корпус"), NECK("Шея");

    final String label;
    MuscleGroup(String label) { this.label = label; }

    private int bit() { return 1 << ordinal(); }

    boolean matches(int memberships) { return this == ALL || (memberships & bit()) != 0; }

    static int primary(String tag) {
        switch (tag) {
            case "chest": return CHEST.bit();
            case "middle back": case "lower back": case "lats": case "traps": return BACK.bit();
            case "shoulders": return SHOULDERS.bit();
            case "biceps": return BICEPS.bit();
            case "triceps": return TRICEPS.bit();
            case "forearms": return FOREARMS.bit();
            case "hamstrings": case "adductors": case "quadriceps": case "calves": case "abductors":
                return LEGS.bit();
            case "glutes": return GLUTES.bit();
            case "abdominals": return CORE.bit();
            case "neck": return NECK.bit();
            default: return 0;
        }
    }

    static int builtIn(String details) {
        int separator = details.indexOf(" · ");
        String primary = separator < 0 ? details : details.substring(0, separator);
        switch (primary) {
            case "Грудь": return CHEST.bit();
            case "Спина": return BACK.bit();
            case "Плечи": return SHOULDERS.bit();
            case "Бицепс": return BICEPS.bit();
            case "Трицепс": return TRICEPS.bit();
            case "Ноги": case "Икры": return LEGS.bit();
            case "Ягодицы": return GLUTES.bit();
            case "Корпус": return CORE.bit();
            case "Ноги и спина": return LEGS.bit() | BACK.bit();
            default: return 0;
        }
    }
}
