package com.librarymanagement.candidate;

import com.librarymanagement.common.exception.ApiException;
import com.librarymanagement.common.exception.ErrorCode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Iterator;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Pattern;

@Service
public class CandidatePhotoStorageService {

    private static final long MAX_FILE_SIZE = 5L * 1024 * 1024;
    private static final long MAX_PIXELS = 15_000_000L;
    private static final Pattern SAFE_ORIGINAL_NAME =
            Pattern.compile("^[A-Za-z0-9][A-Za-z0-9._ -]{0,100}\\.(?i:jpg|jpeg|png)$");
    private static final Pattern STORED_NAME =
            Pattern.compile("^[0-9a-fA-F-]{36}\\.(jpg|png)$");

    private final Path storageRoot;

    public CandidatePhotoStorageService(@Value("${app.file-storage.candidate-photos}") String storageRoot) {
        this.storageRoot = Path.of(storageRoot).toAbsolutePath().normalize();
    }

    public String store(MultipartFile file) {
        String extension = validate(file);
        String storedName = UUID.randomUUID() + "." + extension;
        try {
            Path root = createPrivateRoot();
            Path target = root.resolve(storedName).normalize();
            if (!target.startsWith(root) || !target.getParent().equals(root)) {
                throw uploadError("Invalid photo path.");
            }
            Files.write(
                    target,
                    file.getBytes(),
                    StandardOpenOption.CREATE_NEW,
                    StandardOpenOption.WRITE
            );
            return storedName;
        } catch (IOException ex) {
            throw new ApiException("Unable to store candidate photograph.", ErrorCode.FILE_UPLOAD_ERROR);
        }
    }

    public StoredPhoto read(String storedName) {
        if (storedName == null || !STORED_NAME.matcher(storedName).matches()) {
            throw new ApiException("Candidate photograph not found.", ErrorCode.NOT_FOUND);
        }
        try {
            Path root = createPrivateRoot();
            Path file = root.resolve(storedName).normalize();
            if (!file.startsWith(root) || !file.getParent().equals(root) || !Files.isRegularFile(file)) {
                throw new ApiException("Candidate photograph not found.", ErrorCode.NOT_FOUND);
            }
            String contentType = storedName.endsWith(".png") ? "image/png" : "image/jpeg";
            return new StoredPhoto(Files.readAllBytes(file), contentType);
        } catch (IOException ex) {
            throw new ApiException("Unable to read candidate photograph.", ErrorCode.FILE_UPLOAD_ERROR);
        }
    }

    private String validate(MultipartFile file) {
        if (file == null || file.isEmpty() || file.getSize() > MAX_FILE_SIZE) {
            throw uploadError("Photo must be a non-empty image no larger than 5 MB.");
        }
        String originalName = file.getOriginalFilename();
        if (originalName == null
                || originalName.contains("/")
                || originalName.contains("\\")
                || originalName.contains("..")
                || !SAFE_ORIGINAL_NAME.matcher(originalName).matches()) {
            throw uploadError("Photo filename is invalid.");
        }

        String extension = null;
        try (ImageInputStream input = ImageIO.createImageInputStream(file.getInputStream())) {
            if (input == null) {
                throw uploadError("Uploaded file is not a supported image.");
            }
            Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) {
                throw uploadError("Only JPEG and PNG images are supported.");
            }

            ImageReader reader = readers.next();
            try {
                reader.setInput(input, true, true);
                String format = reader.getFormatName().toLowerCase(Locale.ROOT);
                if (format.equals("jpeg") || format.equals("jpg")) {
                    extension = "jpg";
                } else if (format.equals("png")) {
                    extension = "png";
                } else {
                    throw uploadError("Only JPEG and PNG images are supported.");
                }

                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                if (width <= 0 || height <= 0 || (long) width * height > MAX_PIXELS) {
                    throw uploadError("Photo dimensions are invalid or exceed the allowed limit.");
                }
                if (reader.read(0) == null) {
                    throw uploadError("Uploaded file is not a valid image.");
                }
            } finally {
                reader.dispose();
            }
        } catch (IOException ex) {
            throw uploadError("Uploaded file is not a valid image.");
        }

        String lowerName = originalName.toLowerCase(Locale.ROOT);
        boolean extensionMatches = extension.equals("png")
                ? lowerName.endsWith(".png")
                : lowerName.endsWith(".jpg") || lowerName.endsWith(".jpeg");
        if (!extensionMatches) {
            throw uploadError("Photo filename extension does not match the image content.");
        }
        return extension;
    }

    private Path createPrivateRoot() throws IOException {
        Files.createDirectories(storageRoot);
        Path realRoot = storageRoot.toRealPath();
        if (!Files.isDirectory(realRoot)) {
            throw new IOException("Photo storage path is not a directory.");
        }
        return realRoot;
    }

    private ApiException uploadError(String message) {
        return new ApiException(message, ErrorCode.FILE_UPLOAD_ERROR);
    }

    public record StoredPhoto(byte[] bytes, String contentType) {
    }
}
