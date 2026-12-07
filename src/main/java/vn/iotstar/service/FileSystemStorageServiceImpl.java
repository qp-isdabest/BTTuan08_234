package vn.iotstar.service;

import org.apache.commons.io.FilenameUtils;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import vn.iotstar.config.StorageProperties;
import vn.iotstar.exception.StorageException;
import vn.iotstar.exception.StorageFileNotFoundException;
import java.io.InputStream;
import java.net.MalformedURLException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;

@Service
public class FileSystemStorageServiceImpl implements IStorageService {
    private final Path rootLocation;

    public FileSystemStorageServiceImpl(StorageProperties properties) {
        this.rootLocation = Paths.get(properties.getLocation());
    }

    @Override
    public String getSorageFilename(MultipartFile file, String id) {
        String originalName = (file != null) ? file.getOriginalFilename() : null;
        String ext = (originalName != null) ? FilenameUtils.getExtension(originalName) : "";
        if (ext == null || ext.isBlank()) {
            return "p" + id;
        }
        return "p" + id + "." + ext;
    }

    @Override
    public void store(MultipartFile file, String storeFilename) {
        try {
            if (file == null || file.isEmpty()) {
                throw new StorageException("Failed to store empty file");
            }
            if (storeFilename == null || storeFilename.isBlank()) {
                throw new StorageException("Failed to store empty filename");
            }
            Path rootAbs = this.rootLocation.toAbsolutePath().normalize();
            Path destinationFile = rootAbs.resolve(Paths.get(storeFilename))
                    .normalize().toAbsolutePath();
            if (!rootAbs.equals(destinationFile.getParent())) {
                throw new StorageException("Cannot store file outside current directory");
            }
            Files.createDirectories(rootAbs);
            try (InputStream inputStream = file.getInputStream()) {
                Files.copy(inputStream, destinationFile, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (StorageException e) {
            throw e;
        } catch (Exception e) {
            throw new StorageException("Failed to store file: ", e);
        }
    }

    @Override
    public Resource loadAsResource(String filename) {
        if (filename == null || filename.isBlank()) {
            throw new StorageFileNotFoundException("Could not read file: " + filename);
        }
        try {
            Path rootAbs = this.rootLocation.toAbsolutePath().normalize();
            Path file = load(filename).toAbsolutePath().normalize();
            if (!rootAbs.equals(file.getParent())) {
                throw new StorageFileNotFoundException("Cannot read file outside storage directory: " + filename);
            }
            Resource resource = new UrlResource(file.toUri());
            if (resource.exists() && resource.isReadable()) {
                return resource;
            }
            throw new StorageFileNotFoundException("Cannot read file: " + filename);
        } catch (MalformedURLException | InvalidPathException e) {
            throw new StorageFileNotFoundException("Could not read file: " + filename, e);
        }
    }

    @Override
    public Path load(String filename) {
        return rootLocation.resolve(filename);
    }

    @Override
    public void delete(String storeFilename) throws Exception {
        if (storeFilename == null || storeFilename.isBlank()) {
            return;
        }
        try {
            Path rootAbs = this.rootLocation.toAbsolutePath().normalize();
            Path destinationFile = rootAbs.resolve(Paths.get(storeFilename)).normalize().toAbsolutePath();
            if (!rootAbs.equals(destinationFile.getParent())) {
                throw new StorageException("Cannot delete file outside current directory");
            }
            Files.deleteIfExists(destinationFile);
        } catch (InvalidPathException e) {
            throw new StorageException("Invalid filename: " + storeFilename, e);
        }
    }

    @Override
    public void init() {
        try {
            Files.createDirectories(rootLocation);
            System.out.println("Storage directory initialized at: " + rootLocation.toAbsolutePath());
        } catch (Exception e) {
            throw new StorageException("Could not initialize storage directory: ", e);
        }
    }
}
