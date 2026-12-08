package cn.wfit.internship.file.dto;

public record UploadedFileResponse(
        Long fileId,
        String fileName,
        long size,
        String sha256
) {
}
