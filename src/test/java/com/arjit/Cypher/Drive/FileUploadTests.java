package com.arjit.Cypher.Drive;

import com.arjit.Cypher.Drive.Controller.FileController;
import com.arjit.Cypher.Drive.Entity.FileEntity;
import com.arjit.Cypher.Drive.Repo.FileRepo;
import com.arjit.Cypher.Drive.Repo.FolderRepo;
import com.arjit.Cypher.Drive.Service.FileService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class FileUploadTests {
    @TempDir
    Path uploads;

    private FileRepo repo;
    private FileService service;

    @BeforeEach
    void setUp() {
        repo = mock(FileRepo.class);
        service = new FileService(repo, mock(FolderRepo.class));
        ReflectionTestUtils.setField(service, "uploadDir", uploads);
    }

    @Test
    void overlappingUploadsWithTheSameNameKeepBothContents() throws Exception {
        CountDownLatch firstStarted = new CountDownLatch(1);
        CountDownLatch finishFirst = new CountDownLatch(1);
        MockMultipartFile firstFile = new MockMultipartFile(
                "file", "notes.txt", "text/plain", "first".getBytes(StandardCharsets.UTF_8)) {
            @Override
            public InputStream getInputStream() throws IOException {
                firstStarted.countDown();
                try {
                    if (!finishFirst.await(5, TimeUnit.SECONDS)) {
                        throw new IOException("Timed out waiting for second upload");
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new IOException(e);
                }
                return super.getInputStream();
            }
        };

        try (ExecutorService executor = Executors.newSingleThreadExecutor()) {
            Future<String> first = executor.submit(() -> service.uploadFile(firstFile, null));
            try {
                assertTrue(firstStarted.await(5, TimeUnit.SECONDS));
                assertEquals("notes (1).txt uploaded successfully!", service.uploadFile(file("second"), null));
            } finally {
                finishFirst.countDown();
            }
            assertEquals("notes.txt uploaded successfully!", first.get(5, TimeUnit.SECONDS));
        }

        assertEquals("first", Files.readString(uploads.resolve("notes.txt")));
        assertEquals("second", Files.readString(uploads.resolve("notes (1).txt")));
    }

    @Test
    void metadataFailureReturnsServerErrorAndAllowsRetryWithSameName() throws Exception {
        when(repo.save(any(FileEntity.class)))
                .thenThrow(new DataIntegrityViolationException("Internal database detail"))
                .thenAnswer(invocation -> invocation.getArgument(0));
        MockMvc mvc = MockMvcBuilders.standaloneSetup(new FileController(service)).build();

        mvc.perform(multipart("/api/files/upload").file(file("first attempt")))
                .andExpect(status().isInternalServerError())
                .andExpect(content().string("Error uploading file"));
        assertFalse(Files.exists(uploads.resolve("notes.txt")));

        mvc.perform(multipart("/api/files/upload").file(file("retry")))
                .andExpect(status().isOk())
                .andExpect(content().string("notes.txt uploaded successfully!"));
        assertEquals("retry", Files.readString(uploads.resolve("notes.txt")));
    }

    @Test
    void interruptedWriteRemovesPartialFileWithoutSavingMetadata() {
        MockMultipartFile interruptedFile = new MockMultipartFile("file", "notes.txt", "text/plain", new byte[0]) {
            @Override
            public InputStream getInputStream() {
                return new InputStream() {
                    private boolean started;

                    @Override
                    public int read() throws IOException {
                        if (started) {
                            throw new IOException("Upload stream interrupted");
                        }
                        started = true;
                        return 'a';
                    }
                };
            }
        };

        assertThrows(IOException.class, () -> service.uploadFile(interruptedFile, null));
        assertFalse(Files.exists(uploads.resolve("notes.txt")));
        verifyNoInteractions(repo);
    }

    private MockMultipartFile file(String content) {
        return new MockMultipartFile("file", "notes.txt", "text/plain", content.getBytes(StandardCharsets.UTF_8));
    }
}
