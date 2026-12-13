package com.thanghub.course;

import com.thanghub.core.common.UuidV7;
import com.thanghub.core.web.ApiProblem;
import java.io.IOException;
import java.io.InputStream;
import java.text.Normalizer;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

/**
 * Part videos and course covers. As with book PDFs: a new file always gets a new key and is stored before the row
 * points at it, and the old one is removed last, so a failure half way never loses the file in use. The browser reads
 * them through short-lived signed links, since a {@code <video>} cannot send the session token.
 */
@Service
class CourseFileService {
    static final long MAX_VIDEO = 500L * 1024 * 1024;
    static final long MAX_COVER = 5L * 1024 * 1024;
    static final String VIDEO_TOO_LARGE = "Video tối đa 500 MB";
    static final String COVER_TOO_LARGE = "Ảnh bìa tối đa 5 MB";
    /** Refused by the container, before it is known which kind of file it was. */
    static final String UPLOAD_TOO_LARGE = "File quá lớn: video tối đa 500 MB, ảnh bìa tối đa 5 MB";
    /** Long enough to watch a long video with pauses; the page asks again when it opens a part. */
    static final Duration LINK_TTL = Duration.ofHours(6);
    private static final int MAX_FILE_NAME = 255;
    private static final Logger LOG = LoggerFactory.getLogger(CourseFileService.class);

    private record Kind(String extension, String contentType) {}

    private final CourseService service;
    private final CourseFileStore store;

    CourseFileService(CourseService service, CourseFileStore store) {
        this.service = service;
        this.store = store;
    }

    CoursePart attachVideo(UUID partId, MultipartFile file) {
        service.requirePart(partId);
        Kind kind = video(file);
        String key = upload("courses/videos/" + partId + "/", kind, file);
        String old;
        try {
            old = service.replaceVideo(partId, key, fileName(file), file.getSize());
        } catch (RuntimeException e) {
            discard(key);
            throw e;
        }
        discard(old);
        return service.requirePart(partId);
    }

    Course attachCover(UUID courseId, MultipartFile file) {
        service.require(courseId);
        Kind kind = image(file);
        String key = upload("courses/covers/" + courseId + "/", kind, file);
        String old;
        try {
            old = service.replaceCover(courseId, key);
        } catch (RuntimeException e) {
            discard(key);
            throw e;
        }
        discard(old);
        return service.require(courseId);
    }

    void deleteCourse(UUID id) {
        discardAfterCommit(service.deleteCourse(id).keys());
    }

    void deleteLesson(UUID id) {
        discardAfterCommit(service.deleteLesson(id).keys());
    }

    void deletePart(UUID id) {
        discardAfterCommit(service.deletePart(id).keys());
    }

    /** Null when there is no file, or no store to read it from: the page then shows no picture or no video. */
    String link(String key) {
        if (key == null || !store.configured()) {
            return null;
        }
        try {
            return store.link(key, LINK_TTL);
        } catch (RuntimeException e) {
            LOG.warn("Could not sign a link for {}", key, e);
            return null;
        }
    }

    private void discardAfterCommit(List<String> keys) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            keys.forEach(this::discard);
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                keys.forEach(CourseFileService.this::discard);
            }
        });
    }

    private String upload(String prefix, Kind kind, MultipartFile file) {
        requireStore();
        String key = prefix + UuidV7.next() + "." + kind.extension();
        reach(() -> {
            store.put(key, kind.contentType(), file::getInputStream, file.getSize());
            return null;
        });
        return key;
    }

    private void discard(String key) {
        if (key == null) {
            return;
        }
        try {
            if (!store.configured()) {
                LOG.warn("Orphan course file, storage is not configured: {}", key);
                return;
            }
            store.delete(key);
        } catch (RuntimeException e) {
            LOG.warn("Orphan course file, could not delete: {}", key, e);
        }
    }

    private void requireStore() {
        if (!store.configured()) {
            throw ApiProblem.of(HttpStatus.SERVICE_UNAVAILABLE, "Chưa cấu hình nơi lưu file (Cloudflare R2)");
        }
    }

    private static <T> T reach(Supplier<T> call) {
        try {
            return call.get();
        } catch (RuntimeException e) {
            LOG.warn("Course file storage failed", e);
            throw ApiProblem.of(HttpStatus.SERVICE_UNAVAILABLE, "Không kết nối được nơi lưu file, hãy thử lại sau");
        }
    }

    private static Kind video(MultipartFile file) {
        byte[] head = head(file, MAX_VIDEO, VIDEO_TOO_LARGE, "video");
        if (head.length >= 8 && head[4] == 'f' && head[5] == 't' && head[6] == 'y' && head[7] == 'p') {
            return new Kind("mp4", "video/mp4");
        }
        if (startsWith(head, (byte) 0x1A, (byte) 0x45, (byte) 0xDF, (byte) 0xA3)) {
            return new Kind("webm", "video/webm");
        }
        throw ApiProblem.badRequest("file", "Video phải là file mp4 hoặc webm");
    }

    private static Kind image(MultipartFile file) {
        byte[] head = head(file, MAX_COVER, COVER_TOO_LARGE, "ảnh");
        if (startsWith(head, (byte) 0xFF, (byte) 0xD8, (byte) 0xFF)) {
            return new Kind("jpg", "image/jpeg");
        }
        if (startsWith(head, (byte) 0x89, (byte) 'P', (byte) 'N', (byte) 'G')) {
            return new Kind("png", "image/png");
        }
        if (head.length >= 12 && startsWith(head, (byte) 'R', (byte) 'I', (byte) 'F', (byte) 'F')
                && head[8] == 'W' && head[9] == 'E' && head[10] == 'B' && head[11] == 'P') {
            return new Kind("webp", "image/webp");
        }
        throw ApiProblem.badRequest("file", "Ảnh bìa phải là jpg, png hoặc webp");
    }

    private static byte[] head(MultipartFile file, long max, String tooLarge, String what) {
        if (file == null || file.isEmpty()) {
            throw ApiProblem.badRequest("file", "Chưa chọn file " + what + " hoặc file rỗng");
        }
        if (file.getSize() > max) {
            throw ApiProblem.tooLarge("file", tooLarge);
        }
        try (InputStream in = file.getInputStream()) {
            return in.readNBytes(12);
        } catch (IOException e) {
            throw ApiProblem.badRequest("file", "Không đọc được file");
        }
    }

    private static boolean startsWith(byte[] head, byte... magic) {
        return head.length >= magic.length && Arrays.equals(Arrays.copyOf(head, magic.length), magic);
    }

    /** The last part of the name the browser sent, in composed Unicode (macOS sends Vietnamese decomposed). */
    private static String fileName(MultipartFile file) {
        String sent = file.getOriginalFilename() == null ? "" : file.getOriginalFilename();
        String last = sent.substring(Math.max(sent.lastIndexOf('/'), sent.lastIndexOf('\\')) + 1);
        String name = Normalizer.normalize(last, Normalizer.Form.NFC).replaceAll("\\p{Cntrl}", "").strip();
        if (name.isEmpty()) {
            return "video";
        }
        if (name.length() <= MAX_FILE_NAME) {
            return name;
        }
        return name.substring(0, Character.isHighSurrogate(name.charAt(MAX_FILE_NAME - 1)) ? MAX_FILE_NAME - 1 : MAX_FILE_NAME);
    }
}
