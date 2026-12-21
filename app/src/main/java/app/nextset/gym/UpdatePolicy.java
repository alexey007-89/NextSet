package app.nextset.gym;

final class UpdatePolicy {
    static final String PACKAGE = "app.nextset.gym";
    static final String CHANNEL = "stable";
    static final String MANIFEST = "https://raw.githubusercontent.com/alexey007-89/NextSet/updates/updates/stable.json";
    private static final String REPO = "https://github.com/alexey007-89/NextSet";
    private static final long DAILY = 24 * 60 * 60 * 1000L;

    static boolean due(long now, long lastAttempt) {
        return now > 0 && (lastAttempt <= 0 || (now >= lastAttempt && now - lastAttempt >= DAILY));
    }

    static boolean isNewer(String installedPackage, long installed, Object packageName, Object channel,
                           Object code, Object name, Object link) {
        if (!PACKAGE.equals(installedPackage) || !PACKAGE.equals(packageName) || !CHANNEL.equals(channel)
                || !(code instanceof Integer || code instanceof Long) || !(name instanceof String)
                || !(link instanceof String)) return false;
        long candidate = ((Number) code).longValue();
        String version = (String) name;
        if (candidate <= 0 || candidate > Integer.MAX_VALUE || candidate <= installed
                || !version.matches("[0-9]{1,6}\\.[0-9]{1,6}\\.[0-9]{1,6}")) return false;
        String url = (String) link;
        if (url.equals(REPO + "/releases/tag/v" + version)) return true;
        String prefix = REPO + "/blob/";
        String suffix = "/stable/NextSet-" + version + ".apk";
        return url.startsWith(prefix) && url.endsWith(suffix)
                && url.length() == prefix.length() + 40 + suffix.length()
                && url.substring(prefix.length(), prefix.length() + 40).matches("[a-f0-9]{40}");
    }

    private UpdatePolicy() {}
}
