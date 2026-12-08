package cn.wfit.internship.file;

import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;

public interface FileStorage {

    String store(MultipartFile file, String relativeDirectory, String storedName) throws IOException;

    InputStream open(String storagePath) throws IOException;

    void delete(String storagePath) throws IOException;
}
