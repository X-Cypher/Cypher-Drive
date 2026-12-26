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

    public String uploadFile(MultipartFile file, Long parentId) {
        try {
            // saving file to local storage
            Files.createDirectories(Path.of(uploadDir));
            String fileName = file.getOriginalFilename();
            String filePath = uploadDir + fileName;

            File newFile = new File(filePath);
            file.transferTo(newFile);

            // saving file metadata to database
            FileEntity fileEntity = new FileEntity();
            fileEntity.setName(fileName);
            fileEntity.setPath(filePath);
            fileEntity.setParentId(parentId);
            fileEntity.setSize(file.getSize());
            fileEntity.setCreatedAt(LocalDateTime.now());
            fileEntity.setType(file.getContentType());
            fileRepo.save(fileEntity);

            return fileName + " uploaded successfully!";
        } catch (Exception e) {
            return "File upload failed: " + e.getMessage();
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
