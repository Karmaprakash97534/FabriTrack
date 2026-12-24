package in.fabritrack.scanning;

/** A verdict from the malware engine. Engine failures are exceptions, never CLEAN. */
public enum ScanVerdict {
    CLEAN,
    INFECTED
}
