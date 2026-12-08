import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Scanner;

/** Interactive console entry point. */
public final class Main {
    private Main() { }

    public static void main(String[] args) {
        Path csvPath = Path.of(args.length > 0 ? args[0] : "CS 508 Project Two Data Set.csv");
        EVDatabase database = new EVDatabase();
        try {
            long start = System.nanoTime();
            database.loadCSV(csvPath);
            long elapsed = System.nanoTime() - start;
            System.out.printf("Loaded %,d records from %s in %.3f ms.%n",
                    database.size(), csvPath, elapsed / 1_000_000.0);
        } catch (IOException e) {
            System.err.println("Could not load CSV: " + e.getMessage());
            System.err.println("Usage: java Main [path-to-CSV]");
            return;
        }
        try (Scanner scanner = new Scanner(System.in)) {
            boolean running = true;
            while (running) {
                System.out.println("\nEV Registration Database");
                System.out.println("1. Search records by state");
                System.out.println("2. Sort records by EV percentage (descending)");
                System.out.println("3. Generate summary statistics");
                System.out.println("4. Display first 10 records");
                System.out.println("0. Exit");
                System.out.print("Choose an option: ");
                if (!scanner.hasNextLine()) { break; }
                String choice = scanner.nextLine().trim();
                switch (choice) {
                    case "1":
                        System.out.print("Enter a state abbreviation (example: WA): ");
                        if (!scanner.hasNextLine()) { running = false; break; }
                        String state = scanner.nextLine();
                        long searchStart = System.nanoTime();
                        List<EVRecord> matches = database.searchByState(state);
                        double searchMs = (System.nanoTime() - searchStart) / 1_000_000.0;
                        System.out.printf("Found %,d record(s) for %s (%.3f ms).%n",
                                matches.size(), state.trim().toUpperCase(java.util.Locale.ROOT), searchMs);
                        for (int i = 0; i < Math.min(matches.size(), 10); i++) {
                            System.out.println(matches.get(i));
                        }
                        if (matches.size() > 10) { System.out.println("Showing first 10 matches."); }
                        break;
                    case "2":
                        long sortStart = System.nanoTime();
                        database.sortByPercentEV();
                        System.out.printf("Records sorted in %.3f ms.%n",
                                (System.nanoTime() - sortStart) / 1_000_000.0);
                        break;
                    case "3":
                        long statsStart = System.nanoTime();
                        database.generateStatistics();
                        System.out.printf("Statistics generated in %.3f ms.%n",
                                (System.nanoTime() - statsStart) / 1_000_000.0);
                        break;
                    case "4":
                        for (int i = 0; i < Math.min(10, database.size()); i++) {
                            System.out.println(database.getRecords().get(i));
                        }
                        break;
                    case "0":
                        running = false;
                        System.out.println("Goodbye!");
                        break;
                    default:
                        System.out.println("Invalid option. Select 0, 1, 2, 3, or 4.");
                }
            }
        }
    }
}
