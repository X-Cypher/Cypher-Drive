package com.arjit.Cypher.Drive.Controller;

import com.arjit.Cypher.Drive.Dto.DirectoryContents;
import com.arjit.Cypher.Drive.Dto.FolderEntry;
import com.arjit.Cypher.Drive.Dto.FolderRenameRequest;
import com.arjit.Cypher.Drive.Dto.FolderRequest;
import com.arjit.Cypher.Drive.Entity.FileEntity;
import com.arjit.Cypher.Drive.Entity.FolderEntity;
import com.arjit.Cypher.Drive.Service.FileService;
import jakarta.persistence.EntityNotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.nio.file.InvalidPathException;
import java.util.List;

@RestController
@RequestMapping("api/files")
@CrossOrigin("http://localhost:3000")
public class FileController {

    private static final Logger logger = LoggerFactory.getLogger(FileController.class);
    private final FileService fileService;
    public FileController(FileService fileService) {
        this.fileService = fileService;
    }

    @GetMapping("/all")
    public ResponseEntity<List<FileEntity>> getAllFiles(){
        List<FileEntity> files = fileService.getAllFiles();
        return ResponseEntity.ok(files);
    }

    @GetMapping("/list")
    public ResponseEntity<List<FileEntity>> listFilesInDirectory(@RequestParam(value = "parentId", required = false) Long parentId) {
        List<FileEntity> files = fileService.getFilesInDirectory(parentId);
        return ResponseEntity.ok(files);
    }

    @GetMapping("/browse")
    public DirectoryContents browse(@RequestParam(value = "parentId", required = false) Long parentId) {
        List<FolderEntry> folders = fileService.getFoldersInDirectory(parentId).stream()
                .map(FileController::toFolderEntry)
                .toList();
        return new DirectoryContents(folders, fileService.getFilesInDirectory(parentId));
    }

    @PostMapping("/folders")
    @ResponseStatus(HttpStatus.CREATED)
    public FolderEntry createFolder(@RequestBody FolderRequest request) {
        String folderName = request.name();
        Long parentId = request.parentId();

        FolderEntity createdFolder = fileService.createFolder(folderName, parentId);
        FolderEntry response = toFolderEntry(createdFolder);

        return response;
    }

    @PatchMapping("/folders/{folderId}")
    public FolderEntry renameFolder(@PathVariable Long folderId, @RequestBody FolderRenameRequest request) {
        FolderEntity renamedFolder = fileService.renameFolder(folderId, request.name());
        return toFolderEntry(renamedFolder);
    }

    @DeleteMapping("/folders/{folderId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteFolder(@PathVariable Long folderId) {
        fileService.deleteFolder(folderId);
    }

    @PostMapping("/upload")
    public ResponseEntity<String> uploadFile(@RequestParam("file") MultipartFile file,
                                             @RequestParam(value = "parentId", required = false) Long parentId) {
        try {
            return ResponseEntity.ok(fileService.uploadFile(file, parentId));
        } catch (InvalidPathException e) {
            return ResponseEntity.badRequest().body("A valid filename is required");
        } catch (ResponseStatusException e) {
            throw e;
        } catch (IOException | RuntimeException e) {
            logger.error("Error uploading file", e);
            return ResponseEntity.status(500).body("Error uploading file");
        }
    }

    @GetMapping("/download/{fileId}")
    public ResponseEntity<Resource> downloadFile(@PathVariable Long fileId) {
        try {
            FileEntity fileEntity = fileService.getFileById(fileId);
            Resource resource = new FileSystemResource(fileEntity.getPath()); //file ko resource bna dia

            if (!resource.exists() || !resource.isReadable()) {
                return ResponseEntity.notFound().build();
            }

            //file ko as a resource send kr dia frontend pe, frontend me download krne ke liye content disposition header set kr dia
            return ResponseEntity.ok() //content disposition header tells browser to display the file or download it
                    .header("Content-Disposition", "attachment; filename=\"" + resource.getFilename() + "\"") //attachment means download, inline means display in browser
                    .body(resource);
        } catch (Exception e) {
            return ResponseEntity.status(404).build();
        }
    }

    @DeleteMapping("/delete/{fileId}")
    public ResponseEntity<String> deleteFile(@PathVariable Long fileId){
        try {
            fileService.deleteFileById(fileId);
            return ResponseEntity.ok("File deleted successfully");
        } catch (EntityNotFoundException e) {
            return ResponseEntity.status(404).body("File not found");
        } catch (RuntimeException e) {
            return ResponseEntity.status(500).body("Error deleting file");
        }
    }

    private static FolderEntry toFolderEntry(FolderEntity folder) {
        return new FolderEntry(folder.getId(), folder.getName());
    }
}
