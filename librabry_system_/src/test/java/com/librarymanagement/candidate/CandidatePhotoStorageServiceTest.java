package com.librarymanagement.candidate;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class CandidatePhotoStorageServiceTest {

    @TempDir
    Path temporaryDirectory;

    @Test
    void storesAndReadsAValidatedPngOutsideTheApplicationResources() throws Exception {
        Path storage = temporaryDirectory.resolve("private-photos");
        CandidatePhotoStorageService service = new CandidatePhotoStorageService(storage.toString());
        byte[] image = validPng();
        MockMultipartFile file = new MockMultipartFile("photo", "candidate.png", "image/png", image);

        String storedName = service.store(file);
        CandidatePhotoStorageService.StoredPhoto stored = service.read(storedName);

        assertEquals("image/png", stored.contentType());
        assertEquals(image.length, stored.bytes().length);
        org.junit.jupiter.api.Assertions.assertTrue(Path.of(storage.toString(), storedName).normalize().startsWith(storage));
    }

    @Test
    void rejectsPathTraversalNamesAndSpoofedImageContent() throws Exception {
        CandidatePhotoStorageService service =
                new CandidatePhotoStorageService(temporaryDirectory.resolve("private-photos").toString());
        byte[] image = validPng();

        assertThrows(RuntimeException.class, () -> service.store(
                new MockMultipartFile("photo", "..\\photo.png", "image/png", image)
        ));
        assertThrows(RuntimeException.class, () -> service.store(
                new MockMultipartFile("photo", "photo.jpg", "image/jpeg", image)
        ));
    }

    private byte[] validPng() throws Exception {
        BufferedImage image = new BufferedImage(4, 4, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        ImageIO.write(image, "png", output);
        return output.toByteArray();
    }
}
