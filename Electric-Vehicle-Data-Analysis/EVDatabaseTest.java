import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** Self-contained tests; run with 'java EVDatabaseTest [path-to-CSV]'. */
public final class EVDatabaseTest {
    private static int passed = 0;
    private EVDatabaseTest() { }

    private static void check(boolean condition, String description) {
        if (!condition) { throw new AssertionError("FAILED: " + description); }
        passed++;
        System.out.println("PASS: " + description);
    }

    public static void main(String[] args) throws IOException {
        Path realCsv = Path.of(args.length > 0 ? args[0] : "CS 508 Project Two Data Set.csv");
        EVDatabase database = new EVDatabase();
        long start = System.nanoTime();
        database.loadCSV(realCsv);
        long loadNanos = System.nanoTime() - start;
        check(database.size() == 24449, "Real CSV row count is 24,449");
        List<EVRecord> wa = database.searchByState(" wa ");
        check(wa.size() == 7410, "Case-insensitive WA search returns 7,410 records");
        check(wa.stream().allMatch(r -> r.getState().equals("WA")), "WA search contains only WA records");
        check(database.searchByState("ZZ").isEmpty(), "Unknown state returns no records");
        check(database.searchByState("").isEmpty(), "Blank state returns no records");
        check(database.searchByState(null).isEmpty(), "Null state returns no records");

        EVDatabase.Statistics summary = database.calculateStatistics();
        check(summary.getTotalEVs() == 7974224L, "Total BEVs + PHEVs is 7,974,224");
        check(Math.abs(summary.getAveragePercentEV() - 4.40546239109984) < 0.000001,
              "Mean EV percent matches independent CSV calculation");
        check("PR".equals(summary.getHighestState()), "Highest aggregate EV percentage state is PR");
        check(Math.abs(summary.getHighestStatePercentEV() - 40.70796460176991) < 0.000001,
              "PR aggregate EV percentage matches independent calculation");

        start = System.nanoTime();
        database.sortByPercentEV();
        long sortNanos = System.nanoTime() - start;
        List<EVRecord> sorted = database.getRecords();
        for (int i = 1; i < sorted.size(); i++) {
            if (sorted.get(i - 1).getPercentEV() < sorted.get(i).getPercentEV()) {
                throw new AssertionError("Not sorted at position " + i);
            }
        }
        check(true, "All records sorted in descending EV percent order");
        List<EVRecord> sortedWA = database.searchByState("WA");
        for (int i = 1; i < sortedWA.size(); i++) {
            if (sortedWA.get(i - 1).getPercentEV() < sortedWA.get(i).getPercentEV()) {
                throw new AssertionError("WA index did not reflect sort");
            }
        }
        check(true, "State index reflects sorted master ordering");
        check(database.calculateStatistics().getTotalEVs() == summary.getTotalEVs(),
              "Sorting does not alter statistics");

        // Small edge-case data set: CSV quoting, empty state, ties, zero vehicles.
        Path temp = Files.createTempFile("cs508-ev-test", ".csv");
        try {
            String header = "Date,County,State,Vehicle Primary Use,Battery Electric Vehicles (BEVs)," +
                "Plug-In Hybrid Electric Vehicles (PHEVs),Electric Vehicle (EV) Total," +
                "Non-Electric Vehicle Total,Total Vehicles,Percent Electric Vehicles\n";
            String small = "2026-01-01,\"Test, County\",WA,Passenger,1,1,2,8,10,20.00\n" +
                "2026-01-02,Other,CA,Truck,0,0,0,0,0,0.00\n" +
                "2026-01-03,Unknown,,Passenger,1,0,1,0,1,100.00\n";
            Files.writeString(temp, header + small, StandardCharsets.UTF_8);
            EVDatabase tiny = new EVDatabase();
            tiny.loadCSV(temp);
            check(tiny.size() == 3, "Small CSV loads three rows");
            check("Test, County".equals(tiny.searchByState("WA").get(0).getCounty()),
                  "Quoted county containing comma parses correctly");
            check(tiny.searchByState("CA").size() == 1, "Zero-vehicle record remains searchable");
            check(tiny.calculateStatistics().getTotalEVs() == 3, "Unspecified state included in overall EV count");
            check("WA".equals(tiny.calculateStatistics().getHighestState()),
                  "Unspecified state and zero-denominator state excluded from highest-state selection");
            tiny.sortByPercentEV();
            check(tiny.getRecords().get(0).getPercentEV() == 100.0,
                  "Small CSV sorts in descending order");
        } finally {
            Files.deleteIfExists(temp);
        }
        System.out.printf("%nAll %d checks passed.%n", passed);
        System.out.printf("Observed real-data load: %.3f ms; sort: %.3f ms (single JVM run).%n",
                loadNanos / 1_000_000.0, sortNanos / 1_000_000.0);
    }
}
