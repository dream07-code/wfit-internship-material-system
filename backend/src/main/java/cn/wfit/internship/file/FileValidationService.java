package cn.wfit.internship.file;

import cn.wfit.internship.common.api.ApiResponse;
import cn.wfit.internship.common.exception.AppException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class FileValidationService {

    private final Set<String> allowedExtensions;
    private final long maxSizeBytes;

    public FileValidationService(
            @Value("${app.file.allowed-extensions}") String allowedExtensions,
            @Value("${app.file.max-size-bytes}") long maxSizeBytes
    ) {
        this.allowedExtensions = Arrays.stream(allowedExtensions.split(","))
                .map(String::trim)
                .filter(value -> !value.isEmpty())
                .map(value -> value.startsWith(".") ? value.substring(1) : value)
                .map(value -> value.toLowerCase(Locale.ROOT))
                .collect(Collectors.toSet());
        this.maxSizeBytes = maxSizeBytes;
    }

    public ValidatedFile validate(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new AppException(ApiResponse.BUSINESS_RULE_VIOLATION, "file is required");
        }
        if (file.getSize() > maxSizeBytes) {
            throw new AppException(ApiResponse.BUSINESS_RULE_VIOLATION,
                    "file exceeds maximum size of " + maxSizeBytes + " bytes");
        }

        String originalName = file.getOriginalFilename() == null
                ? ""
                : file.getOriginalFilename().trim();
        int dotIndex = originalName.lastIndexOf('.');
        if (dotIndex <= 0 || dotIndex == originalName.length() - 1) {
            throw new AppException(ApiResponse.BUSINESS_RULE_VIOLATION,
                    "file extension is required");
        }
        String extension = originalName.substring(dotIndex + 1).toLowerCase(Locale.ROOT);
        if (!allowedExtensions.contains(extension)) {
            throw new AppException(ApiResponse.BUSINESS_RULE_VIOLATION,
                    "file extension is not allowed: ." + extension);
        }

        byte[] head;
        String sha256;
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            head = new byte[8];
            int headLength = 0;
            try (InputStream input = file.getInputStream()) {
                byte[] buffer = new byte[8192];
                int read;
                while ((read = input.read(buffer)) != -1) {
                    digest.update(buffer, 0, read);
                    if (headLength < head.length) {
                        int copyLength = Math.min(head.length - headLength, read);
                        System.arraycopy(buffer, 0, head, headLength, copyLength);
                        headLength += copyLength;
                    }
                }
            }
            if (headLength < head.length) {
                head = Arrays.copyOf(head, headLength);
            }
            sha256 = toHex(digest.digest());
        } catch (NoSuchAlgorithmException | IOException exception) {
            throw new AppException(ApiResponse.INTERNAL_ERROR, "cannot read uploaded file", exception);
        }

        if (!mimeMatches(extension, file.getContentType())) {
            throw new AppException(ApiResponse.BUSINESS_RULE_VIOLATION,
                    "content type does not match extension");
        }

        if (!signatureMatches(extension, head)) {
            throw new AppException(ApiResponse.BUSINESS_RULE_VIOLATION,
                    "file signature does not match extension");
        }

        String storedName = UUID.randomUUID() + "." + extension;
        String mime = file.getContentType() == null
                ? "application/octet-stream"
                : file.getContentType();
        return new ValidatedFile(originalName, storedName, mime, extension,
                file.getSize(), sha256);
    }

    private boolean mimeMatches(String extension, String contentType) {
        String normalized = contentType == null ? "" : contentType.toLowerCase(Locale.ROOT).trim();
        return switch (extension) {
            case "pdf" -> Set.of("application/pdf", "application/x-pdf").contains(normalized);
            case "doc" -> Set.of("application/msword", "application/vnd.ms-office",
                    "application/octet-stream").contains(normalized);
            case "docx" -> Set.of(
                    "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                    "application/zip", "application/octet-stream").contains(normalized);
            case "jpg", "jpeg" -> Set.of("image/jpeg", "image/jpg").contains(normalized);
            case "png" -> Set.of("image/png").contains(normalized);
            default -> false;
        };
    }

    private boolean signatureMatches(String extension, byte[] head) {
        return switch (extension) {
            case "pdf" -> startsWith(head, (byte) '%', (byte) 'P', (byte) 'D', (byte) 'F');
            case "doc" -> startsWith(head, (byte) 0xD0, (byte) 0xCF, (byte) 0x11, (byte) 0xE0);
            case "docx" -> startsWith(head, (byte) 'P', (byte) 'K', (byte) 0x03, (byte) 0x04);
            case "jpg", "jpeg" -> startsWith(head, (byte) 0xFF, (byte) 0xD8, (byte) 0xFF);
            case "png" -> startsWith(head, (byte) 0x89, (byte) 'P', (byte) 'N', (byte) 'G');
            default -> false;
        };
    }

    private boolean startsWith(byte[] head, byte... expected) {
        if (head.length < expected.length) {
            return false;
        }
        for (int index = 0; index < expected.length; index++) {
            if (head[index] != expected[index]) {
                return false;
            }
        }
        return true;
    }

    private String toHex(byte[] bytes) {
        StringBuilder builder = new StringBuilder(bytes.length * 2);
        for (byte value : bytes) {
            builder.append(String.format("%02x", value));
        }
        return builder.toString();
    }

    public record ValidatedFile(
            String originalName,
            String storedName,
            String mimeType,
            String extension,
            long size,
            String sha256
    ) {
    }
}
