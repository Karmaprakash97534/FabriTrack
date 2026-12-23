package in.fabritrack.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

@Configuration
@ConditionalOnProperty(prefix = "aws.s3", name = {"region", "bucket"})
public class AwsS3Config {
    @Bean
    S3Client s3Client(@org.springframework.beans.factory.annotation.Value("${aws.s3.region}") String region) {
        return S3Client.builder().region(Region.of(region)).build();
    }

    @Bean
    S3Presigner s3Presigner(@org.springframework.beans.factory.annotation.Value("${aws.s3.region}") String region) {
        return S3Presigner.builder().region(Region.of(region)).build();
    }
}
