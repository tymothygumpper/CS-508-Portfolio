import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Stores EV records, maintains a state index, and runs analysis operations. */
public final class EVDatabase {
    private final ArrayList<EVRecord> records = new ArrayList<>();
    private final Map<String, List<EVRecord>> recordsByState = new HashMap<>();

    /** Load the supplied ten-column CSV, replacing any previously loaded data. */
    public void loadCSV(Path csvPath) throws IOException {
        ArrayList<EVRecord> loaded = new ArrayList<>();
        try (BufferedReader reader = Files.newBufferedReader(csvPath, StandardCharsets.UTF_8)) {
            String header = reader.readLine();
            if (header == null) {
                throw new IOException("CSV file is empty: " + csvPath);
            }
            String[] expected = {"Date", "County", "State", "Vehicle Primary Use",
                "Battery Electric Vehicles (BEVs)", "Plug-In Hybrid Electric Vehicles (PHEVs)",
                "Electric Vehicle (EV) Total", "Non-Electric Vehicle Total",
                "Total Vehicles", "Percent Electric Vehicles"};
            List<String> actualHeader = parseCSVRow(header.replace("\uFEFF", ""));
            if (actualHeader.size() != expected.length) {
                throw new IOException("Unexpected CSV header column count.");
            }
            for (int i = 0; i < expected.length; i++) {
                if (!expected[i].equals(actualHeader.get(i).trim())) {
                    throw new IOException("Unexpected CSV column " + (i + 1) + ": " + actualHeader.get(i));
                }
            }
            String line;
            int lineNumber = 1;
            while ((line = reader.readLine()) != null) {
                lineNumber++;
                if (line.isBlank()) { continue; }
                List<String> fields = parseCSVRow(line);
                if (fields.size() != 10) {
                    throw new IOException("Line " + lineNumber + " has " + fields.size() + " columns instead of 10.");
                }
                try {
                    loaded.add(new EVRecord(
                        fields.get(0).trim(), fields.get(1).trim(),
                        fields.get(2).trim().toUpperCase(Locale.ROOT), fields.get(3).trim(),
                        Long.parseLong(fields.get(4).trim()),
                        Long.parseLong(fields.get(5).trim()),
                        Long.parseLong(fields.get(6).trim()),
                        Long.parseLong(fields.get(7).trim()),
                        Long.parseLong(fields.get(8).trim()),
                        Double.parseDouble(fields.get(9).trim())));
                } catch (NumberFormatException e) {
                    throw new IOException("Invalid numeric data at CSV line " + lineNumber, e);
                }
            }
        }
        records.clear();
        records.addAll(loaded);
        rebuildStateIndex();
    }

    /** Handles quoted CSV values, escaped double quotes, and embedded commas. */
    private static List<String> parseCSVRow(String line) throws IOException {
        List<String> columns = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean inQuotes = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == '"') {
                if (inQuotes && i + 1 < line.length() && line.charAt(i + 1) == '"') {
                    current.append('"');
                    i++;
                } else {
                    inQuotes = !inQuotes;
                }
            } else if (c == ',' && !inQuotes) {
                columns.add(current.toString());
                current.setLength(0);
            } else {
                current.append(c);
            }
        }
        if (inQuotes) { throw new IOException("Unclosed quoted value in CSV row."); }
        columns.add(current.toString());
        return columns;
    }

    private void rebuildStateIndex() {
        recordsByState.clear();
        for (EVRecord record : records) {
            if (!record.getState().isEmpty()) {
                recordsByState.computeIfAbsent(record.getState(), k -> new ArrayList<>()).add(record);
            }
        }
    }

    /** Average-case O(1) lookup + O(k) to copy k matches; missing states return an empty list. */
    public List<EVRecord> searchByState(String state) {
        if (state == null) { return Collections.emptyList(); }
        String key = state.trim().toUpperCase(Locale.ROOT);
        if (key.isEmpty()) { return Collections.emptyList(); }
        List<EVRecord> matches = recordsByState.get(key);
        return matches == null ? Collections.emptyList() : new ArrayList<>(matches);
    }

    /** Stable, descending, in-place sort of the master data set. */
    public void sortByPercentEV() {
        records.sort(Comparator.comparingDouble(EVRecord::getPercentEV).reversed());
        // Rebuild the index so state searches reflect the new sorted order.
        rebuildStateIndex();
    }

    /** Computes the unweighted mean of row percentages and a state-level weighted EV share. */
    public Statistics calculateStatistics() {
        double percentSum = 0.0;
        long totalEVs = 0L;
        Map<String, long[]> stateTotals = new HashMap<>();
        for (EVRecord record : records) {
            percentSum += record.getPercentEV();
            long evCount = record.getBatteryElectricVehicles() + record.getPlugInHybridElectricVehicles();
            totalEVs += evCount;
            // Rows lacking a state are counted overall, but omitted from state rankings.
            if (!record.getState().isEmpty()) {
                long[] totals = stateTotals.computeIfAbsent(record.getState(), k -> new long[2]);
                totals[0] += evCount;
                totals[1] += record.getTotalVehicles();
            }
        }
        String bestState = "N/A";
        double bestPercent = -1.0;
        for (Map.Entry<String, long[]> entry : stateTotals.entrySet()) {
            long[] values = entry.getValue();
            if (values[1] == 0L) { continue; }
            double share = 100.0 * values[0] / values[1];
            if (share > bestPercent || (share == bestPercent && entry.getKey().compareTo(bestState) < 0)) {
                bestPercent = share;
                bestState = entry.getKey();
            }
        }
        return new Statistics(records.size(),
            records.isEmpty() ? 0.0 : percentSum / records.size(),
            totalEVs, bestState, Math.max(0.0, bestPercent));
    }

    public void generateStatistics() {
        Statistics stats = calculateStatistics();
        System.out.printf(Locale.US, "Records loaded: %,d%n", stats.getRecordCount());
        System.out.printf(Locale.US, "Average EV percentage (average of rows): %.4f%%%n", stats.getAveragePercentEV());
        System.out.printf(Locale.US, "Total EVs (sum of BEVs + PHEVs): %,d%n", stats.getTotalEVs());
        System.out.printf(Locale.US, "State with highest aggregate EV percentage: %s (%.4f%%)%n",
                stats.getHighestState(), stats.getHighestStatePercentEV());
        System.out.println("Note: State percentage = summed BEVs + PHEVs / summed total vehicles for that state.");
        System.out.println("Rows without a state remain in overall totals, but not state rankings.");
    }

    public int size() { return records.size(); }

    /** Read-only copy so external callers cannot disrupt the stored ordering. */
    public List<EVRecord> getRecords() { return Collections.unmodifiableList(records); }

    public static final class Statistics {
        private final int recordCount;
        private final double averagePercentEV;
        private final long totalEVs;
        private final String highestState;
        private final double highestStatePercentEV;

        private Statistics(int recordCount, double averagePercentEV, long totalEVs,
                           String highestState, double highestStatePercentEV) {
            this.recordCount = recordCount;
            this.averagePercentEV = averagePercentEV;
            this.totalEVs = totalEVs;
            this.highestState = highestState;
            this.highestStatePercentEV = highestStatePercentEV;
        }
        public int getRecordCount() { return recordCount; }
        public double getAveragePercentEV() { return averagePercentEV; }
        public long getTotalEVs() { return totalEVs; }
        public String getHighestState() { return highestState; }
        public double getHighestStatePercentEV() { return highestStatePercentEV; }
    }
}
