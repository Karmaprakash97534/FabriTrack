package in.fabritrack.service;

import in.fabritrack.model.ProjectDocument;
import java.time.Duration;
import java.util.UUID;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.HeadObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.PutObjectPresignRequest;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;

@Service
public class S3DocumentStorageService {
    private final ObjectProvider<S3Presigner> presigners;
    private final ObjectProvider<S3Client> clients;
    private final String bucket;

    public S3DocumentStorageService(ObjectProvider<S3Presigner> presigners,
            ObjectProvider<S3Client> clients,
            @Value("${aws.s3.bucket:}") String bucket) {
        this.presigners = presigners;
        this.clients = clients;
        this.bucket = bucket;
    }

    public String createUploadUrl(ProjectDocument document) {
        S3Presigner presigner = requirePresigner();
        PutObjectRequest object = PutObjectRequest.builder()
                .bucket(bucket).key(document.objectKey)
                .contentType(document.contentType)
                .contentLength(document.fileSize)
                .build();
        return presigner.presignPutObject(PutObjectPresignRequest.builder()
                .signatureDuration(Duration.ofMinutes(10))
                .putObjectRequest(object).build()).url().toString();
    }

    public void verifyUploadedObject(ProjectDocument document) {
        final software.amazon.awssdk.services.s3.model.HeadObjectResponse head;
        try {
            head = requireClient().headObject(HeadObjectRequest.builder()
                    .bucket(bucket).key(document.objectKey).build());
        } catch (ResponseStatusException ex) {
            throw ex;
        } catch (RuntimeException ex) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "The document upload could not be verified. Please upload it again.");
        }
        if (head.contentLength() == null || head.contentLength().longValue() != document.fileSize.longValue()
                || !document.contentType.equalsIgnoreCase(head.contentType())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Uploaded file size or content type does not match the requested document.");
        }
    }

    public String createDownloadUrl(ProjectDocument document) {
        GetObjectRequest object = GetObjectRequest.builder()
                .bucket(bucket).key(document.objectKey).build();
        return requirePresigner().presignGetObject(GetObjectPresignRequest.builder()
                .signatureDuration(Duration.ofMinutes(5))
                .getObjectRequest(object).build()).url().toString();
    }

    public String newObjectKey(Long projectId, String extension) {
        return "projects/" + projectId + "/" + UUID.randomUUID() + extension;
    }

    private S3Client requireClient() {
        if (bucket.isBlank() || clients.getIfAvailable() == null) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Private document storage is not configured.");
        }
        return clients.getObject();
    }

    private S3Presigner requirePresigner() {
        if (bucket.isBlank() || presigners.getIfAvailable() == null) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Private document storage is not configured.");
        }
        return presigners.getObject();
    }
}
