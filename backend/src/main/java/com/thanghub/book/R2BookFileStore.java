package com.thanghub.book;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.URI;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.checksums.RequestChecksumCalculation;
import software.amazon.awssdk.core.checksums.ResponseChecksumValidation;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.http.urlconnection.UrlConnectionHttpClient;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;

/** A private Cloudflare R2 bucket, reached through its S3 API. Without all four settings it is simply off. */
@Component
class R2BookFileStore implements BookFileStore {
    private static final String TYPE = "application/pdf";
    private static final Logger LOG = LoggerFactory.getLogger(R2BookFileStore.class);

    private final S3Client client;
    private final String bucket;

    R2BookFileStore(@Value("${app.r2.endpoint:}") String endpoint,
            @Value("${app.r2.access-key-id:}") String accessKeyId,
            @Value("${app.r2.secret-access-key:}") String secretAccessKey,
            @Value("${app.r2.bucket:}") String bucket) {
        this.bucket = bucket.trim();
        boolean complete = !endpoint.isBlank() && !accessKeyId.isBlank() && !secretAccessKey.isBlank()
                && !bucket.isBlank();
        this.client = complete ? connect(endpoint.trim(), accessKeyId.trim(), secretAccessKey.trim()) : null;
    }

    /** A mistyped endpoint only switches the files off; it must not stop the rest of the app. */
    private static S3Client connect(String endpoint, String accessKeyId, String secretAccessKey) {
        try {
            return client(endpoint, accessKeyId, secretAccessKey);
        } catch (RuntimeException e) {
            LOG.error("R2_ENDPOINT is not usable, book files are off. Expected https://<account-id>.r2.cloudflarestorage.com", e);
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

    @Override
    public boolean configured() {
        return client != null;
    }

    @Override
    public void put(String key, Source source, long size) {
        // The SDK asks for a stream per attempt and does not close them.
        List<InputStream> opened = new ArrayList<>();
        try {
            client.putObject(r -> r.bucket(bucket).key(key).contentType(TYPE),
                    RequestBody.fromContentProvider(() -> {
                        InputStream in = stream(source);
                        opened.add(in);
                        return in;
                    }, size, TYPE));
        } finally {
            opened.forEach(R2BookFileStore::close);
        }
    }

    @Override
    public InputStream open(String key) {
        return client.getObject(r -> r.bucket(bucket).key(key));
    }

    @Override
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
