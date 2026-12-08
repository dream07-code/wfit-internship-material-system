package cn.wfit.internship.file;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

@Component
public class LocalFileStorage implements FileStorage {

    private final Path baseDir;

    public LocalFileStorage(@Value("${app.file.base-dir}") String baseDirValue) {
        this.baseDir = Paths.get(baseDirValue).toAbsolutePath().normalize();
    }

    @Override
    public String store(MultipartFile file, String relativeDirectory, String storedName)
            throws IOException {
        Path directory = resolveDirectory(relativeDirectory);
        Files.createDirectories(directory);
        Path target = directory.resolve(storedName).normalize();
        if (!target.startsWith(baseDir)) {
            throw new IOException("invalid storage path");
        }
        try (InputStream input = file.getInputStream()) {
            Files.copy(input, target);
        }
        return baseDir.relativize(target).toString().replace('\\', '/');
    }

    @Override
    public InputStream open(String storagePath) throws IOException {
        Path path = resolveStoragePath(storagePath);
        if (!Files.exists(path)) {
            throw new IOException("stored file not found");
        }
        return Files.newInputStream(path);
    }

    @Override
    public void delete(String storagePath) throws IOException {
        Path path = resolveStoragePath(storagePath);
        Files.deleteIfExists(path);
    }

    private Path resolveDirectory(String relativeDirectory) throws IOException {
        String normalized = relativeDirectory == null || relativeDirectory.isBlank()
                ? "unassigned"
                : relativeDirectory.replace('\\', '/');
        Path directory = baseDir.resolve(normalized).normalize();
        if (!directory.startsWith(baseDir)) {
            throw new IOException("invalid storage directory");
        }
        return directory;
    }

    private Path resolveStoragePath(String storagePath) throws IOException {
        if (storagePath == null || storagePath.isBlank()) {
            throw new IOException("storage path is required");
        }
        Path path = baseDir.resolve(storagePath.replace('\\', '/')).normalize();
        if (!path.startsWith(baseDir)) {
            throw new IOException("invalid storage path");
        }
        return path;
    }
}
