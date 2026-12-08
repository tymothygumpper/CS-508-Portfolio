import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * CS 508 Project One: reads attendee names, cleans them, sorts them using
 * a hand-written merge sort, removes duplicates, and writes a CSV.
 *
 * Usage: java AttendeeManager <input.txt> <output.csv>
 */
public class AttendeeManager {
    // A resizable array implemented without ArrayList or other collection types.
    private static class NameArray {
        private String[] values = new String[16];
        private int size = 0;

        void add(String value) {
            if (size == values.length) {
                String[] larger = new String[values.length * 2];
                for (int i = 0; i < size; i++) {
                    larger[i] = values[i];
                }
                values = larger;
            }
            values[size++] = value;
        }

        int size() { return size; }
        String get(int index) { return values[index]; }
        void set(int index, String value) { values[index] = value; }
    }

    public static void main(String[] args) {
        if (args.length != 2) {
            System.err.println("Usage: java AttendeeManager <input.txt> <output.csv>");
            System.exit(1);
        }

        NameArray names = new NameArray();
        int linesRead = 0;
        int ignored = 0;
        try (BufferedReader reader = Files.newBufferedReader(
                Paths.get(args[0]), StandardCharsets.UTF_8)) {
            String line;
            while ((line = reader.readLine()) != null) {
                linesRead++;
                String cleaned = cleanName(line);
                if (cleaned.isEmpty()) {
                    ignored++;
                } else {
                    names.add(cleaned);
                }
            }
        } catch (IOException exception) {
            System.err.println("Could not read input: " + exception.getMessage());
            System.exit(1);
        }

        if (names.size() > 1) {
            mergeSort(names, new String[names.size()], 0, names.size() - 1);
        }
        int uniqueCount = removeDuplicates(names);

        Path output = Paths.get(args[1]);
        try (BufferedWriter writer = Files.newBufferedWriter(output, StandardCharsets.UTF_8)) {
            writer.write("Name");
            writer.newLine();
            for (int i = 0; i < uniqueCount; i++) {
                writer.write(escapeCsv(names.get(i)));
                writer.newLine();
            }
        } catch (IOException exception) {
            System.err.println("Could not write CSV: " + exception.getMessage());
            System.exit(1);
        }

        System.out.println("Input lines: " + linesRead);
        System.out.println("Blank/invalid names skipped: " + ignored);
        System.out.println("Valid names: " + names.size());
        System.out.println("Duplicate entries removed: " + (names.size() - uniqueCount));
        System.out.println("Unique attendees exported: " + uniqueCount);
        System.out.println("CSV written to: " + output.toAbsolutePath());
    }

    /** Retains letters, spaces, hyphens, and apostrophes; normalizes casing. */
    static String cleanName(String raw) {
        if (raw == null) return "";
        StringBuilder result = new StringBuilder();
        boolean pendingSpace = false;
        boolean capitalizeNext = true;
        for (int i = 0; i < raw.length(); ) {
            int character = raw.codePointAt(i);
            i += Character.charCount(character);
            if (Character.isLetter(character) || Character.getType(character) == Character.NON_SPACING_MARK) {
                if (pendingSpace && result.length() > 0) {
                    result.append(' ');
                }
                pendingSpace = false;
                result.appendCodePoint(capitalizeNext ? Character.toTitleCase(character)
                        : Character.toLowerCase(character));
                capitalizeNext = false;
            } else if (character == '-' || character == '\'' || character == 0x2019) {
                if (result.length() > 0 && !pendingSpace) {
                    char previous = result.charAt(result.length() - 1);
                    if (Character.isLetter(previous)) {
                        result.append(character == '-' ? '-' : '\'');
                        capitalizeNext = true;
                    }
                }
            } else if (Character.isWhitespace(character)) {
                pendingSpace = true;
                capitalizeNext = true;
            } else {
                // Ignore stray punctuation/digits; separate surrounding words.
                pendingSpace = true;
                capitalizeNext = true;
            }
        }
        // Trim trailing apostrophe or hyphen and leave no trailing spaces.
        while (result.length() > 0) {
            char last = result.charAt(result.length() - 1);
            if (last == '-' || last == '\'') result.deleteCharAt(result.length() - 1);
            else break;
        }
        return result.toString();
    }

    /** O(n log n) stable merge sort; no library sorting methods are used. */
    private static void mergeSort(NameArray names, String[] buffer, int left, int right) {
        if (left >= right) return;
        int middle = left + (right - left) / 2;
        mergeSort(names, buffer, left, middle);
        mergeSort(names, buffer, middle + 1, right);
        int i = left, j = middle + 1, k = left;
        while (i <= middle && j <= right) {
            if (names.get(i).compareToIgnoreCase(names.get(j)) <= 0) {
                buffer[k++] = names.get(i++);
            } else {
                buffer[k++] = names.get(j++);
            }
        }
        while (i <= middle) buffer[k++] = names.get(i++);
        while (j <= right) buffer[k++] = names.get(j++);
        for (int index = left; index <= right; index++) names.set(index, buffer[index]);
    }

    /** After sorting, equal names are neighbors. Compact unique entries in-place. */
    private static int removeDuplicates(NameArray names) {
        if (names.size() == 0) return 0;
        int write = 1;
        for (int read = 1; read < names.size(); read++) {
            if (!names.get(read).equalsIgnoreCase(names.get(write - 1))) {
                names.set(write++, names.get(read));
            }
        }
        return write;
    }

    /** Valid one-column CSV field quoting. */
    private static String escapeCsv(String value) {
        if (value.indexOf(',') < 0 && value.indexOf('"') < 0 &&
                value.indexOf('\n') < 0 && value.indexOf('\r') < 0) return value;
        return '"' + value.replace("\"", "\"\"") + '"';
    }
}
