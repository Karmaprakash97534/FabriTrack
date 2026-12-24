package in.fabritrack.scanning;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

/**
 * Bounded ClamAV INSTREAM client. It deliberately does not update document state;
 * callers must persist a verdict through the trusted scan-result workflow.
 */
@Component
@ConditionalOnProperty(name = "fabritrack.document-scan.clamav.enabled", havingValue = "true")
public class ClamAvInstreamScanner implements DocumentVirusScanner {
    private static final int CHUNK_BYTES = 64 * 1024;
    private static final int MAX_REPLY_BYTES = 4096;

    private final String host;
    private final int port;
    private final int connectTimeoutMs;
    private final int readTimeoutMs;
    private final long maxFileBytes;

    public ClamAvInstreamScanner(
            @Value("${fabritrack.document-scan.clamav.host:127.0.0.1}") String host,
            @Value("${fabritrack.document-scan.clamav.port:3310}") int port,
            @Value("${fabritrack.document-scan.clamav.connect-timeout-ms:2000}") int connectTimeoutMs,
            @Value("${fabritrack.document-scan.clamav.read-timeout-ms:30000}") int readTimeoutMs,
            @Value("${fabritrack.document-scan.max-file-bytes:10485760}") long maxFileBytes) {
        if (host == null || host.isBlank() || port < 1 || port > 65535
                || connectTimeoutMs < 1 || readTimeoutMs < 1 || maxFileBytes < 1) {
            throw new IllegalArgumentException("Invalid ClamAV scanner configuration");
        }
        this.host = host;
        this.port = port;
        this.connectTimeoutMs = connectTimeoutMs;
        this.readTimeoutMs = readTimeoutMs;
        this.maxFileBytes = maxFileBytes;
    }

    @Override
    public ScanVerdict scan(InputStream content, long contentLength) throws IOException {
        if (content == null) throw new IllegalArgumentException("Content stream is required");
        if (contentLength < 1 || contentLength > maxFileBytes) {
            throw new IOException("File size is outside the configured scan limit");
        }

        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(host, port), connectTimeoutMs);
            socket.setSoTimeout(readTimeoutMs);
            DataOutputStream output = new DataOutputStream(socket.getOutputStream());
            output.write(("zINSTREAM" + (char) 0).getBytes(StandardCharsets.US_ASCII));

            byte[] buffer = new byte[CHUNK_BYTES];
            long total = 0;
            int read;
            while ((read = content.read(buffer)) != -1) {
                if (read == 0) {
                    // Defend against non-conforming streams that repeatedly return zero
                    // for a non-empty buffer; make progress with a single-byte read.
                    int singleByte = content.read();
                    if (singleByte == -1) break;
                    buffer[0] = (byte) singleByte;
                    read = 1;
                }
                total += read;
                if (total > contentLength || total > maxFileBytes) {
                    throw new IOException("Stream exceeded declared or configured size");
                }
                output.writeInt(read);
                output.write(buffer, 0, read);
            }
            if (total != contentLength) throw new EOFException("Stream length did not match declared size");
            output.writeInt(0);
            output.flush();

            String reply = readReply(socket.getInputStream());
            if (reply.equals("stream: OK")) return ScanVerdict.CLEAN;
            if (reply.startsWith("stream: ") && reply.endsWith(" FOUND")) {
                String signature = reply.substring("stream: ".length(), reply.length() - " FOUND".length());
                if (!signature.isBlank()) return ScanVerdict.INFECTED;
            }
            throw new IOException("ClamAV returned an unrecognized scan response");
        }
    }

    private String readReply(InputStream input) throws IOException {
        ByteArrayOutputStream reply = new ByteArrayOutputStream();
        int value;
        while ((value = input.read()) != -1) {
            if (value == 0) return reply.toString(StandardCharsets.UTF_8);
            if (reply.size() >= MAX_REPLY_BYTES) throw new IOException("ClamAV response exceeded limit");
            reply.write(value);
        }
        throw new EOFException("ClamAV closed connection without a complete response");
    }
}
