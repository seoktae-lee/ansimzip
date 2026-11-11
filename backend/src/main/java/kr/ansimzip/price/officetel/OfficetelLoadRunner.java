package kr.ansimzip.price.officetel;

import java.nio.file.Files;
import java.nio.file.Path;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.stereotype.Component;

/**
 * 적재 명령. 웹 서버 없이 띄워서 한 번 넣고 끝낸다 (docs/오피스텔_기준시가_적재.md).
 *
 * <pre>
 * ./gradlew bootRun --args='--spring.main.web-application-type=none
 *   --ansimzip.officetel.load-file=/경로/기준시가.xlsx --ansimzip.officetel.region=11680'
 * </pre>
 */
@Component
@ConditionalOnProperty("ansimzip.officetel.load-file")
public class OfficetelLoadRunner implements ApplicationRunner {

    private final OfficetelLoader loader;
    private final ConfigurableApplicationContext context;
    private final String file;
    private final String region;

    public OfficetelLoadRunner(
            OfficetelLoader loader,
            ConfigurableApplicationContext context,
            @Value("${ansimzip.officetel.load-file}") String file,
            @Value("${ansimzip.officetel.region:}") String region) {
        this.loader = loader;
        this.context = context;
        this.file = file;
        this.region = region;
    }

    @Override
    public void run(ApplicationArguments args) {
        Path path = Path.of(file);
        if (!Files.isRegularFile(path)) {
            throw new IllegalArgumentException("파일이 없어요: " + path);
        }
        loader.load(path, region);
        // 적재만 하는 실행이라 끝나면 내려간다 (웹 서버로 띄운 경우에도)
        System.exit(SpringApplication.exit(context, () -> 0));
    }
}
