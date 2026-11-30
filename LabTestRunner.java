import java.util.Map;

public class LabTestRunner {

    private static int passed = 0;
    private static int failed = 0;

    public static void main(String[] args) {
        boolean assertionsEnabled = false;
        assert assertionsEnabled = true;
        if (!assertionsEnabled) {
            System.out.println("Assertions are disabled; run with -ea");
            System.exit(2);
        }

        run("empty map", LabTestRunner::testEmptyMap);
        run("duplicate key", LabTestRunner::testDuplicateKey);
        run("missing key", LabTestRunner::testMissingKey);
        run("record update", LabTestRunner::testRecordUpdate);
        run("removal", LabTestRunner::testRemoval);
        run("repeated characters", LabTestRunner::testRepeatedCharacters);

        System.out.println();
        System.out.println("Passed: " + passed + ", Failed: " + failed);
        if (failed > 0) {
            System.exit(1);
        }
    }

    private static void run(String name, Runnable test) {
        try {
            test.run();
            passed++;
            System.out.println("PASS " + name);
        } catch (Throwable failure) {
            failed++;
            System.out.println("FAIL " + name + ": " + failure);
        }
    }

    private static void testEmptyMap() {
        StudentDirectory directory = new StudentDirectory();
        assert directory.isEmpty() : "new directory should be empty";
        assert directory.size() == 0 : "new directory size should be 0";
        assert directory.get("S001") == null : "missing key should return null";
        assert directory.snapshot().isEmpty() : "empty directory snapshot should be empty";
        assert !directory.remove("S001") : "removing from an empty directory should be false";
    }

    private static void testDuplicateKey() {
        StudentDirectory directory = new StudentDirectory();
        Student first = new Student("S001", "Ada", 90);
        Student duplicate = new Student("S001", "Grace", 95);

        assert directory.add(first) : "first add should succeed";
        assert !directory.add(duplicate) : "duplicate add should be rejected";
        assert directory.size() == 1 : "duplicate add must not increase size";

        Student stored = directory.get("S001");
        assert stored != null : "original record should still be present";
        assert "Ada".equals(stored.getName()) : "duplicate add must not overwrite the original record";
    }

    private static void testMissingKey() {
        StudentDirectory directory = new StudentDirectory();
        assert directory.add(new Student("S001", "Ada", 90)) : "setup add should succeed";

        assert directory.get("S404") == null : "missing get should return null";
        assert !directory.update("S404", new Student("S404", "Ghost", 50)) : "missing update should return false";
        assert !directory.remove("S404") : "missing remove should return false";
        assert directory.size() == 1 : "missing-key operations must not change size";
        assert directory.get("S001") != null : "existing record should survive missing-key operations";
    }

    private static void testRecordUpdate() {
        StudentDirectory directory = new StudentDirectory();
        assert directory.add(new Student("S001", "Ada", 90)) : "setup add should succeed";

        Student updated = new Student("S001", "Ada Lovelace", 100);
        assert directory.update("S001", updated) : "updating an existing record should return true";

        Student stored = directory.get("S001");
        assert stored != null : "updated record should still be present";
        assert "Ada Lovelace".equals(stored.getName()) : "update should replace the name";
        assert stored.getGrade() == 100 : "update should replace the grade";
        assert directory.size() == 1 : "update must not change size";
    }

    private static void testRemoval() {
        StudentDirectory directory = new StudentDirectory();
        assert directory.add(new Student("S001", "Ada", 90)) : "setup add S001 should succeed";
        assert directory.add(new Student("S002", "Grace", 95)) : "setup add S002 should succeed";
        assert directory.add(new Student("S003", "Alan", 85)) : "setup add S003 should succeed";

        assert directory.remove("S002") : "removing an existing record should return true";
        assert directory.get("S002") == null : "removed record should no longer be retrievable";
        assert directory.size() == 2 : "removal should decrease size by one";
        assert !directory.remove("S002") : "removing the same record twice should return false";
        assert directory.get("S001") != null : "removal must not affect other records";
        assert directory.get("S003") != null : "removal must not affect other records";
    }

    private static void testRepeatedCharacters() {
        Map<Character, Integer> frequency = StudentDirectory.characterFrequency("aabbccdda");

        assert frequency.get('a') != null && frequency.get('a') == 3 : "a should appear 3 times";
        assert frequency.get('b') != null && frequency.get('b') == 2 : "b should appear 2 times";
        assert frequency.get('c') != null && frequency.get('c') == 2 : "c should appear 2 times";
        assert frequency.get('d') != null && frequency.get('d') == 2 : "d should appear 2 times";
        assert frequency.size() == 4 : "only four distinct characters should be counted";

        Map<Character, Integer> single = StudentDirectory.characterFrequency("aaa");
        assert single.get('a') != null && single.get('a') == 3 : "aaa should count a three times";
        assert StudentDirectory.characterFrequency("").isEmpty() : "empty text should produce an empty count";
    }
}
