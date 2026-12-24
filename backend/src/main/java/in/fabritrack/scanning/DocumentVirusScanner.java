package in.fabritrack.scanning;

import java.io.IOException;
import java.io.InputStream;

public interface DocumentVirusScanner {
    ScanVerdict scan(InputStream content, long contentLength) throws IOException;
}
