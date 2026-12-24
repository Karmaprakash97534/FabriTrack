package in.fabritrack.security.scan;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Objects;

/**
 * Minimal ClamAV clamd INSTREAM client. It deliberately does not change
 * document state; callers must persist scan outcomes transactionally.
 */
@Component
@ConditionalOnProperty(name = "fabritrack.document-scan.clamav.enabled", havingValue = "true")
public class ClamAvInstreamScanner implements VirusScanner {
    private static final int CHUNK_BYTES = 8 * 1024;
    private static final int MAX_RESPONSE_BYTES = 4 * 1024;

    private final String host;
    private final int port;
    private final int connectTimeoutMs;
    private final int readTimeoutMs;

    public ClamAvInstreamScanner(
            @Value("${fabritrack.document-scan.clamav.host:localhost}") String host,
            @Value("${fabritrack.document-scan.clamav.port:3310}") int port,
            @Value("${fabritrack.document-scan.clamav.connect-timeout-ms:2000}") int connectTimeoutMs,
            @Value("${fabritrack.document-scan.clamav.read-timeout-ms:15000}") int readTimeoutMs) {
        this.host = Objects.requireNonNull(host, "host");
        if (host.isBlank() || port < 1 || port > 65535
                || connectTimeoutMs < 1 || readTimeoutMs < 1) {
            throw new IllegalArgumentException("Invalid ClamAV connection settings");
        }
        this.port = port;
        this.connectTimeoutMs = connectTimeoutMs;
        this.readTimeoutMs = readTimeoutMs;
    }

    @Override
    public VirusScanResult scan(InputStream content, long maxBytes) throws IOException {
        Objects.requireNonNull(content, "content");
        if (maxBytes < 1) throw new IllegalArgumentException("maxBytes must be positive");

        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(host, port), connectTimeoutMs);
            socket.setSoTimeout(readTimeoutMs);
            try (DataOutputStream output = new DataOutputStream(socket.getOutputStream());
                 DataInputStream input = new DataInputStream(socket.getInputStream())) {
                output.write(("zINSTREAM" + (char) 0).getBytes(StandardCharsets.US_ASCII));
                transferBounded(content, output, maxBytes);
                output.writeInt(0);
                output.flush();
                return parseResponse(readResponse(input));
            }
        }
    }

    private void transferBounded(InputStream content, DataOutputStream output, long maxBytes)
            throws IOException {
        byte[] buffer = new byte[CHUNK_BYTES];
        long total = 0;
        int read;
        while ((read = content.read(buffer)) != -1) {
            total += read;
            if (total > maxBytes) throw new IOException("File exceeds configured scan size limit");
            output.writeInt(read);
            output.write(buffer, 0, read);
        }
    }

    private String readResponse(DataInputStream input) throws IOException {
        ByteArrayOutputStream response = new ByteArrayOutputStream();
        while (response.size() < MAX_RESPONSE_BYTES) {
            int value = input.read();
            if (value == -1) throw new IOException("ClamAV closed connection without a response");
            if (value == 0) return response.toString(StandardCharsets.US_ASCII).trim();
            response.write(value);
        }
        throw new IOException("ClamAV response exceeded the permitted length");
    }

    private VirusScanResult parseResponse(String response) throws IOException {
        if (response.equals("stream: OK")) return VirusScanResult.CLEAN;
        if (response.startsWith("stream: ") && response.endsWith(" FOUND")) {
            return VirusScanResult.INFECTED;
        }
        throw new IOException("ClamAV returned an unknown scan response");
    }
}
