package com.arjit.Cypher.Drive.Service;

import com.arjit.Cypher.Drive.Entity.FileEntity;
import com.arjit.Cypher.Drive.Repo.FileRepo;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class FileService {
    private final Path uploadDir = Path.of("uploads").toAbsolutePath();
    private final FileRepo fileRepo;

    public FileService(FileRepo fileRepo) {
        this.fileRepo = fileRepo;
    }

    public String uploadFile(MultipartFile receivedFile, Long parentId) throws IOException {
        Files.createDirectories(uploadDir);
        Path filePath = reserveUploadPath(receivedFile.getOriginalFilename());
        String fileName = filePath.getFileName().toString();
        try {
            // The Path overload writes into the reserved file without deleting it first.
            receivedFile.transferTo(filePath);

            // saving file metadata to database
            FileEntity fileEntity = new FileEntity();
            fileEntity.setName(fileName);
            fileEntity.setPath(filePath.toString());
            fileEntity.setParentId(parentId);
            fileEntity.setSize(receivedFile.getSize());
            fileEntity.setCreatedAt(LocalDateTime.now());
            fileEntity.setType(receivedFile.getContentType());
            fileRepo.save(fileEntity);

            return fileName + " uploaded successfully!";
        } catch (IOException | RuntimeException failure) {
            try {
                Files.deleteIfExists(filePath);
            } catch (IOException | RuntimeException cleanupFailure) {
                failure.addSuppressed(cleanupFailure);
            }
            throw failure;
        }
    }

    private Path reserveUploadPath(String fileName) throws IOException {
        if (fileName == null || fileName.isBlank() || fileName.equals(".") || fileName.equals("..")
                || fileName.contains("/") || fileName.contains("\\")
                || fileName.chars().anyMatch(Character::isISOControl)) {
            throw new InvalidPathException("", "A valid filename is required");
        }

        int extensionIndex = fileName.lastIndexOf('.');
        String baseName = extensionIndex > 0 ? fileName.substring(0, extensionIndex) : fileName;
        String extension = extensionIndex > 0 ? fileName.substring(extensionIndex) : "";
        Path originalPath = uploadDir.resolve(fileName);
        Path candidate = originalPath;
        int number = 1;
        while (true) {
            try {
                return Files.createFile(candidate);
            } catch (FileAlreadyExistsException collision) {
                candidate = originalPath.resolveSibling(baseName + " (" + number++ + ")" + extension);
            }
        }
    }

    public List<FileEntity> getFilesInDirectory(Long parentId) {
        return fileRepo.findByParentId(parentId);
    }

    public FileEntity getFileById(Long fileId) {
        return fileRepo.findById(fileId)
                .orElseThrow(() -> new EntityNotFoundException("File not found with id: " + fileId));
    }

    @Transactional
    public void deleteFileById(Long fileId) {
        FileEntity fileEntity = getFileById(fileId);

        fileRepo.delete(fileEntity);
        fileRepo.flush();

        try {
            Files.deleteIfExists(Path.of(fileEntity.getPath()));
        } catch (IOException e) {
            throw new RuntimeException("Error occurred while deleting file with id: " + fileId, e);
        }
    }

    public List<FileEntity> getAllFiles() {
        return fileRepo.findAll();
    }
}
