package vn.iotstar;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.core.io.Resource;
import org.springframework.mock.web.MockMultipartFile;
import vn.iotstar.config.StorageProperties;
import vn.iotstar.exception.StorageException;
import vn.iotstar.exception.StorageFileNotFoundException;
import vn.iotstar.service.FileSystemStorageServiceImpl;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FileSystemStorageServiceTest {

    @TempDir
    Path tempDir;

    private FileSystemStorageServiceImpl storageService;

    @BeforeEach
    void setUp() {
        StorageProperties properties = new StorageProperties();
        properties.setLocation(tempDir.toAbsolutePath().toString());
        storageService = new FileSystemStorageServiceImpl(properties);
        storageService.init();
    }

    @Test
    void getSorageFilenameHandlesExtensionsSafely() {
        MockMultipartFile pngFile = new MockMultipartFile("file", "photo.png", "image/png", new byte[]{1, 2, 3});
        MockMultipartFile noExtFile = new MockMultipartFile("file", "README", "text/plain", new byte[]{1});

        assertThat(storageService.getSorageFilename(pngFile, "abc")).isEqualTo("pabc.png");
        assertThat(storageService.getSorageFilename(noExtFile, "abc")).isEqualTo("pabc");
        assertThat(storageService.getSorageFilename(null, "abc")).isEqualTo("pabc");
    }

    @Test
    void storeAndLoadAsResourceRoundTripsValidFile() throws Exception {
        byte[] content = "hello-image-bytes".getBytes(StandardCharsets.UTF_8);
        MockMultipartFile file = new MockMultipartFile("imageFile", "sample.png", "image/png", content);

        storageService.store(file, "sample-stored.png");
        Resource resource = storageService.loadAsResource("sample-stored.png");

        assertThat(resource.exists()).isTrue();
        assertThat(resource.isReadable()).isTrue();
        assertThat(resource.getContentAsByteArray()).isEqualTo(content);
    }

    @Test
    void loadAsResourceRejectsMissingDirectoryAndTraversal() throws Exception {
        Path outsideFile = tempDir.getParent().resolve("outside-secret.txt");
        Files.writeString(outsideFile, "secret");
        Path subDir = tempDir.resolve("nested");
        Files.createDirectories(subDir);
        Files.writeString(subDir.resolve("inner.txt"), "nested");

        try {
            assertThatThrownBy(() -> storageService.loadAsResource("does-not-exist.png"))
                    .isInstanceOf(StorageFileNotFoundException.class);
            assertThatThrownBy(() -> storageService.loadAsResource(""))
                    .isInstanceOf(StorageFileNotFoundException.class);
            assertThatThrownBy(() -> storageService.loadAsResource("."))
                    .isInstanceOf(StorageFileNotFoundException.class);
            assertThatThrownBy(() -> storageService.loadAsResource("../outside-secret.txt"))
                    .isInstanceOf(StorageFileNotFoundException.class);
            assertThatThrownBy(() -> storageService.loadAsResource("nested/inner.txt"))
                    .isInstanceOf(StorageFileNotFoundException.class);
        } finally {
            Files.deleteIfExists(outsideFile);
        }
    }

    @Test
    void storeRejectsEmptyAndTraversalFilenames() {
        MockMultipartFile emptyFile = new MockMultipartFile("file", "empty.png", "image/png", new byte[0]);
        MockMultipartFile validFile = new MockMultipartFile("file", "ok.png", "image/png", new byte[]{1, 2});

        assertThatThrownBy(() -> storageService.store(emptyFile, "ok.png"))
                .isInstanceOf(StorageException.class);
        assertThatThrownBy(() -> storageService.store(validFile, "../evil.png"))
                .isInstanceOf(StorageException.class);
        assertThatThrownBy(() -> storageService.store(validFile, " "))
                .isInstanceOf(StorageException.class);
    }

    @Test
    void deleteRemovesFileAndIgnoresMissingFile() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "todelete.png", "image/png", new byte[]{9, 8});
        storageService.store(file, "todelete.png");
        assertThat(Files.exists(storageService.load("todelete.png"))).isTrue();

        storageService.delete("todelete.png");
        assertThat(Files.exists(storageService.load("todelete.png"))).isFalse();

        storageService.delete("never-existed.png");
    }

    @Test
    void loadAsResourceRejectsInvalidCharactersAndRootPaths() {
        assertThatThrownBy(() -> storageService.loadAsResource("foo\0bar.png"))
                .isInstanceOf(StorageFileNotFoundException.class);
        assertThatThrownBy(() -> storageService.loadAsResource("bad:name.png"))
                .isInstanceOf(StorageFileNotFoundException.class);
        assertThatThrownBy(() -> storageService.loadAsResource("bad*name.png"))
                .isInstanceOf(StorageFileNotFoundException.class);
        assertThatThrownBy(() -> storageService.loadAsResource("bad?name.png"))
                .isInstanceOf(StorageFileNotFoundException.class);
        assertThatThrownBy(() -> storageService.loadAsResource("C:\\"))
                .isInstanceOf(StorageFileNotFoundException.class);
        assertThatThrownBy(() -> storageService.loadAsResource("/"))
                .isInstanceOf(StorageFileNotFoundException.class);
    }

    @Test
    void deleteRejectsRootPathsInvalidCharactersAndTraversal() throws Exception {
        Path outsideFile = tempDir.getParent().resolve("outside.txt");
        Files.writeString(outsideFile, "keep-me");
        try {
            assertThatThrownBy(() -> storageService.delete("C:\\"))
                    .isInstanceOf(StorageException.class);
            assertThatThrownBy(() -> storageService.delete("/"))
                    .isInstanceOf(StorageException.class);
            assertThatThrownBy(() -> storageService.delete("foo\0bar.png"))
                    .isInstanceOf(StorageException.class);
            assertThatThrownBy(() -> storageService.delete("../outside.txt"))
                    .isInstanceOf(StorageException.class);
            assertThat(Files.exists(outsideFile)).isTrue();
        } finally {
            Files.deleteIfExists(outsideFile);
        }
    }
}
