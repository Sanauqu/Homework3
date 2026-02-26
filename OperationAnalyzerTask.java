import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.List;

public class OperationAnalyzerTask implements Runnable {

    private String operationsFile;
    private Path catalogPath;
    private Path logPath;
    private List<Book> sharedCatalog;

    public OperationAnalyzerTask(String operationsFile,
                                 Path catalogPath,
                                 Path logPath,
                                 List<Book> sharedCatalog) {
        this.operationsFile = operationsFile;
        this.catalogPath = catalogPath;
        this.logPath = logPath;
        this.sharedCatalog = sharedCatalog;
    }

    @Override
    public void run() {

        Path opsPath = Paths.get(operationsFile);

        try {
            List<String> lines =
                    Files.readAllLines(opsPath, StandardCharsets.UTF_8);

            for (String line : lines) {

                if (line == null) continue;

                String op = line.trim();
                if (op.isEmpty()) continue;

                processOperation(op);
            }

        } catch (IOException e) {
            LibraryBookTracker.incrementErrors();
            System.out.println("Error reading operations file.");
        }
    }

    private void processOperation(String op) {

        try {
            if (LibraryBookTracker.isExactly13Digits(op)) {

                LibraryBookTracker.doIsbnSearch(sharedCatalog, op);

            } else if (LibraryBookTracker.looksLikeNewRecord(op)) {

                Book newBook =
                        LibraryBookTracker.parseRecordToBook(op);

                LibraryBookTracker.addBookToCatalogAndSave(
                        sharedCatalog, newBook, catalogPath);

                LibraryBookTracker.incrementBooksAdded();

            } else {

                LibraryBookTracker.doTitleSearch(sharedCatalog, op);
            }

        } catch (Exception e) {
            LibraryBookTracker.incrementErrors();
            System.out.println("Error processing operation.");
        }
    }
}