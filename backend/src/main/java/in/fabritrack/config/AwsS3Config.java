package in.fabritrack.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

@Configuration
@ConditionalOnProperty(name = "fabritrack.aws.s3.enabled", havingValue = "true")
public class AwsS3Config {
    @Bean
    S3Client s3Client(@Value("${AWS_REGION:ap-south-1}") String region) {
        return S3Client.builder().region(Region.of(region)).build();
    }

    @Bean
    S3Presigner s3Presigner(@Value("${AWS_REGION:ap-south-1}") String region) {
        return S3Presigner.builder().region(Region.of(region)).build();
    }
}
