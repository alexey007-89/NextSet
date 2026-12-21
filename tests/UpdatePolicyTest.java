package app.nextset.gym;

public class UpdatePolicyTest {
    private static final String PKG = "app.nextset.gym";
    private static final String REPO = "https://github.com/alexey007-89/NextSet";
    private static final String RELEASE = REPO + "/releases/tag/v0.8.1";
    private static int cases;

    private static void expect(boolean expected, boolean actual, String label) {
        cases++;
        if (expected != actual) throw new AssertionError(label);
    }

    private static boolean candidate(Object code, Object version, Object link) {
        return UpdatePolicy.isNewer(PKG, 8, PKG, "stable", code, version, link);
    }

    public static void main(String[] args) {
        expect(true, candidate(9, "0.8.1", RELEASE), "trusted release");
        expect(true, candidate(9L, "0.8.1", REPO
                + "/blob/0123456789abcdef0123456789abcdef01234567/stable/NextSet-0.8.1.apk"), "pinned stable artifact");
        expect(false, candidate(8, "0.8.1", RELEASE), "same code");
        expect(false, candidate(7, "0.8.1", RELEASE), "downgrade");
        expect(false, candidate(9.0, "0.8.1", RELEASE), "float code");
        expect(false, candidate("9", "0.8.1", RELEASE), "string code");
        expect(false, candidate(Long.MAX_VALUE, "0.8.1", RELEASE), "oversized code");
        expect(false, candidate(9, "0.8.1-rc", RELEASE), "unsupported version string");
        expect(false, candidate(9, "0.8.2", RELEASE), "version URL mismatch");
        expect(false, candidate(9, "0.8.1", null), "missing URL");
        expect(false, candidate(9, "0.8.1", RELEASE + "?download=1"), "query");
        expect(false, candidate(9, "0.8.1", RELEASE + "#assets"), "fragment");
        expect(false, candidate(9, "0.8.1", RELEASE.replace("https:", "http:")), "cleartext");
        expect(false, candidate(9, "0.8.1", RELEASE.replace("github.com", "github.com.evil.example")), "look-alike host");
        expect(false, candidate(9, "0.8.1", RELEASE.replace("/NextSet/", "/NextSetFake/")), "look-alike repo");
        expect(false, candidate(9, "0.8.1", REPO + "/blob/main/stable/NextSet-0.8.1.apk"), "mutable fallback artifact");
        expect(false, candidate(9, "0.8.1", REPO
                + "/blob/0123456789abcdef0123456789abcdef01234567/preview/NextSet-0.8.1.apk"), "preview fallback artifact");
        expect(false, UpdatePolicy.isNewer(PKG + ".preview", 8, PKG, "stable", 9, "0.8.1", RELEASE), "preview install");
        expect(false, UpdatePolicy.isNewer(PKG, 8, PKG + ".preview", "stable", 9, "0.8.1", RELEASE), "preview manifest");
        expect(false, UpdatePolicy.isNewer(PKG, 8, PKG, "preview", 9, "0.8.1", RELEASE), "preview channel");
        expect(true, UpdatePolicy.due(123, 0), "first check");
        expect(false, UpdatePolicy.due(123, 124), "clock rollback");
        expect(false, UpdatePolicy.due(86_400_099L, 100), "one millisecond before 24h");
        expect(true, UpdatePolicy.due(86_400_100L, 100), "at 24h");
        System.out.println("UpdatePolicy: " + cases + " cases passed");
    }
}
