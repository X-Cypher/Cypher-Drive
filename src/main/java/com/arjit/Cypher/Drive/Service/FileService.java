package com.arjit.Cypher.Drive.Service;

import com.arjit.Cypher.Drive.Entity.FileEntity;
import com.arjit.Cypher.Drive.Entity.FolderEntity;
import com.arjit.Cypher.Drive.Repo.FileRepo;
import com.arjit.Cypher.Drive.Repo.FolderRepo;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class FileService {
    private static final long ROOT_FOLDER_KEY = 0;
    private final Path uploadDir = Path.of("uploads").toAbsolutePath();
    private final FileRepo fileRepo;
    private final FolderRepo folderRepo;

    public FileService(FileRepo fileRepo, FolderRepo folderRepo) {
        this.fileRepo = fileRepo;
        this.folderRepo = folderRepo;
    }

    public String uploadFile(MultipartFile receivedFile, Long parentId) throws IOException {
        requireFolder(parentId);
        Path directory = parentId == null ? uploadDir
                : uploadDir.resolveSibling("folder-uploads").resolve(parentId.toString());
        Files.createDirectories(directory);
        Path filePath = reserveUploadPath(directory, receivedFile.getOriginalFilename());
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

    private Path reserveUploadPath(Path directory, String fileName) throws IOException {
        if (invalidName(fileName)) {
            throw new InvalidPathException("", "A valid filename is required");
        }

        int extensionIndex = fileName.lastIndexOf('.');
        String baseName = extensionIndex > 0 ? fileName.substring(0, extensionIndex) : fileName;
        String extension = extensionIndex > 0 ? fileName.substring(extensionIndex) : "";
        Path originalPath = directory.resolve(fileName);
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

    public FolderEntity createFolder(String name, Long parentId) {
        requireFolder(parentId);
        String folderName = name == null ? null : name.strip();
        if (invalidName(folderName) || folderName.length() > 255) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Enter a valid folder name");
        }

        long parentKey = parentId == null ? ROOT_FOLDER_KEY : parentId;
        try {
            return folderRepo.save(new FolderEntity(folderName, parentKey));
        } catch (DataIntegrityViolationException failure) {
            if (folderRepo.existsByParentIdAndName(parentKey, folderName)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "A folder with this name already exists");
            }
            throw failure;
        }
    }

    public List<FolderEntity> getFoldersInDirectory(Long parentId) {
        requireFolder(parentId);
        return folderRepo.findByParentIdOrderByNameAsc(parentId == null ? ROOT_FOLDER_KEY : parentId);
    }

    private void requireFolder(Long parentId) {
        if (parentId != null && !folderRepo.existsById(parentId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Folder not found");
        }
    }

    private boolean invalidName(String name) {
        return name == null || name.isBlank() || name.equals(".") || name.equals("..")
                || name.contains("/") || name.contains("\\") || name.chars().anyMatch(Character::isISOControl);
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
