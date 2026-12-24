package in.fabritrack.security.scan;

import java.io.IOException;
import java.io.InputStream;

public interface VirusScanner {
    VirusScanResult scan(InputStream content, long maxBytes) throws IOException;
}
