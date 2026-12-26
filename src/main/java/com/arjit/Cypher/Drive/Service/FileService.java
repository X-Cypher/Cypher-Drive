package com.arjit.Cypher.Drive.Service;

import com.arjit.Cypher.Drive.Entity.FileEntity;
import com.arjit.Cypher.Drive.Repo.FileRepo;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class FileService {
    private final String uploadDir = "uploads/";
    private final FileRepo fileRepo;

    public FileService(FileRepo fileRepo) {
        this.fileRepo = fileRepo;
    }

    public String uploadFile(MultipartFile receivedFile, Long parentId) {
        try {
            // saving file to local storage
            Files.createDirectories(Path.of(uploadDir));

            String fileName = getUniqueFileName(receivedFile.getOriginalFilename()); //duplicate file name ko handle krne ke liye unique file name generate kr dia file, file (1), etc
            String filePath = Path.of(uploadDir + fileName).toAbsolutePath().toString();

            File newFile = new File(filePath);
            receivedFile.transferTo(newFile);

            // saving file metadata to database
            FileEntity fileEntity = new FileEntity();
            fileEntity.setName(fileName);
            fileEntity.setPath(filePath);
            fileEntity.setParentId(parentId);
            fileEntity.setSize(receivedFile.getSize());
            fileEntity.setCreatedAt(LocalDateTime.now());
            fileEntity.setType(receivedFile.getContentType());
            fileRepo.save(fileEntity);

            return fileName + " uploaded successfully!";
        } catch (Exception e) {
            return "File upload failed: " + e.getMessage();
        }
    }

    private String getUniqueFileName(String fileName) {
        Path originalPath = Path.of(uploadDir + fileName);
        if (!Files.exists(originalPath)) {
            return fileName;
        }

        String name = originalPath.getFileName().toString();
        int extensionIndex = name.lastIndexOf('.');
        String baseName = extensionIndex > 0 ? name.substring(0, extensionIndex) : name;
        String extension = extensionIndex > 0 ? name.substring(extensionIndex) : "";
        int number = 1;
        Path candidate;

        do {
            candidate = originalPath.resolveSibling(baseName + " (" + number++ + ")" + extension);
        } while (Files.exists(candidate));

        return candidate.getFileName().toString();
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
