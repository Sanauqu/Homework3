import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class LibraryBookTracker {

   
    private static int validRecordsProcessed = 0;
    private static int searchResults = 0;
    private static int booksAdded = 0;
    private static int errorsEncountered = 0;

    public static void main(String[] args) {

        Path catalogPath = null;
        Path logPath = null;

        try {
            // 1) check args length
            if (args.length < 2) {
                throw new InsufficientArgumentsException("Fewer than two command-line arguments.");
            }

            String catalogFile = args[0];
            String operationArg = args[1];

            // 2) check file name ends with .txt
            if (!catalogFile.endsWith(".txt")) {
                throw new InvalidFileNameException("First argument does not end with .txt.");
            }

            catalogPath = Paths.get(catalogFile);

            // 3) auto-create directory and file if not exist
            createFileIfMissing(catalogPath);

            logPath = getLogPath(catalogPath);

            // 4) read catalog and parse valid books (invalid lines -> log + continue)
            List<Book> books = readBooksFromCatalog(catalogPath, logPath);

            // 5) decide operation by args[1]
            if (isExactly13Digits(operationArg)) {
                
                doIsbnSearch(books, operationArg);

            } else if (looksLikeNewRecord(operationArg)) {
                
                Book newBook = parseRecordToBook(operationArg); 
                addBookToCatalogAndSave(books, newBook, catalogPath);

                
                printHeader();
                printBook(newBook);

                booksAdded = 1;  

            } else if (operationArg.contains(":")) {
                
                throw new MalformedBookEntryException(
                        "Operation argument has ':' but is not in title:author:isbn:copies format."
                );

            } else {
                doTitleSearch(books, operationArg);
            }

        } catch (BookCatalogException e) {
            errorsEncountered++;

            if (logPath != null) {
                try {
                    String offending = (args.length >= 2) ? args[1] : "<missing args[1]>";
                    writeLog(logPath, offending, e);
                } catch (IOException ignored) {
                }
            }

            System.out.println("Error: " + e.getMessage());

        } catch (Exception e) {
            errorsEncountered++;
            System.out.println("Unexpected error: " + e.getMessage());

        } finally {
            // 8) Statistics (print at end)
            System.out.println();
            System.out.println("Valid records processed: " + validRecordsProcessed);
            System.out.println("Search results: " + searchResults);
            System.out.println("Books added: " + booksAdded);
            System.out.println("Errors encountered: " + errorsEncountered);

            // 9) Final mandatory message always
            System.out.println("Thank you for using the Library Book Tracker.");
        }
    }

   
    private static List<Book> readBooksFromCatalog(Path catalogPath, Path logPath) throws IOException {

        List<Book> books = new ArrayList<>();
        List<String> lines = Files.readAllLines(catalogPath, StandardCharsets.UTF_8);

        for (String line : lines) {
            if (line == null) continue;

            String trimmed = line.trim();
            if (trimmed.isEmpty()) continue;

            try {
                Book b = parseRecordToBook(trimmed);
                books.add(b);
                validRecordsProcessed++;
            } catch (BookCatalogException e) {
                errorsEncountered++;
                writeLog(logPath, trimmed, e); 
               
            }
        }

        return books;
    }

    
    private static Book parseRecordToBook(String record) throws BookCatalogException {

        String[] parts = record.split(":", -1);

        if (parts.length != 4) {
            throw new MalformedBookEntryException("Missing fields or wrong format (need 4 parts).");
        }

        String title = parts[0].trim();
        String author = parts[1].trim();
        String isbn = parts[2].trim();
        String copiesStr = parts[3].trim();

        if (title.isEmpty()) {
            throw new MalformedBookEntryException("Title is empty.");
        }

        if (author.isEmpty()) {
            throw new MalformedBookEntryException("Author is empty.");
        }

        if (!isExactly13Digits(isbn)) {
            throw new InvalidISBNException("ISBN is not exactly 13 digits or contains non-numeric characters.");
        }

        int copies;
        try {
            copies = Integer.parseInt(copiesStr);
        } catch (NumberFormatException e) {
            throw new MalformedBookEntryException("Copies is not a valid integer.");
        }

        if (copies <= 0) {
            throw new MalformedBookEntryException("Copies is not a positive integer.");
        }

        return new Book(title, author, isbn, copies);
    }

    
    private static void doTitleSearch(List<Book> books, String keyword) {

        String kw = keyword.toLowerCase();
        int count = 0;

        printHeader();

        for (Book b : books) {
            if (b.getTitle().toLowerCase().contains(kw)) {
                printBook(b);
                count++;
            }
        }

        searchResults = count; 
    }

    private static void doIsbnSearch(List<Book> books, String isbn) throws DuplicateISBNException {

        int count = 0;
        Book found = null;

        for (Book b : books) {
            if (b.getIsbn().equals(isbn)) {
                count++;
                found = b;
            }
        }

        // if more than one book has same ISBN -> DuplicateISBNException
        if (count > 1) {
            throw new DuplicateISBNException("More than one book with the same ISBN found in an ISBN search.");
        }

        printHeader();
        if (count == 1 && found != null) {
            printBook(found);
        }

        searchResults = count; // 0 if not found
    }

    private static void addBookToCatalogAndSave(List<Book> books, Book newBook, Path catalogPath) throws IOException {

        books.add(newBook);

        // keep file alphabetically sorted by title
        sortBooksByTitle(books);

        // rewrite file
        List<String> outLines = new ArrayList<>();
        for (Book b : books) {
            outLines.add(b.toFileLine());
        }

        Files.write(catalogPath, outLines, StandardCharsets.UTF_8,
                StandardOpenOption.CREATE,
                StandardOpenOption.TRUNCATE_EXISTING);
    }

   
    private static void sortBooksByTitle(List<Book> books) {
        Collections.sort(books, (a, b) -> a.getTitle().compareToIgnoreCase(b.getTitle()));
    }

   
    private static boolean isExactly13Digits(String s) {
        if (s == null) return false;
        if (s.length() != 13) return false;

        for (int i = 0; i < s.length(); i++) {
            if (!Character.isDigit(s.charAt(i))) {
                return false;
            }
        }
        return true;
    }

    private static boolean looksLikeNewRecord(String s) {
        if (s == null) return false;
        String[] parts = s.split(":", -1);
        return parts.length == 4;
    }

   
    private static void createFileIfMissing(Path catalogPath) throws IOException {

        Path parent = catalogPath.getParent();

        if (parent != null && !Files.exists(parent)) {
            Files.createDirectories(parent);
        }

        if (!Files.exists(catalogPath)) {
            Files.createFile(catalogPath);
        }
    }

    private static Path getLogPath(Path catalogPath) {
        Path parent = catalogPath.getParent();

        if (parent == null) {
            // same folder (current directory)
            return Paths.get("errors.log");
        }

        return parent.resolve("errors.log");
    }

  
    private static void writeLog(Path logPath, String offendingText, Exception e) throws IOException {

        String line = "[" + LocalDateTime.now() + "] " +
                "INVALID: \"" + offendingText + "\" - " +
                e.getClass().getSimpleName() + ": " + e.getMessage();

        Files.write(logPath,
                List.of(line),
                StandardCharsets.UTF_8,
                StandardOpenOption.CREATE,
                StandardOpenOption.APPEND);
    }

    
    private static void printHeader() {
        System.out.printf("%-30s %-20s %-15s %5s%n", "Title", "Author", "ISBN", "Copies");
        System.out.println("--------------------------------------------------------------------------");
    }

    private static void printBook(Book b) {
        System.out.printf("%-30s %-20s %-15s %5d%n",
                b.getTitle(),
                b.getAuthor(),
                b.getIsbn(),
                b.getCopies());
    }
}