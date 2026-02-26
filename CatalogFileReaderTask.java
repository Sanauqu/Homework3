import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

public class CatalogFileReaderTask implements Runnable {

    private Path catalogPath;
    private Path logPath;
    private List<Book> sharedCatalog;

    public CatalogFileReaderTask(Path catalogPath, Path logPath, List<Book> sharedCatalog) {
        this.catalogPath = catalogPath;
        this.logPath = logPath;
        this.sharedCatalog = sharedCatalog;
    }

    @Override
    public void run() {
        try {
            List<Book> loaded =
                    LibraryBookTracker.readBooksFromCatalog(catalogPath, logPath);

            sharedCatalog.clear();
            sharedCatalog.addAll(loaded);

        } catch (IOException e) {
            LibraryBookTracker.incrementErrors();
            System.out.println("Error reading catalog file.");
        }
    }
}
