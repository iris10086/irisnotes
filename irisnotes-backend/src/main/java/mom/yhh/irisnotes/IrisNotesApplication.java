package mom.yhh.irisnotes;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

@EnableAsync
@SpringBootApplication
@MapperScan("mom.yhh.irisnotes.mapper")
public class IrisNotesApplication {

    public static void main(String[] args) {
        SpringApplication.run(IrisNotesApplication.class, args);
    }
}
