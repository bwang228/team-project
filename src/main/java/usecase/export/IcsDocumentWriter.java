package usecase.export;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;

/** Writes UTF-8 iCalendar content lines with RFC 5545 escaping and folding. */
final class IcsDocumentWriter {
    private IcsDocumentWriter() { }

    static String escapeText(String text) {
        return text.replace("\r\n", "\n").replace('\r', '\n')
            .replaceAll("[\\x00-\\x08\\x0B\\x0C\\x0E-\\x1F\\x7F]", "")
            .replace("\\", "\\\\").replace(";", "\\;").replace(",", "\\,").replace("\n", "\\n");
    }

    static Path write(Path destination, List<String> lines) throws IOException {
        if (destination == null) throw new IllegalArgumentException("A destination path is required.");
        StringBuilder content = new StringBuilder();
        for (String line : lines) {
            int octets = 0;
            for (int offset = 0; offset < line.length();) {
                int codePoint = line.codePointAt(offset);
                String character = new String(Character.toChars(codePoint));
                int length = character.getBytes(StandardCharsets.UTF_8).length;
                if (octets + length > 75) {
                    content.append("\r\n ");
                    octets = 1;
                }
                content.append(character);
                octets += length;
                offset += Character.charCount(codePoint);
            }
            content.append("\r\n");
        }
        Path absolute = destination.toAbsolutePath().normalize();
        Files.createDirectories(absolute.getParent());
        // Complete the new file before replacing an existing export.
        Path temporary = Files.createTempFile(absolute.getParent(), ".meal-plan-", ".ics.tmp");
        try {
            Files.writeString(temporary, content, StandardCharsets.UTF_8);
            try {
                Files.move(temporary, absolute, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException exception) {
                Files.move(temporary, absolute, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
        return absolute;
    }
}
