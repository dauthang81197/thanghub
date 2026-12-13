package com.thanghub.core.storage;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.URI;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.checksums.RequestChecksumCalculation;
import software.amazon.awssdk.core.checksums.ResponseChecksumValidation;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.http.urlconnection.UrlConnectionHttpClient;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

/**
 * A private Cloudflare R2 bucket, reached through its S3 API. Without all four settings it is simply off. Failures
 * surface as runtime exceptions.
 */
public final class R2Bucket {
    /** A stream that can be opened again, so an upload can be retried. */
    public interface Source {
        InputStream open() throws IOException;
    }

    private static final Logger LOG = LoggerFactory.getLogger(R2Bucket.class);

    private final S3Client client;
    private final S3Presigner presigner;
    private final String bucket;

    public R2Bucket(String endpoint, String accessKeyId, String secretAccessKey, String bucket) {
        this.bucket = bucket.trim();
        boolean complete = !endpoint.isBlank() && !accessKeyId.isBlank() && !secretAccessKey.isBlank()
                && !bucket.isBlank();
        this.client = complete ? connect(endpoint.trim(), accessKeyId.trim(), secretAccessKey.trim()) : null;
        this.presigner = client == null ? null : presigner(endpoint.trim(), accessKeyId.trim(), secretAccessKey.trim());
    }

    private static S3Presigner presigner(String endpoint, String accessKeyId, String secretAccessKey) {
        return S3Presigner.builder()
                .endpointOverride(URI.create(endpoint))
                .region(Region.of("auto"))
                .credentialsProvider(StaticCredentialsProvider.create(
                        AwsBasicCredentials.create(accessKeyId, secretAccessKey)))
                .serviceConfiguration(S3Configuration.builder().pathStyleAccessEnabled(true).build())
                .build();
    }

    /** A mistyped endpoint only switches the files off; it must not stop the rest of the app. */
    private static S3Client connect(String endpoint, String accessKeyId, String secretAccessKey) {
        try {
            return client(endpoint, accessKeyId, secretAccessKey);
        } catch (RuntimeException e) {
            LOG.error("R2_ENDPOINT is not usable, file storage is off. Expected https://<account-id>.r2.cloudflarestorage.com", e);
            return null;
        }
    }

    private static S3Client client(String endpoint, String accessKeyId, String secretAccessKey) {
        return S3Client.builder()
                .endpointOverride(URI.create(endpoint))
                .region(Region.of("auto"))
                .credentialsProvider(StaticCredentialsProvider.create(
                        AwsBasicCredentials.create(accessKeyId, secretAccessKey)))
                // As Cloudflare documents for this SDK: bucket in the path, body sent as plain bytes.
                .serviceConfiguration(S3Configuration.builder()
                        .pathStyleAccessEnabled(true)
                        .chunkedEncodingEnabled(false)
                        .build())
                // R2 does not take the SDK's newer default checksums.
                .requestChecksumCalculation(RequestChecksumCalculation.WHEN_REQUIRED)
                .responseChecksumValidation(ResponseChecksumValidation.WHEN_REQUIRED)
                .httpClientBuilder(UrlConnectionHttpClient.builder()
                        .connectionTimeout(Duration.ofSeconds(5))
                        .socketTimeout(Duration.ofSeconds(30)))
                .build();
    }

    public boolean configured() {
        return client != null;
    }

    public void put(String key, String contentType, Source source, long size) {
        // The SDK asks for a stream per attempt and does not close them.
        List<InputStream> opened = new ArrayList<>();
        try {
            client.putObject(r -> r.bucket(bucket).key(key).contentType(contentType),
                    RequestBody.fromContentProvider(() -> {
                        InputStream in = stream(source);
                        opened.add(in);
                        return in;
                    }, size, contentType));
        } finally {
            opened.forEach(R2Bucket::close);
        }
    }

    /** The caller closes the stream. */
    public InputStream open(String key) {
        return client.getObject(r -> r.bucket(bucket).key(key));
    }

    /**
     * A link that reads the object without credentials until {@code ttl} passes. Signed locally, no call to R2; the
     * browser can ask for byte ranges, so a video seeks.
     */
    public String presignGet(String key, Duration ttl) {
        return presigner.presignGetObject(r -> r.signatureDuration(ttl).getObjectRequest(g -> g.bucket(bucket).key(key)))
                .url()
                .toString();
    }

    public void delete(String key) {
        client.deleteObject(r -> r.bucket(bucket).key(key));
    }

    private static void close(InputStream in) {
        try {
            in.close();
        } catch (IOException e) {
            LOG.warn("Could not close an upload stream", e);
        }
    }

    private static InputStream stream(Source source) {
        try {
            return source.open();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
